package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ImageOutputFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    JPEG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp"),
}

data class LoadedImageInfo(
    val uri: Uri?,
    val fileName: String,
    val sourceFormatLabel: String,
    val originalSizeBytes: Long,
    val width: Int,
    val height: Int,
    val previewBitmap: Bitmap,
    val inMemorySourceBitmap: Bitmap? = null,
)

data class ProcessedImageResult(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val format: ImageOutputFormat,
    val suggestedFileName: String,
    val previewBitmap: Bitmap,
)

data class CompressionMetrics(
    val originalBytes: Long,
    val finalBytes: Long,
    val savedBytes: Long,
    val reductionPercent: Double,
    val isSmaller: Boolean,
    val formattedSummary: String,
)

/**
 * Pure-Kotlin image math, dimension scaling, and compression percentage helpers.
 * Safe to invoke on Android and plain JVM unit tests.
 */
object ImageStatsMath {
    const val MIN_DIMENSION_PX = 16
    const val MAX_DIMENSION_PX = 4096

    fun computeCompressionMetrics(originalBytes: Long, finalBytes: Long): CompressionMetrics {
        val safeOriginal = originalBytes.coerceAtLeast(0L)
        val safeFinal = finalBytes.coerceAtLeast(0L)
        val saved = safeOriginal - safeFinal
        val pct = if (safeOriginal > 0L) {
            (saved.toDouble() / safeOriginal.toDouble()) * 100.0
        } else {
            0.0
        }
        val roundedAbs = String.format(Locale.US, "%.1f", abs(pct)).trimEnd('0').trimEnd('.')
        val summary = when {
            safeOriginal == 0L -> "0%"
            saved > 0L -> "-$roundedAbs%"
            saved < 0L -> "+$roundedAbs%"
            else -> "0%"
        }
        return CompressionMetrics(
            originalBytes = safeOriginal,
            finalBytes = safeFinal,
            savedBytes = saved,
            reductionPercent = pct,
            isSmaller = saved >= 0L,
            formattedSummary = summary,
        )
    }

    fun calculateScaledDimensions(
        originalWidth: Int,
        originalHeight: Int,
        requestedWidth: Int?,
        requestedHeight: Int?,
        lockAspect: Boolean,
    ): Pair<Int, Int> {
        val safeOrigW = originalWidth.coerceAtLeast(1)
        val safeOrigH = originalHeight.coerceAtLeast(1)
        return when {
            requestedWidth != null && requestedHeight != null && !lockAspect -> {
                requestedWidth.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX) to
                    requestedHeight.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
            }

            requestedWidth != null && requestedWidth > 0 -> {
                val w = requestedWidth.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                val h = if (lockAspect) {
                    ((w.toDouble() / safeOrigW) * safeOrigH).roundToInt()
                        .coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                } else {
                    (requestedHeight ?: safeOrigH).coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                }
                w to h
            }

            requestedHeight != null && requestedHeight > 0 -> {
                val h = requestedHeight.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                val w = if (lockAspect) {
                    ((h.toDouble() / safeOrigH) * safeOrigW).roundToInt()
                        .coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                } else {
                    safeOrigW.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                }
                w to h
            }

            else -> safeOrigW.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX) to
                safeOrigH.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
        }
    }

    fun detectSourceFormatLabel(mimeType: String?, fileName: String): String {
        val lowerMime = mimeType?.lowercase(Locale.US).orEmpty()
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when {
            lowerMime.contains("jpeg") || lowerMime.contains("jpg") || ext == "jpg" || ext == "jpeg" -> "JPG"
            lowerMime.contains("png") || ext == "png" -> "PNG"
            lowerMime.contains("webp") || ext == "webp" -> "WebP"
            lowerMime.contains("heic") || lowerMime.contains("heif") || ext == "heic" -> "HEIC"
            else -> "Image"
        }
    }

    fun suggestOutputFileName(
        originalFileName: String,
        outputFormat: ImageOutputFormat,
        suffix: String,
    ): String {
        val baseName = originalFileName
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .trim('_')
            .ifBlank { "toolboxhub_image" }
        val cleanSuffix = suffix.trim('_').ifBlank { "processed" }
        return "${baseName}_${cleanSuffix}.${outputFormat.extension}"
    }
}

