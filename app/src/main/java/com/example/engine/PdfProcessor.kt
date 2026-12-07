package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

enum class PdfPageSizePreset(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 Portrait", 595, 842),
    LETTER("US Letter", 612, 792),
    FIT_IMAGE("Fit Image", 0, 0),
}

enum class PdfMarginPreset(val label: String, val marginPt: Int) {
    NONE("No Margin", 0),
    SMALL("Small", 16),
    STANDARD("Standard", 28),
}

enum class PdfCompressionLevel(
    val label: String,
    val subtitle: String,
    val renderScale: Float,
    val jpegQuality: Int,
) {
    BALANCED("Balanced", "Good clarity, ~35% smaller", 1.25f, 75),
    COMPACT("Compact", "Email-friendly, ~55% smaller", 0.95f, 55),
    ULTRA("Maximum", "Smallest size, ~75% smaller", 0.72f, 38),
}

data class PickedPdfInfo(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val pageCount: Int,
)

data class PdfPageThumbnail(
    val pageIndexZeroBased: Int,
    val bitmap: Bitmap,
)

data class ProcessedPdfResult(
    val bytes: ByteArray,
    val pageCount: Int,
    val suggestedFileName: String,
    val label: String = "Processed PDF",
)

/**
 * Pure-Kotlin PDF validation, page-range parsing, split-point computation, and list reordering utilities.
 * Safe for both Android runtime and plain-JVM unit tests.
 */
object PdfUtils {
    private val pdfHeaderBytes = "%PDF-".toByteArray(Charsets.US_ASCII)

