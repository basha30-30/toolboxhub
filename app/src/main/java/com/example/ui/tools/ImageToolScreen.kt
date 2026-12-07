package com.example.ui.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.ExportHelper
import com.example.engine.ImageOutputFormat
import com.example.engine.ImageProcessor
import com.example.engine.ImageStatsMath
import com.example.engine.LoadedImageInfo
import com.example.engine.ProcessedImageResult
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.ExportActionRow
import com.example.ui.components.FilePickerDropzone
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dynamic MIME-type ACTION_CREATE_DOCUMENT contract so downloads always match the
 * active output format (image/jpeg, image/png, or image/webp) even after toggling formats.
 */
private class CreateTypedDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent {
        val (fileName, mimeType) = input
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

@Composable
fun ImageToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTool: (ToolId) -> Unit = {},
) {
    val tool = remember(toolId) { ToolRegistry.findById(toolId) }
    val imageTools = remember { ToolRegistry.toolsInCategory(ToolCategory.IMAGE) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var loadedImage by remember(toolId) { mutableStateOf<LoadedImageInfo?>(null) }
    var processedResult by remember(toolId) { mutableStateOf<ProcessedImageResult?>(null) }
    var showProcessedPreview by remember(toolId) { mutableStateOf(true) }
    var isProcessing by remember(toolId) { mutableStateOf(false) }

    // Controls
    var quality by remember(toolId) {
        mutableFloatStateOf(
            when (toolId) {
                ToolId.IMAGE_COMPRESSOR -> 70f
                ToolId.WEBP_CONVERTER -> 80f
                else -> 88f
            },
        )
    }
    var selectedFormat by remember(toolId) { mutableStateOf(ImageOutputFormat.JPEG) }
    var enableCustomResize by remember(toolId) { mutableStateOf(toolId == ToolId.IMAGE_RESIZER) }
    var widthInput by remember(toolId) { mutableStateOf("") }
    var heightInput by remember(toolId) { mutableStateOf("") }
    var lockAspect by remember(toolId) { mutableStateOf(true) }
    var losslessWebp by remember(toolId) { mutableStateOf(false) }
    var matteColor by remember(toolId) { mutableIntStateOf(AndroidColor.WHITE) }

    val targetFormat: ImageOutputFormat = when (toolId) {
        ToolId.IMAGE_COMPRESSOR -> selectedFormat
        ToolId.IMAGE_RESIZER -> selectedFormat
        ToolId.JPG_TO_PNG -> ImageOutputFormat.PNG
        ToolId.PNG_TO_JPG -> ImageOutputFormat.JPEG
        ToolId.WEBP_CONVERTER -> ImageOutputFormat.WEBP
        else -> ImageOutputFormat.JPEG
    }

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            isProcessing = true
            processedResult = null
            showProcessedPreview = false
            ImageProcessor.loadImageInfo(context, uri)
                .onSuccess { info ->
                    loadedImage = info
                    widthInput = info.width.toString()
                    heightInput = info.height.toString()
                }
                .onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to open image.")
                }
            isProcessing = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = ::handlePickedUri,
    )

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = ::handlePickedUri,
    )

    val saveLauncher = rememberLauncherForActivityResult(
        contract = CreateTypedDocumentContract(),
    ) { uri ->
        val bytes = processedResult?.bytes ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                ExportHelper.writeBytesToUri(context, uri, bytes)
                    .onSuccess { snackbarHostState.showSnackbar("Image downloaded successfully.") }
                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Download failed.") }
            }
        }
    }

    fun launchPhotoPicker() {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchFileBrowser() {
        documentPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
    }

    fun loadSampleImage() {
        scope.launch {
            isProcessing = true
            processedResult = null
            showProcessedPreview = false
            val sample = ImageProcessor.createSampleImage(asPngWithAlpha = toolId == ToolId.PNG_TO_JPG)
            loadedImage = sample
            widthInput = sample.width.toString()
            heightInput = sample.height.toString()
            isProcessing = false
        }
    }

    fun runProcessing() {
        val src = loadedImage ?: return
        val applyResize = toolId == ToolId.IMAGE_RESIZER || enableCustomResize
        var reqW: Int? = null
        var reqH: Int? = null
        if (applyResize) {
            val w = widthInput.toIntOrNull()
            val h = heightInput.toIntOrNull()
            if (w == null || h == null ||
                w !in ImageStatsMath.MIN_DIMENSION_PX..ImageStatsMath.MAX_DIMENSION_PX ||
                h !in ImageStatsMath.MIN_DIMENSION_PX..ImageStatsMath.MAX_DIMENSION_PX
            ) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Enter valid width & height between ${ImageStatsMath.MIN_DIMENSION_PX} and ${ImageStatsMath.MAX_DIMENSION_PX} px.",
                    )
                }
                return
            }
            reqW = w
            reqH = h
        }

        val suffix = when (toolId) {
            ToolId.IMAGE_COMPRESSOR -> "compressed"
            ToolId.IMAGE_RESIZER -> "${reqW}x${reqH}"
            ToolId.JPG_TO_PNG -> "converted"
            ToolId.PNG_TO_JPG -> "converted"
            ToolId.WEBP_CONVERTER -> "webp"
            else -> "processed"
        }

        scope.launch {
            isProcessing = true
            ImageProcessor.processImage(
                context = context,
                source = src,
                outputFormat = targetFormat,
                quality = quality.roundToInt(),
                targetWidth = reqW,
                targetHeight = reqH,
                flattenBackgroundColor = matteColor,
                losslessWebp = losslessWebp,
                fileSuffix = suffix,
            ).onSuccess { result ->
                processedResult = result
                showProcessedPreview = true
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.localizedMessage ?: "Image processing failed.")
            }
            isProcessing = false
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ToolScreenTopBar(
                title = tool.title,
                subtitle = tool.category.title,
                accentColor = tool.category.accentColor,
                isDarkTheme = isDarkTheme,
                onBack = onBack,
                onToggleTheme = onToggleTheme,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Quick switcher across all 5 dedicated Image Tool pages
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(imageTools, key = { it.id.name }) { item ->
                    val isSelected = item.id == toolId
                    FilterChip(
                        selected = isSelected,
                        onClick = { if (!isSelected) onSelectTool(item.id) },
                        label = { Text(item.name) },
                        leadingIcon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tool.category.accentColor.copy(alpha = 0.14f),
                            selectedLabelColor = tool.category.accentColor,
                            selectedLeadingIconColor = tool.category.accentColor,
                        ),
                        modifier = Modifier.testTag("image_tool_switch_${item.id.routeId}"),
                    )
                }
            }

            ToolContentContainer {
                PrivacyLocalBadge()

                if (loadedImage == null) {
                    FilePickerDropzone(
                        title = "Upload an Image",
                        subtitle = "Supports JPG, JPEG, PNG & WebP — zero login, zero server upload, instant preview.",
                        buttonLabel = "Choose Image",
                        accentColor = tool.category.accentColor,
                        icon = Icons.Rounded.Image,
                        testTagName = "pick_image_button",
                        onPick = ::launchPhotoPicker,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = ::launchFileBrowser,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("browse_image_files_button"),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Browse Files")
                        }
                        OutlinedButton(
                            onClick = ::loadSampleImage,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("load_sample_image_button"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Try Sample")
                        }
                    }
                } else {
                    val info = loadedImage!!
                    val displayedBitmap = if (showProcessedPreview && processedResult != null) {
                        processedResult!!.previewBitmap
                    } else {
                        info.previewBitmap
                    }
                    val previewTag = if (showProcessedPreview && processedResult != null) {
                        "Processed (${processedResult!!.format.label} • ${processedResult!!.width}×${processedResult!!.height})"
                    } else {
                        "Original (${info.sourceFormatLabel} • ${info.width}×${info.height})"
                    }

                    ToolSectionCard(
                        title = info.fileName,
                        subtitle = "${info.sourceFormatLabel} • ${info.width} × ${info.height} px • ${ExportHelper.formatFileSize(info.originalSizeBytes)}",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = ::launchPhotoPicker,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("change_image_button"),
                                ) {
                                    Text("Change")
                                }
                                TextButton(
                                    onClick = {
                                        loadedImage = null
                                        processedResult = null
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("clear_image_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Clear image",
                                    )
                                }
                            }
                        },
                    ) {
                        if (processedResult != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showProcessedPreview,
                                    onClick = { showProcessedPreview = false },
                                    label = { Text("Original") },
                                    modifier = Modifier.testTag("preview_original_chip"),
                                )
                                FilterChip(
                                    selected = showProcessedPreview,
                                    onClick = { showProcessedPreview = true },
                                    label = { Text("Processed (${processedResult!!.format.label})") },
                                    modifier = Modifier.testTag("preview_processed_chip"),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = displayedBitmap.asImageBitmap(),
                                contentDescription = "Selected image preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = previewTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Tool-specific Options Card
                    ToolSectionCard(title = "Settings") {
                        ImageToolSettingsContent(
                            toolId = toolId,
                            info = info,
                            accentColor = tool.category.accentColor,
                            quality = quality,
                            onQualityChange = { quality = it },
                            selectedFormat = selectedFormat,
                            onFormatChange = { selectedFormat = it },
                            enableCustomResize = enableCustomResize,
                            onEnableCustomResizeChange = { enableCustomResize = it },
                            widthInput = widthInput,
                            heightInput = heightInput,
                            lockAspect = lockAspect,
                            onWidthChange = { raw ->
                                val digits = raw.filter { it.isDigit() }
                                widthInput = digits
                                if (lockAspect && digits.isNotEmpty() && info.width > 0) {
                                    val w = digits.toIntOrNull() ?: return@ImageToolSettingsContent
                                    heightInput = ((w.toDouble() / info.width) * info.height)
                                        .roundToInt().coerceAtLeast(1).toString()
                                }
                            },
                            onHeightChange = { raw ->
                                val digits = raw.filter { it.isDigit() }
                                heightInput = digits
                                if (lockAspect && digits.isNotEmpty() && info.height > 0) {
                                    val h = digits.toIntOrNull() ?: return@ImageToolSettingsContent
                                    widthInput = ((h.toDouble() / info.height) * info.width)
                                        .roundToInt().coerceAtLeast(1).toString()
                                }
                            },
                            onToggleLockAspect = { lockAspect = !lockAspect },
                            onApplyPreset = { w, h ->
                                widthInput = w.toString()
                                heightInput = h.toString()
                            },
                            losslessWebp = losslessWebp,
                            onLosslessWebpChange = { losslessWebp = it },
                            matteColor = matteColor,
                            onMatteColorChange = { matteColor = it },
                        )

                        Button(
                            onClick = ::runProcessing,
                            enabled = !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = tool.category.accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("process_image_button"),
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = when (toolId) {
                                        ToolId.IMAGE_COMPRESSOR -> "Compress Image"
                                        ToolId.IMAGE_RESIZER -> "Resize Image"
                                        ToolId.JPG_TO_PNG -> "Convert to PNG"
                                        ToolId.PNG_TO_JPG -> "Convert to JPG"
                                        ToolId.WEBP_CONVERTER -> "Convert to WebP"
                                        else -> "Process Image"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    // Output Summary, Compression Percentage & Download
                    processedResult?.let { result ->
                        val metrics = remember(info.originalSizeBytes, result.bytes.size) {
                            ImageStatsMath.computeCompressionMetrics(
                                originalBytes = info.originalSizeBytes,
                                finalBytes = result.bytes.size.toLong(),
                            )
                        }
                        val ratio = if (info.originalSizeBytes > 0L) {
                            (result.bytes.size.toFloat() / info.originalSizeBytes.toFloat()).coerceIn(0.02f, 1f)
                        } else {
                            1f
                        }

                        ToolSectionCard(
                            title = "Processed Image Ready (${result.format.label})",
                            subtitle = "${result.suggestedFileName} • ${result.width} × ${result.height} px",
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StatMetricTile(
                                    label = "Original Size",
                                    value = ExportHelper.formatFileSize(metrics.originalBytes),
                                    accentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                StatMetricTile(
                                    label = "Final Size",
                                    value = ExportHelper.formatFileSize(metrics.finalBytes),
                                    accentColor = tool.category.accentColor,
                                    modifier = Modifier.weight(1f),
                                )
                                StatMetricTile(
                                    label = if (metrics.isSmaller) "Compression" else "Size Delta",
                                    value = metrics.formattedSummary,
                                    accentColor = if (metrics.isSmaller) SuccessGreen else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (metrics.savedBytes > 0L) {
                                            "Saved ${ExportHelper.formatFileSize(metrics.savedBytes)}"
                                        } else {
                                            "Converted to ${result.format.label}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (metrics.isSmaller) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${(ratio * 100).roundToInt()}% of original",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = if (metrics.isSmaller) SuccessGreen else tool.category.accentColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                )
                            }

                            ExportActionRow(
                                onDownload = {
                                    saveLauncher.launch(result.suggestedFileName to result.format.mimeType)
                                },
                                onShare = {
                                    scope.launch {
                                        ExportHelper.shareBytes(
                                            context = context,
                                            bytes = result.bytes,
                                            fileName = result.suggestedFileName,
                                            mimeType = result.format.mimeType,
                                        ).onFailure { err ->
                                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to share image.")
                                        }
                                    }
                                },
                                downloadLabel = "Download ${result.format.label}",
                                accentColor = tool.category.accentColor,
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            ImageProcessor.saveToGalleryIfSupported(
                                                context = context,
                                                bytes = result.bytes,
                                                fileName = result.suggestedFileName,
                                                mimeType = result.format.mimeType,
                                            ).onSuccess { msg ->
                                                snackbarHostState.showSnackbar(msg)
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Could not save to Photos.")
                                            }
                                        }
                                    },
                                    border = BorderStroke(1.dp, tool.category.accentColor.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("save_to_gallery_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = tool.category.accentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = "Save Directly to Photos (Pictures/ToolBoxHub)",
                                        color = tool.category.accentColor,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