object ImageProcessor {
    suspend fun loadImageInfo(context: Context, uri: Uri): Result<LoadedImageInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val originalSize = ExportHelper.getFileSizeBytes(context, uri)
                val fileName = ExportHelper.getFileDisplayName(context, uri)
                val mimeType = context.contentResolver.getType(uri)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                    "Could not decode selected image. Please choose a valid JPG, PNG, or WebP file."
                }

                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1200, 1200)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val preview = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: error("Failed to load image preview.")

                LoadedImageInfo(
                    uri = uri,
                    fileName = fileName,
                    sourceFormatLabel = ImageStatsMath.detectSourceFormatLabel(mimeType, fileName),
                    originalSizeBytes = originalSize,
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    previewBitmap = preview,
                )
            }
        }

    /**
     * Generates a crisp local sample photo on-device so users can immediately test
     * compression, resizing, and format conversion without needing files in gallery.
     */
    suspend fun createSampleImage(asPngWithAlpha: Boolean = false): LoadedImageInfo =
        withContext(Dispatchers.Default) {
            val w = 1280
            val h = 800
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            if (!asPngWithAlpha) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        intArrayOf(0xFF1E40AF.toInt(), 0xFF4F46E5.toInt(), 0xFF7C3AED.toInt()),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            }

            // Geometric layered artwork for clear visual compression inspection
            val circlePaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5538BDF8 }
            canvas.drawCircle(w * 0.22f, h * 0.30f, 220f, circlePaint1)

            val circlePaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55F472B6 }
            canvas.drawCircle(w * 0.80f, h * 0.72f, 260f, circlePaint2)

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF0FFFFFF.toInt() }
            canvas.drawRoundRect(RectF(140f, 170f, w - 140f, h - 170f), 42f, 42f, cardPaint)

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() }
            canvas.drawRoundRect(RectF(200f, 240f, 480f, 290f), 25f, 25f, accentPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 72f
                isFakeBoldText = true
            }
            canvas.drawText("ToolBoxHub Sample", 200f, 405f, titlePaint)

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF475569.toInt()
                textSize = 38f
            }
            canvas.drawText("1280 × 800 px • Local On-Device Canvas Test", 200f, 475f, subPaint)

            // Color swatches to showcase compression fidelity
            val swatches = listOf(0xFF2563EB, 0xFF7C3AED, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444)
            swatches.forEachIndexed { index, hex ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hex.toInt() }
                val left = 200f + index * 145f
                canvas.drawRoundRect(RectF(left, 530f, left + 118f, 595f), 18f, 18f, p)
            }

            val encodeStream = ByteArrayOutputStream()
            val fmt = if (asPngWithAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            bmp.compress(fmt, if (asPngWithAlpha) 100 else 96, encodeStream)
            val sampleBytes = encodeStream.toByteArray()

            LoadedImageInfo(
                uri = null,
                fileName = if (asPngWithAlpha) "sample_graphic.png" else "sample_photo.jpg",
                sourceFormatLabel = if (asPngWithAlpha) "PNG" else "JPG",
                originalSizeBytes = sampleBytes.size.toLong(),
                width = w,
                height = h,
                previewBitmap = bmp,
                inMemorySourceBitmap = bmp,
            )
        }

    suspend fun processImage(
        context: Context,
        source: LoadedImageInfo,
        outputFormat: ImageOutputFormat,
        quality: Int = 82,
        targetWidth: Int? = null,
        targetHeight: Int? = null,
        flattenBackgroundColor: Int = Color.WHITE,
        losslessWebp: Boolean = false,
        fileSuffix: String = "processed",
    ): Result<ProcessedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap: Bitmap = when {
                source.inMemorySourceBitmap != null -> source.inMemorySourceBitmap
                source.uri != null -> {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(source.uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    val maxDim = 3840
                    val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim, maxDim)
                    context.contentResolver.openInputStream(source.uri)?.use {
                        BitmapFactory.decodeStream(
                            it,
                            null,
                            BitmapFactory.Options().apply { inSampleSize = sample },
                        )
                    } ?: error("Unable to read image from device.")
                }
                else -> error("No image selected.")
            }

            val resizedBitmap = if (targetWidth != null && targetHeight != null &&
                targetWidth > 0 && targetHeight > 0 &&
                (targetWidth != sourceBitmap.width || targetHeight != sourceBitmap.height)
            ) {
                val safeW = targetWidth.coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX)
                val safeH = targetHeight.coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX)
                Bitmap.createScaledBitmap(sourceBitmap, safeW, safeH, true)
            } else {
                sourceBitmap
            }

            val finalBitmap = if (outputFormat == ImageOutputFormat.JPEG && resizedBitmap.hasAlpha()) {
                val flattened = Bitmap.createBitmap(
                    resizedBitmap.width,
                    resizedBitmap.height,
                    Bitmap.Config.ARGB_8888,
                )
                val canvas = Canvas(flattened)
                canvas.drawColor(flattenBackgroundColor)
                canvas.drawBitmap(resizedBitmap, 0f, 0f, null)
                flattened
            } else {
                resizedBitmap
            }

            val outStream = ByteArrayOutputStream()
            val clampedQuality = quality.coerceIn(5, 100)
            val compressFormat = when (outputFormat) {
                ImageOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageOutputFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageOutputFormat.WEBP -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        if (losslessWebp) Bitmap.CompressFormat.WEBP_LOSSLESS
                        else Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                }
            }
            val compressedOk = finalBitmap.compress(compressFormat, clampedQuality, outStream)
            require(compressedOk) { "Could not encode image as ${outputFormat.label}." }
            val bytes = outStream.toByteArray()
            val outWidth = finalBitmap.width
            val outHeight = finalBitmap.height

            val previewBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, previewBounds)
            val previewSample = calculateInSampleSize(previewBounds.outWidth, previewBounds.outHeight, 1200, 1200)
            val previewDecoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = previewSample },
            ) ?: finalBitmap

            if (finalBitmap !== previewDecoded && finalBitmap !== resizedBitmap && finalBitmap !== source.inMemorySourceBitmap) {
                finalBitmap.recycle()
            }
            if (resizedBitmap !== previewDecoded && resizedBitmap !== sourceBitmap && resizedBitmap !== source.inMemorySourceBitmap) {
                resizedBitmap.recycle()
            }
            if (sourceBitmap !== previewDecoded && sourceBitmap !== source.inMemorySourceBitmap) {
                sourceBitmap.recycle()
            }

            val suggestedName = ImageStatsMath.suggestOutputFileName(
                originalFileName = source.fileName,
                outputFormat = outputFormat,
                suffix = fileSuffix,
            )

            ProcessedImageResult(
                bytes = bytes,
                width = outWidth,
                height = outHeight,
                format = outputFormat,
                suggestedFileName = suggestedName,
                previewBitmap = previewDecoded,
            )
        }
    }

    /**
     * Saves processed image directly to Pictures/ToolBoxHub via Scoped Storage (API 29+)
     * with zero storage permissions required.
     */
    suspend fun saveToGalleryIfSupported(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "Direct gallery save requires Android 10+. Use Download to choose a folder."
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ToolBoxHub")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create image entry in Photos.")
            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Failed to write image bytes.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
            "Saved to Pictures/ToolBoxHub/$fileName"
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
