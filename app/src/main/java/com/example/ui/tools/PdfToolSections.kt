package com.example.ui.tools

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ExportHelper
import com.example.engine.ImageStatsMath
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfMarginPreset
import com.example.engine.PdfPageSizePreset
import com.example.engine.PdfPageThumbnail
import com.example.engine.PdfUtils
import com.example.engine.PickedPdfInfo
import com.example.engine.ProcessedPdfResult
import com.example.ui.components.ExportActionRow
import com.example.ui.components.FilePickerDropzone
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.SuccessGreen
import kotlin.math.roundToInt

internal enum class SplitPdfMode(val label: String) {
    CUSTOM_RANGE("Select Pages / Range"),
    SPLIT_IN_TWO("Split into 2 PDFs"),
}

@Composable
internal fun PdfErrorCard(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_error_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
internal fun MergePdfSection(
    pickedPdfs: List<PickedPdfInfo>,
    accentColor: Color,
    isProcessing: Boolean,
    onPickMultiplePdfs: () -> Unit,
    onLoadSamplePdfs: () -> Unit,
    onMovePdf: (Int, Int) -> Unit,
    onRemovePdf: (Int) -> Unit,
    onClearAll: () -> Unit,
    onMerge: () -> Unit,
) {
    if (pickedPdfs.isEmpty()) {
        FilePickerDropzone(
            title = "Select PDF Files to Merge",
            subtitle = "Upload 2 or more PDF files, reorder their sequence, and merge them locally.",
            buttonLabel = "Select PDFs",
            accentColor = accentColor,
            icon = Icons.Rounded.PictureAsPdf,
            testTagName = "pick_merge_pdfs_button",
            onPick = onPickMultiplePdfs,
        )
        OutlinedButton(
            onClick = onLoadSamplePdfs,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sample_merge_pdfs_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Try Sample PDFs (2 Files)")
        }
        return
    }

    ToolSectionCard(
        title = "Files to Merge (${pickedPdfs.size})",
        subtitle = "Total: ${pickedPdfs.sumOf { it.pageCount }} pages • ${ExportHelper.formatFileSize(pickedPdfs.sumOf { it.sizeBytes })} • Use arrows to reorder",
        trailing = {
            OutlinedButton(
                onClick = onPickMultiplePdfs,
                modifier = Modifier.testTag("add_more_pdfs_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        },
    ) {
        pickedPdfs.forEachIndexed { idx, pdf ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${pdf.fileName}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${pdf.pageCount} pages • ${ExportHelper.formatFileSize(pdf.sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { onMovePdf(idx, idx - 1) },
                        enabled = idx > 0,
                        modifier = Modifier.testTag("move_up_pdf_$idx"),
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                    }
                    IconButton(
                        onClick = { onMovePdf(idx, idx + 1) },
                        enabled = idx < pickedPdfs.lastIndex,
                        modifier = Modifier.testTag("move_down_pdf_$idx"),
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                    }
                    IconButton(
                        onClick = { onRemovePdf(idx) },
                        modifier = Modifier.testTag("remove_pdf_$idx"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                    }
                }
            }
        }

        if (pickedPdfs.size < 2) {
            Text(
                text = "Add at least one more PDF file to enable merging.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClearAll,
                modifier = Modifier.defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Clear")
            }
            Button(
                onClick = onMerge,
                enabled = pickedPdfs.size >= 2 && !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("merge_pdf_action"),
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Merge ${pickedPdfs.size} PDFs", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun SplitPdfSection(
    currentPdf: PickedPdfInfo?,
    splitMode: SplitPdfMode,
    splitRangeInput: String,
    splitAfterPage: Int,
    accentColor: Color,
    isProcessing: Boolean,
    onPickSinglePdf: () -> Unit,
    onLoadSamplePdf: () -> Unit,
    onSplitModeChange: (SplitPdfMode) -> Unit,
    onRangeChange: (String) -> Unit,
    onSplitAfterPageChange: (Int) -> Unit,
    onSplitAction: () -> Unit,
) {
    if (currentPdf == null) {
        FilePickerDropzone(
            title = "Select a PDF to Split",
            subtitle = "Select specific page ranges or divide a PDF cleanly into two separate documents.",
            buttonLabel = "Choose PDF",
            accentColor = accentColor,
            icon = Icons.Rounded.PictureAsPdf,
            testTagName = "pick_split_pdf_button",
            onPick = onPickSinglePdf,
        )
        OutlinedButton(
            onClick = onLoadSamplePdf,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sample_split_pdf_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Try Sample PDF (5 Pages)")
        }
        return
    }

    ToolSectionCard(
        title = currentPdf.fileName,
        subtitle = "${currentPdf.pageCount} pages • ${ExportHelper.formatFileSize(currentPdf.sizeBytes)}",
        trailing = {
            OutlinedButton(onClick = onPickSinglePdf) { Text("Change") }
        },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            SplitPdfMode.entries.forEach { mode ->
                FilterChip(
                    selected = splitMode == mode,
                    onClick = { onSplitModeChange(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("split_mode_${mode.name.lowercase()}"),
                )
            }
        }

        if (splitMode == SplitPdfMode.CUSTOM_RANGE) {
            OutlinedTextField(
                value = splitRangeInput,
                onValueChange = onRangeChange,
                label = { Text("Pages to split (e.g. 1-3, 5)") },
                supportingText = { Text("Valid range: 1 to ${currentPdf.pageCount}") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("split_range_input"),
            )
            val mid = (currentPdf.pageCount / 2).coerceAtLeast(1)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onRangeChange("1-$mid") },
                    label = { Text("First Half (1-$mid)") },
                )
                if (currentPdf.pageCount > mid) {
                    FilterChip(
                        selected = false,
                        onClick = { onRangeChange("${mid + 1}-${currentPdf.pageCount}") },
                        label = { Text("Second Half (${mid + 1}-${currentPdf.pageCount})") },
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        val odds = (1..currentPdf.pageCount step 2).joinToString(", ")
                        onRangeChange(odds)
                    },
                    label = { Text("Odd Pages") },
                )
                if (currentPdf.pageCount >= 2) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val evens = (2..currentPdf.pageCount step 2).joinToString(", ")
                            onRangeChange(evens)
                        },
                        label = { Text("Even Pages") },
                    )
                }
            }
        } else {
            if (currentPdf.pageCount < 2) {
                Text(
                    text = "This PDF has only 1 page. Upload a multi-page PDF to split into two parts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                val safeSplit = splitAfterPage.coerceIn(1, currentPdf.pageCount - 1)
                Text(
                    text = "Split after page $safeSplit",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Part 1: Pages 1–$safeSplit   •   Part 2: Pages ${safeSplit + 1}–${currentPdf.pageCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (currentPdf.pageCount > 2) {
                    Slider(
                        value = safeSplit.toFloat(),
                        onValueChange = { onSplitAfterPageChange(it.roundToInt()) },
                        valueRange = 1f..(currentPdf.pageCount - 1).toFloat(),
                        steps = (currentPdf.pageCount - 3).coerceAtLeast(0),
                        modifier = Modifier.testTag("split_point_slider"),
                    )
                }
            }
        }

        Button(
            onClick = onSplitAction,
            enabled = !isProcessing && (splitMode == SplitPdfMode.CUSTOM_RANGE || currentPdf.pageCount >= 2),
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("split_pdf_action"),
        ) {
            if (isProcessing) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = if (splitMode == SplitPdfMode.SPLIT_IN_TWO) "Split into 2 PDFs" else "Split Selected Pages",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun PdfPageExtractorSection(
    currentPdf: PickedPdfInfo?,
    thumbnails: List<PdfPageThumbnail>,
    selectedPagesZeroBased: Set<Int>,
    rangeInput: String,
    accentColor: Color,
    isProcessing: Boolean,
    onPickSinglePdf: () -> Unit,
    onLoadSamplePdf: () -> Unit,
    onTogglePage: (Int) -> Unit,
    onSelectPages: (Set<Int>) -> Unit,
    onRangeInputChange: (String) -> Unit,
    onExtractAction: () -> Unit,
) {
    if (currentPdf == null) {
        FilePickerDropzone(
            title = "Select a PDF to Extract Pages",
            subtitle = "Preview page thumbnails, tap the exact pages you want, and download a clean new PDF.",
            buttonLabel = "Choose PDF",
            accentColor = accentColor,
            icon = Icons.Rounded.PictureAsPdf,
            testTagName = "pick_extract_pdf_button",
            onPick = onPickSinglePdf,
        )
        OutlinedButton(
            onClick = onLoadSamplePdf,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sample_extract_pdf_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Try Sample PDF (5 Pages)")
        }
        return
    }

    ToolSectionCard(
        title = currentPdf.fileName,
        subtitle = "${selectedPagesZeroBased.size} of ${currentPdf.pageCount} pages selected • ${ExportHelper.formatFileSize(currentPdf.sizeBytes)}",
        trailing = {
            OutlinedButton(onClick = onPickSinglePdf) { Text("Change") }
        },
    ) {
        // Quick selection helpers
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = selectedPagesZeroBased.size == currentPdf.pageCount,
                onClick = { onSelectPages((0 until currentPdf.pageCount).toSet()) },
                label = { Text("Select All") },
            )
            FilterChip(
                selected = false,
                onClick = { onSelectPages((0 until currentPdf.pageCount step 2).toSet()) },
                label = { Text("Odd Pages") },
            )
            if (currentPdf.pageCount >= 2) {
                FilterChip(
                    selected = false,
                    onClick = { onSelectPages((1 until currentPdf.pageCount step 2).toSet()) },
                    label = { Text("Even Pages") },
                )
            }
            FilterChip(
                selected = false,
                onClick = { onSelectPages(emptySet()) },
                label = { Text("Clear") },
            )
        }

        // Visual page thumbnail picker
        if (thumbnails.isNotEmpty()) {
            Text(
                text = "Tap pages to select or deselect",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(thumbnails, key = { it.pageIndexZeroBased }) { thumb ->
                    val isSelected = thumb.pageIndexZeroBased in selectedPagesZeroBased
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        color = if (isSelected) accentColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(114.dp)
                            .clickable { onTogglePage(thumb.pageIndexZeroBased) }
                            .testTag("extract_page_thumb_${thumb.pageIndexZeroBased + 1}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box {
                                Image(
                                    bitmap = thumb.bitmap.asImageBitmap(),
                                    contentDescription = "Page ${thumb.pageIndexZeroBased + 1} preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(132.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White),
                                )
                                if (isSelected) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accentColor,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.padding(2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Page ${thumb.pageIndexZeroBased + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            if (currentPdf.pageCount > thumbnails.size) {
                Text(
                    text = "Showing thumbnails for first ${thumbnails.size} pages. Use the range box below to pick any page up to ${currentPdf.pageCount}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = rangeInput,
            onValueChange = onRangeInputChange,
            label = { Text("Selected pages (e.g. 1, 3-5)") },
            supportingText = {
                val preview = PdfUtils.formatSelectedPagesLabel(selectedPagesZeroBased)
                Text(if (preview.isNotEmpty()) "Active selection: $preview" else "Tap thumbnails above or enter page numbers")
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("extract_range_input"),
        )

        Button(
            onClick = onExtractAction,
            enabled = !isProcessing && rangeInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("extract_pdf_action"),
        ) {
            if (isProcessing) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("Extract Pages to PDF", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun JpgToPdfSection(
    pickedImageUris: List<Uri>,
    imageDisplayNames: List<String>,
    pageSizePreset: PdfPageSizePreset,
    marginPreset: PdfMarginPreset,
    accentColor: Color,
    isProcessing: Boolean,
    onPickPhotos: () -> Unit,
    onBrowseImageFiles: () -> Unit,
    onLoadSamplePhotos: () -> Unit,
    onMoveImage: (Int, Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onClearAll: () -> Unit,
    onPageSizeChange: (PdfPageSizePreset) -> Unit,
    onMarginChange: (PdfMarginPreset) -> Unit,
    onConvert: () -> Unit,
) {
    if (pickedImageUris.isEmpty()) {
        FilePickerDropzone(
            title = "Select JPG Images for PDF",
            subtitle = "Pick one or multiple JPG, JPEG, PNG, or WebP images and assemble them into a PDF.",
            buttonLabel = "Select Photos",
            accentColor = accentColor,
            icon = Icons.Rounded.Image,
            testTagName = "pick_jpg_to_pdf_button",
            onPick = onPickPhotos,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onBrowseImageFiles,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("browse_jpg_to_pdf_files_button"),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Browse Files")
            }
            OutlinedButton(
                onClick = onLoadSamplePhotos,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("sample_jpg_to_pdf_button"),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Try Sample")
            }
        }
        return
    }

    ToolSectionCard(
        title = "${pickedImageUris.size} Image(s) Queued",
        subtitle = "Each image becomes one PDF page • Reorder with arrows",
        trailing = {
            OutlinedButton(onClick = onPickPhotos) { Text("Add More") }
        },
    ) {
        pickedImageUris.forEachIndexed { idx, _ ->
            val label = imageDisplayNames.getOrElse(idx) { "Image ${idx + 1}" }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 1}. $label",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onMoveImage(idx, idx - 1) }, enabled = idx > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move image up")
                    }
                    IconButton(onClick = { onMoveImage(idx, idx + 1) }, enabled = idx < pickedImageUris.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move image down")
                    }
                    IconButton(onClick = { onRemoveImage(idx) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove image")
                    }
                }
            }
        }

        Text("Page Size", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            PdfPageSizePreset.entries.forEach { preset ->
                FilterChip(
                    selected = pageSizePreset == preset,
                    onClick = { onPageSizeChange(preset) },
                    label = { Text(preset.label) },
                )
            }
        }

        if (pageSizePreset != PdfPageSizePreset.FIT_IMAGE) {
            Text("Page Margin", style = MaterialTheme.typography.labelLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                PdfMarginPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = marginPreset == preset,
                        onClick = { onMarginChange(preset) },
                        label = { Text(preset.label) },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClearAll,
                modifier = Modifier.defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Clear")
            }
            Button(
                onClick = onConvert,
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("convert_jpg_to_pdf_action"),
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Create PDF (${pickedImageUris.size} Pages)", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun PdfCompressorSection(
    currentPdf: PickedPdfInfo?,
    compressionLevel: PdfCompressionLevel,
    accentColor: Color,
    isProcessing: Boolean,
    onPickSinglePdf: () -> Unit,
    onLoadSamplePdf: () -> Unit,
    onLevelChange: (PdfCompressionLevel) -> Unit,
    onCompress: () -> Unit,
) {
    if (currentPdf == null) {
        FilePickerDropzone(
            title = "Select a PDF to Compress",
            subtitle = "Optimize page rendering locally to shrink PDF size for email and mobile sharing.",
            buttonLabel = "Choose PDF",
            accentColor = accentColor,
            icon = Icons.Rounded.PictureAsPdf,
            testTagName = "pick_compress_pdf_button",
            onPick = onPickSinglePdf,
        )
        OutlinedButton(
            onClick = onLoadSamplePdf,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sample_compress_pdf_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Try Sample PDF (5 Pages)")
        }
        return
    }

    ToolSectionCard(
        title = currentPdf.fileName,
        subtitle = "${currentPdf.pageCount} pages • Original: ${ExportHelper.formatFileSize(currentPdf.sizeBytes)}",
        trailing = {
            OutlinedButton(onClick = onPickSinglePdf) { Text("Change") }
        },
    ) {
        Text("Compression Strength", style = MaterialTheme.typography.labelLarge)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PdfCompressionLevel.entries.forEach { lvl ->
                val selected = compressionLevel == lvl
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    onClick = { onLevelChange(lvl) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lvl.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                lvl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Text(
                                text = "Selected",
                                color = accentColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = onCompress,
            enabled = !isProcessing,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("compress_pdf_action"),
        ) {
            if (isProcessing) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("Compress PDF", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun PdfResultsSection(
    results: List<ProcessedPdfResult>,
    originalTotalSizeBytes: Long,
    showCompressionStats: Boolean,
    accentColor: Color,
    onDownload: (ProcessedPdfResult) -> Unit,
    onShare: (ProcessedPdfResult) -> Unit,
) {
    results.forEachIndexed { idx, result ->
        val metrics = if (showCompressionStats && originalTotalSizeBytes > 0L) {
            ImageStatsMath.computeCompressionMetrics(originalTotalSizeBytes, result.bytes.size.toLong())
        } else {
            null
        }

        ToolSectionCard(
            title = if (results.size > 1) "${result.label} Ready" else "PDF Ready",
            subtitle = result.suggestedFileName,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricTile(
                    label = "Pages",
                    value = "${result.pageCount}",
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    label = "Final Size",
                    value = ExportHelper.formatFileSize(result.bytes.size.toLong()),
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (metrics != null) {
                    StatMetricTile(
                        label = if (metrics.isSmaller) "Saved" else "Delta",
                        value = metrics.formattedSummary,
                        accentColor = if (metrics.isSmaller) SuccessGreen else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (metrics != null) {
                val ratio = (metrics.finalBytes.toFloat() / metrics.originalBytes.toFloat()).coerceIn(0.03f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    color = if (metrics.isSmaller) SuccessGreen else accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )
            }

            ExportActionRow(
                onDownload = { onDownload(result) },
                onShare = { onShare(result) },
                downloadLabel = if (results.size > 1) "Download Part ${idx + 1}" else "Download PDF",
                accentColor = accentColor,
            )
        }
    }
}