    fun hasPdfMagicHeader(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < pdfHeaderBytes.size) return false
        val limit = min(headerBytes.size - pdfHeaderBytes.size, 1024)
        for (start in 0..limit) {
            var matched = true
            for (j in pdfHeaderBytes.indices) {
                if (headerBytes[start + j] != pdfHeaderBytes[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    fun parsePageRange(rangeSpec: String, totalPages: Int): Result<List<Int>> = runCatching {
        require(totalPages > 0) { "PDF has no pages." }
        val trimmed = rangeSpec.trim()
        require(trimmed.isNotEmpty()) { "Enter pages like 1-3 or 1, 4, 6." }
        val result = linkedSetOf<Int>()
        for (part in trimmed.split(",")) {
            val token = part.trim()
            if (token.isEmpty()) continue
            if (token.contains("-")) {
                val bounds = token.split("-")
                require(bounds.size == 2) { "Invalid range '$token'. Use format like 1-3." }
                val start = bounds[0].trim().toIntOrNull()
                    ?: error("Invalid start page in '$token'.")
                val end = bounds[1].trim().toIntOrNull()
                    ?: error("Invalid end page in '$token'.")
                require(start in 1..totalPages && end in 1..totalPages) {
                    "Page range '$token' is out of bounds (document has 1-$totalPages)."
                }
                require(start <= end) {
                    "Start page ($start) cannot be greater than end page ($end) in '$token'."
                }
                for (p in start..end) result.add(p - 1)
            } else {
                val single = token.toIntOrNull() ?: error("Invalid page number '$token'.")
                require(single in 1..totalPages) {
                    "Page $single is out of bounds (document has 1-$totalPages)."
                }
                result.add(single - 1)
            }
        }
        require(result.isNotEmpty()) { "Select at least one valid page." }
        result.toList()
    }

    fun splitAtPage(splitAfterOneBased: Int, totalPages: Int): Result<Pair<List<Int>, List<Int>>> = runCatching {
        require(totalPages >= 2) { "PDF must have at least 2 pages to split into two parts." }
        require(splitAfterOneBased in 1 until totalPages) {
            "Split point must be between 1 and ${totalPages - 1}."
        }
        val part1 = (0 until splitAfterOneBased).toList()
        val part2 = (splitAfterOneBased until totalPages).toList()
        part1 to part2
    }

    fun formatSelectedPagesLabel(indicesZeroBased: Collection<Int>): String {
        val sorted = indicesZeroBased.distinct().sorted().map { it + 1 }
        if (sorted.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var rangeStart = sorted.first()
        var prev = rangeStart
        for (i in 1 until sorted.size) {
            val curr = sorted[i]
            if (curr == prev + 1) {
                prev = curr
            } else {
                parts.add(if (rangeStart == prev) "$rangeStart" else "$rangeStart-$prev")
                rangeStart = curr
                prev = curr
            }
        }
        parts.add(if (rangeStart == prev) "$rangeStart" else "$rangeStart-$prev")
        return parts.joinToString(", ")
    }

    fun <T> moveItem(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return list
        val mutable = list.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }
}

object PdfProcessor {
    fun parsePageRange(rangeSpec: String, totalPages: Int): Result<List<Int>> =
        PdfUtils.parsePageRange(rangeSpec, totalPages)

    suspend fun inspectPdf(context: Context, uri: Uri): Result<PickedPdfInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = ExportHelper.getFileDisplayName(context, uri)
                val sizeBytes = ExportHelper.getFileSizeBytes(context, uri)
                require(sizeBytes > 0L) {
                    "\"$fileName\" is empty (0 bytes). Please choose a valid PDF file."
                }

                // Verify %PDF- signature before attempting native rendering
                val headerBuf = ByteArray(1024)
                val bytesRead = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.read(headerBuf)
                } ?: 0
                require(bytesRead > 0 && PdfUtils.hasPdfMagicHeader(headerBuf.copyOf(bytesRead))) {
                    "\"$fileName\" is not a valid PDF document (missing %PDF header)."
                }

                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Cannot open \"$fileName\".")
                val pageCount = try {
                    pfd.use { descriptor ->
                        PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
                    }
                } catch (_: SecurityException) {
                    error("\"$fileName\" is password-protected. Please unlock it before processing.")
                } catch (_: Exception) {
                    error("\"$fileName\" appears corrupted or uses an unsupported PDF structure.")
                }
                require(pageCount > 0) { "\"$fileName\" contains no readable pages." }

                PickedPdfInfo(
                    uri = uri,
                    fileName = fileName,
                    sizeBytes = sizeBytes,
                    pageCount = pageCount,
                )
            }
        }

    suspend fun renderPageThumbnails(
        context: Context,
        pdfInfo: PickedPdfInfo,
        maxThumbnails: Int = 24,
        thumbWidthPx: Int = 220,
    ): Result<List<PdfPageThumbnail>> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(pdfInfo.uri, "r")
                ?: error("Could not open ${pdfInfo.fileName}")
            val thumbs = mutableListOf<PdfPageThumbnail>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = min(renderer.pageCount, maxThumbnails)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val w = page.width.coerceAtLeast(1)
                            val h = page.height.coerceAtLeast(1)
                            val targetW = thumbWidthPx.coerceAtLeast(120)
                            val targetH = ((h.toFloat() / w.toFloat()) * targetW).toInt().coerceIn(120, 380)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            thumbs.add(PdfPageThumbnail(pageIndexZeroBased = i, bitmap = bmp))
                        }
                    }
                }
            }
            thumbs
        }
    }

    /**
     * Generates a clean local multi-page sample PDF inside app cacheDir so users
     * can test Merge, Split, Extract, and Compress immediately on any device.
     */
    suspend fun createSamplePdf(
        context: Context,
        fileName: String,
        title: String,
        pageCount: Int,
        accentColorInt: Int,
    ): Result<PickedPdfInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            try {
                for (p in 1..pageCount.coerceIn(1, 10)) {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, p).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColorInt }
                    canvas.drawRect(0f, 0f, 595f, 128f, headerPaint)

                    val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 28f
                        isFakeBoldText = true
                    }
                    canvas.drawText(title, 44f, 68f, headerTitle)

                    val headerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xE6FFFFFF.toInt()
                        textSize = 15f
                    }
                    canvas.drawText("ToolBoxHub Local Sample PDF • Page $p of $pageCount", 44f, 98f, headerSub)

                    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF1F5F9.toInt() }
                    canvas.drawRoundRect(RectF(44f, 168f, 551f, 350f), 16f, 16f, cardPaint)

                    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColorInt
                        textSize = 54f
                        isFakeBoldText = true
                    }
                    canvas.drawText("Page $p", 72f, 250f, badgePaint)

                    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF334155.toInt()
                        textSize = 16f
                    }
                    canvas.drawText("Generated locally on-device for instant PDF workflow testing.", 72f, 294f, bodyPaint)
                    canvas.drawText("No registration, no server upload, 100% private processing.", 72f, 322f, bodyPaint)

                    // Simulated content lines for clear thumbnail distinction
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt() }
                    for (line in 0..7) {
                        val y = 400f + line * 36f
                        val width = if (line % 3 == 2) 340f else 480f
                        canvas.drawRoundRect(RectF(44f, y, 44f + width, y + 14f), 7f, 7f, linePaint)
                    }

                    doc.finishPage(page)
                }

                val sampleDir = File(context.cacheDir, "sample_pdfs").apply { mkdirs() }
                val outFile = File(sampleDir, fileName)
                outFile.outputStream().use { doc.writeTo(it) }
                PickedPdfInfo(
                    uri = Uri.fromFile(outFile),
                    fileName = fileName,
                    sizeBytes = outFile.length(),
                    pageCount = pageCount,
                )
            } finally {
                doc.close()
            }
        }
    }

    suspend fun createSampleImageUris(context: Context): Result<List<Uri>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "sample_jpgs").apply { mkdirs() }
            val configs = listOf(
                Triple("sample_slide_1.jpg", "Slide 1 — ToolBoxHub", 0xFF2563EB.toInt()),
                Triple("sample_slide_2.jpg", "Slide 2 — JPG to PDF", 0xFF7C3AED.toInt()),
            )
            configs.map { (name, title, bgColor) ->
                val bmp = Bitmap.createBitmap(1200, 850, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(bgColor)
                val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawRoundRect(RectF(90f, 120f, 1110f, 730f), 36f, 36f, card)
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = 0xFF0F172A.toInt()
                    textSize = 64f
                    isFakeBoldText = true
                }
                canvas.drawText(title, 150f, 350f, titlePaint)
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = 0xFF475569.toInt()
                    textSize = 36f
                }
                canvas.drawText("1200 × 850 px • Local Sample JPEG Image", 150f, 430f, subPaint)
                val file = File(dir, name)
                file.outputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                bmp.recycle()
                Uri.fromFile(file)
            }
        }
    }

    suspend fun mergePdfs(
        context: Context,
        pdfs: List<PickedPdfInfo>,
    ): Result<ProcessedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfs.size >= 2) { "Select at least 2 PDF files to merge." }
            val outputDoc = PdfDocument()
            var outPageNumber = 1
            try {
                for (pdfInfo in pdfs) {
                    val pfd = context.contentResolver.openFileDescriptor(pdfInfo.uri, "r")
                        ?: error("Could not read ${pdfInfo.fileName}")
                    pfd.use { descriptor ->
                        PdfRenderer(descriptor).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { page ->
                                    val w = page.width.coerceAtLeast(1)
                                    val h = page.height.coerceAtLeast(1)
                                    val scale = min(2f, 1600f / maxOf(w, h).coerceAtLeast(1))
                                    val bmpW = (w * scale).toInt().coerceAtLeast(1)
                                    val bmpH = (h * scale).toInt().coerceAtLeast(1)
                                    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                    bitmap.eraseColor(Color.WHITE)
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                    val pageInfo = PdfDocument.PageInfo.Builder(w, h, outPageNumber++).create()
                                    val outPage = outputDoc.startPage(pageInfo)
                                    outPage.canvas.drawBitmap(
                                        bitmap,
                                        null,
                                        Rect(0, 0, w, h),
                                        Paint(Paint.FILTER_BITMAP_FLAG),
                                    )
                                    outputDoc.finishPage(outPage)
                                    bitmap.recycle()
                                }
                            }
                        }
                    }
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    outputDoc.writeTo(out)
                    out.toByteArray()
                }
                ProcessedPdfResult(
                    bytes = bytes,
                    pageCount = outPageNumber - 1,
                    suggestedFileName = "toolboxhub_merged.pdf",
                    label = "Merged PDF",
                )
            } finally {
                outputDoc.close()
            }
        }
    }

    suspend fun extractPages(
        context: Context,
        pdfInfo: PickedPdfInfo,
        pageIndicesZeroBased: List<Int>,
        fileSuffix: String = "extracted",
        resultLabel: String = "Extracted PDF",
    ): Result<ProcessedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(pageIndicesZeroBased.isNotEmpty()) { "Select at least one page." }
            val outputDoc = PdfDocument()
            var outPageNumber = 1
            try {
                val pfd = context.contentResolver.openFileDescriptor(pdfInfo.uri, "r")
                    ?: error("Could not read ${pdfInfo.fileName}")
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        for (index in pageIndicesZeroBased) {
                            require(index in 0 until renderer.pageCount) {
                                "Page ${index + 1} is out of bounds."
                            }
                            renderer.openPage(index).use { page ->
                                val w = page.width.coerceAtLeast(1)
                                val h = page.height.coerceAtLeast(1)
                                val scale = min(2f, 1600f / maxOf(w, h).coerceAtLeast(1))
                                val bitmap = Bitmap.createBitmap(
                                    (w * scale).toInt().coerceAtLeast(1),
                                    (h * scale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888,
                                )
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val pageInfo = PdfDocument.PageInfo.Builder(w, h, outPageNumber++).create()
                                val outPage = outputDoc.startPage(pageInfo)
                                outPage.canvas.drawBitmap(
                                    bitmap,
                                    null,
                                    Rect(0, 0, w, h),
                                    Paint(Paint.FILTER_BITMAP_FLAG),
                                )
                                outputDoc.finishPage(outPage)
                                bitmap.recycle()
                            }
                        }
                    }
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    outputDoc.writeTo(out)
                    out.toByteArray()
                }
                val baseName = pdfInfo.fileName.substringBeforeLast('.').ifBlank { "document" }
                ProcessedPdfResult(
                    bytes = bytes,
                    pageCount = outPageNumber - 1,
                    suggestedFileName = "${baseName}_${fileSuffix}.pdf",
                    label = resultLabel,
                )
            } finally {
                outputDoc.close()
            }
        }
    }

    suspend fun splitPdf(
        context: Context,
        pdfInfo: PickedPdfInfo,
        pageIndicesZeroBased: List<Int>,
    ): Result<ProcessedPdfResult> = extractPages(
        context = context,
        pdfInfo = pdfInfo,
        pageIndicesZeroBased = pageIndicesZeroBased,
        fileSuffix = "split",
        resultLabel = "Split PDF",
    )

    suspend fun splitPdfIntoTwoParts(
        context: Context,
        pdfInfo: PickedPdfInfo,
        splitAfterPageOneBased: Int,
    ): Result<List<ProcessedPdfResult>> = runCatching {
        val (part1Idx, part2Idx) = PdfUtils.splitAtPage(splitAfterPageOneBased, pdfInfo.pageCount).getOrThrow()
        val p1 = extractPages(
            context = context,
            pdfInfo = pdfInfo,
            pageIndicesZeroBased = part1Idx,
            fileSuffix = "part1_p1-${splitAfterPageOneBased}",
            resultLabel = "Part 1 (Pages 1–$splitAfterPageOneBased)",
        ).getOrThrow()
        val p2 = extractPages(
            context = context,
            pdfInfo = pdfInfo,
            pageIndicesZeroBased = part2Idx,
            fileSuffix = "part2_p${splitAfterPageOneBased + 1}-${pdfInfo.pageCount}",
            resultLabel = "Part 2 (Pages ${splitAfterPageOneBased + 1}–${pdfInfo.pageCount})",
        ).getOrThrow()
        listOf(p1, p2)
    }

    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        pageSize: PdfPageSizePreset,
        marginPt: Int = 28,
    ): Result<ProcessedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageUris.isNotEmpty()) { "Select at least one JPG, PNG, or WebP image." }
            val outputDoc = PdfDocument()
            var pageNumber = 1
            try {
                for ((idx, uri) in imageUris.withIndex()) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                        "Image #${idx + 1} is not a valid JPG, PNG, or WebP file."
                    }
                    var sample = 1
                    while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) {
                        sample *= 2
                    }
                    val bitmap = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(
                            it,
                            null,
                            BitmapFactory.Options().apply { inSampleSize = sample },
                        )
                    } ?: error("Could not decode image #${idx + 1}.")

                    val pageW: Int
                    val pageH: Int
                    if (pageSize == PdfPageSizePreset.FIT_IMAGE) {
                        pageW = bitmap.width.coerceIn(200, 1200)
                        pageH = ((bitmap.height.toFloat() / bitmap.width.toFloat()) * pageW).toInt()
                            .coerceIn(200, 1800)
                    } else {
                        pageW = pageSize.widthPt
                        pageH = pageSize.heightPt
                    }

                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber++).create()
                    val page = outputDoc.startPage(pageInfo)
                    val canvas: Canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val effectiveMargin = if (pageSize == PdfPageSizePreset.FIT_IMAGE) 0 else marginPt
                    val availW = (pageW - effectiveMargin * 2).coerceAtLeast(1)
                    val availH = (pageH - effectiveMargin * 2).coerceAtLeast(1)
                    val ratio = min(
                        availW.toFloat() / bitmap.width.toFloat(),
                        availH.toFloat() / bitmap.height.toFloat(),
                    )
                    val drawW = (bitmap.width * ratio).toInt()
                    val drawH = (bitmap.height * ratio).toInt()
                    val left = (pageW - drawW) / 2
                    val top = (pageH - drawH) / 2

                    canvas.drawBitmap(
                        bitmap,
                        null,
                        Rect(left, top, left + drawW, top + drawH),
                        Paint(Paint.FILTER_BITMAP_FLAG),
                    )
                    outputDoc.finishPage(page)
                    bitmap.recycle()
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    outputDoc.writeTo(out)
                    out.toByteArray()
                }
                ProcessedPdfResult(
                    bytes = bytes,
                    pageCount = pageNumber - 1,
                    suggestedFileName = "toolboxhub_images.pdf",
                    label = "Images PDF",
                )
            } finally {
                outputDoc.close()
            }
        }
    }

    suspend fun compressPdf(
        context: Context,
        pdfInfo: PickedPdfInfo,
        level: PdfCompressionLevel,
    ): Result<ProcessedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outputDoc = PdfDocument()
            var outPageNumber = 1
            try {
                val pfd = context.contentResolver.openFileDescriptor(pdfInfo.uri, "r")
                    ?: error("Could not read ${pdfInfo.fileName}")
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val w = page.width.coerceAtLeast(1)
                                val h = page.height.coerceAtLeast(1)
                                val renderW = (w * level.renderScale).toInt().coerceIn(200, 1400)
                                val renderH = (h * level.renderScale).toInt().coerceIn(200, 1800)

                                val rawBitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                rawBitmap.eraseColor(Color.WHITE)
                                page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val jpegBytes = ByteArrayOutputStream().use { out ->
                                    rawBitmap.compress(Bitmap.CompressFormat.JPEG, level.jpegQuality, out)
                                    out.toByteArray()
                                }
                                rawBitmap.recycle()

                                val compressedBmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                                val pageInfo = PdfDocument.PageInfo.Builder(w, h, outPageNumber++).create()
                                val outPage = outputDoc.startPage(pageInfo)
                                outPage.canvas.drawBitmap(
                                    compressedBmp,
                                    null,
                                    Rect(0, 0, w, h),
                                    Paint(Paint.FILTER_BITMAP_FLAG),
                                )
                                outputDoc.finishPage(outPage)
                                compressedBmp.recycle()
                            }
                        }
                    }
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    outputDoc.writeTo(out)
                    out.toByteArray()
                }
                val baseName = pdfInfo.fileName.substringBeforeLast('.').ifBlank { "document" }
                ProcessedPdfResult(
                    bytes = bytes,
                    pageCount = outPageNumber - 1,
                    suggestedFileName = "${baseName}_compressed.pdf",
                    label = "Compressed PDF",
                )
            } finally {
                outputDoc.close()
            }
        }
    }
}
