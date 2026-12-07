package com.example.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.ExportHelper
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfMarginPreset
import com.example.engine.PdfPageSizePreset
import com.example.engine.PdfPageThumbnail
import com.example.engine.PdfProcessor
import com.example.engine.PdfUtils
import com.example.engine.PickedPdfInfo
import com.example.engine.ProcessedPdfResult
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import kotlinx.coroutines.launch

@Composable
fun PdfToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTool: (ToolId) -> Unit = {},
) {
    val tool = remember(toolId) { ToolRegistry.findById(toolId) }
    val pdfTools = remember { ToolRegistry.toolsInCategory(ToolCategory.PDF) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pickedPdfs by remember(toolId) { mutableStateOf<List<PickedPdfInfo>>(emptyList()) }
    var pageThumbnails by remember(toolId) { mutableStateOf<List<PdfPageThumbnail>>(emptyList()) }
    var selectedPagesZeroBased by remember(toolId) { mutableStateOf<Set<Int>>(emptySet()) }
    var pickedImageUris by remember(toolId) { mutableStateOf<List<Uri>>(emptyList()) }
    var imageDisplayNames by remember(toolId) { mutableStateOf<List<String>>(emptyList()) }

    var splitMode by remember(toolId) { mutableStateOf(SplitPdfMode.CUSTOM_RANGE) }
    var splitRangeInput by remember(toolId) { mutableStateOf("1") }
    var splitAfterPage by remember(toolId) { mutableIntStateOf(1) }

    var pageSizePreset by remember(toolId) { mutableStateOf(PdfPageSizePreset.A4) }
    var marginPreset by remember(toolId) { mutableStateOf(PdfMarginPreset.STANDARD) }
    var compressionLevel by remember(toolId) { mutableStateOf(PdfCompressionLevel.COMPACT) }

    var isProcessing by remember(toolId) { mutableStateOf(false) }
    var errorMessage by remember(toolId) { mutableStateOf<String?>(null) }
    var pdfResults by remember(toolId) { mutableStateOf<List<ProcessedPdfResult>>(emptyList()) }
    var pendingDownloadResult by remember(toolId) { mutableStateOf<ProcessedPdfResult?>(null) }

    fun loadSinglePdfInfo(info: PickedPdfInfo) {
        pickedPdfs = listOf(info)
        pdfResults = emptyList()
        errorMessage = null
        splitRangeInput = if (info.pageCount > 1) "1-${info.pageCount}" else "1"
        splitAfterPage = (info.pageCount / 2).coerceAtLeast(1)
        selectedPagesZeroBased = (0 until info.pageCount).toSet()
        pageThumbnails = emptyList()

        if (toolId == ToolId.PDF_PAGE_EXTRACTOR) {
            scope.launch {
                PdfProcessor.renderPageThumbnails(context, info)
                    .onSuccess { pageThumbnails = it }
                    .onFailure { err -> errorMessage = err.localizedMessage ?: "Failed to render PDF previews." }
            }
        }
    }

    val multiPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessing = true
                pdfResults = emptyList()
                errorMessage = null
                val valid = mutableListOf<PickedPdfInfo>()
                val failures = mutableListOf<String>()
                for (uri in uris) {
                    PdfProcessor.inspectPdf(context, uri)
                        .onSuccess { valid.add(it) }
                        .onFailure { failures.add(it.localizedMessage ?: "Invalid PDF file") }
                }
                if (valid.isNotEmpty()) {
                    pickedPdfs = pickedPdfs + valid
                }
                if (failures.isNotEmpty()) {
                    errorMessage = failures.first()
                }
                isProcessing = false
            }
        }
    }

    val singlePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                errorMessage = null
                PdfProcessor.inspectPdf(context, uri)
                    .onSuccess { info -> loadSinglePdfInfo(info) }
                    .onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Selected file is not a valid PDF."
                    }
                isProcessing = false
            }
        }
    }

    fun appendImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pdfResults = emptyList()
        errorMessage = null
        val names = uris.map { ExportHelper.getFileDisplayName(context, it) }
        pickedImageUris = pickedImageUris + uris
        imageDisplayNames = imageDisplayNames + names
    }

    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25),
        onResult = ::appendImageUris,
    )

    val multiImageDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = ::appendImageUris,
    )

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val target = pendingDownloadResult ?: pdfResults.firstOrNull() ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                ExportHelper.writeBytesToUri(context, uri, target.bytes)
                    .onSuccess { snackbarHostState.showSnackbar("Downloaded ${target.suggestedFileName}") }
                    .onFailure { errorMessage = it.localizedMessage ?: "Could not save PDF file." }
            }
        }
    }

    fun loadSampleSinglePdf() {
        scope.launch {
            isProcessing = true
            errorMessage = null
            PdfProcessor.createSamplePdf(
                context = context,
                fileName = "toolboxhub_sample_5pages.pdf",
                title = "ToolBoxHub Sample Report",
                pageCount = 5,
                accentColorInt = tool.category.accentColor.toArgb(),
            ).onSuccess { loadSinglePdfInfo(it) }
                .onFailure { errorMessage = it.localizedMessage ?: "Failed to create sample PDF." }
            isProcessing = false
        }
    }

    fun loadSampleMergePdfs() {
        scope.launch {
            isProcessing = true
            errorMessage = null
            pdfResults = emptyList()
            val p1 = PdfProcessor.createSamplePdf(
                context = context,
                fileName = "sample_doc_part_A.pdf",
                title = "Document Part A",
                pageCount = 2,
                accentColorInt = 0xFF2563EB.toInt(),
            )
            val p2 = PdfProcessor.createSamplePdf(
                context = context,
                fileName = "sample_doc_part_B.pdf",
                title = "Document Part B",
                pageCount = 3,
                accentColorInt = 0xFF7C3AED.toInt(),
            )
            if (p1.isSuccess && p2.isSuccess) {
                pickedPdfs = listOf(p1.getOrThrow(), p2.getOrThrow())
            } else {
                errorMessage = "Could not create sample PDF files."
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
            // Quick switcher across all 5 dedicated PDF Tool pages
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(pdfTools, key = { it.id.name }) { item ->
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
                        modifier = Modifier.testTag("pdf_tool_switch_${item.id.routeId}"),
                    )
                }
            }

            ToolContentContainer {
                PrivacyLocalBadge()

                errorMessage?.let { msg ->
                    PdfErrorCard(
                        message = msg,
                        onDismiss = { errorMessage = null },
                    )
                }

                when (toolId) {
                    ToolId.MERGE_PDF -> MergePdfSection(
                        pickedPdfs = pickedPdfs,
                        accentColor = tool.category.accentColor,
                        isProcessing = isProcessing,
                        onPickMultiplePdfs = { multiPdfPicker.launch(arrayOf("application/pdf")) },
                        onLoadSamplePdfs = ::loadSampleMergePdfs,
                        onMovePdf = { from, to ->
                            pickedPdfs = PdfUtils.moveItem(pickedPdfs, from, to)
                            pdfResults = emptyList()
                        },
                        onRemovePdf = { idx ->
                            pickedPdfs = pickedPdfs.filterIndexed { i, _ -> i != idx }
                            pdfResults = emptyList()
                        },
                        onClearAll = {
                            pickedPdfs = emptyList()
                            pdfResults = emptyList()
                            errorMessage = null
                        },
                        onMerge = {
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                PdfProcessor.mergePdfs(context, pickedPdfs)
                                    .onSuccess { pdfResults = listOf(it) }
                                    .onFailure { errorMessage = it.localizedMessage ?: "Merge failed." }
                                isProcessing = false
                            }
                        },
                    )

                    ToolId.SPLIT_PDF -> SplitPdfSection(
                        currentPdf = pickedPdfs.firstOrNull(),
                        splitMode = splitMode,
                        splitRangeInput = splitRangeInput,
                        splitAfterPage = splitAfterPage,
                        accentColor = tool.category.accentColor,
                        isProcessing = isProcessing,
                        onPickSinglePdf = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                        onLoadSamplePdf = ::loadSampleSinglePdf,
                        onSplitModeChange = { splitMode = it; pdfResults = emptyList(); errorMessage = null },
                        onRangeChange = { splitRangeInput = it; errorMessage = null },
                        onSplitAfterPageChange = { splitAfterPage = it },
                        onSplitAction = {
                            val current = pickedPdfs.firstOrNull() ?: return@SplitPdfSection
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                if (splitMode == SplitPdfMode.SPLIT_IN_TWO) {
                                    PdfProcessor.splitPdfIntoTwoParts(context, current, splitAfterPage)
                                        .onSuccess { pdfResults = it }
                                        .onFailure { errorMessage = it.localizedMessage ?: "Split failed." }
                                } else {
                                    val parsed = PdfUtils.parsePageRange(splitRangeInput, current.pageCount)
                                    parsed.onFailure {
                                        errorMessage = it.localizedMessage ?: "Invalid page range."
                                    }.onSuccess { indices ->
                                        PdfProcessor.splitPdf(context, current, indices)
                                            .onSuccess { pdfResults = listOf(it) }
                                            .onFailure { errorMessage = it.localizedMessage ?: "Split failed." }
                                    }
                                }
                                isProcessing = false
                            }
                        },
                    )

                    ToolId.PDF_PAGE_EXTRACTOR -> PdfPageExtractorSection(
                        currentPdf = pickedPdfs.firstOrNull(),
                        thumbnails = pageThumbnails,
                        selectedPagesZeroBased = selectedPagesZeroBased,
                        rangeInput = splitRangeInput,
                        accentColor = tool.category.accentColor,
                        isProcessing = isProcessing,
                        onPickSinglePdf = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                        onLoadSamplePdf = ::loadSampleSinglePdf,
                        onTogglePage = { idx ->
                            val updated = if (idx in selectedPagesZeroBased) {
                                selectedPagesZeroBased - idx
                            } else {
                                selectedPagesZeroBased + idx
                            }
                            selectedPagesZeroBased = updated
                            splitRangeInput = PdfUtils.formatSelectedPagesLabel(updated)
                            errorMessage = null
                        },
                        onSelectPages = { set ->
                            selectedPagesZeroBased = set
                            splitRangeInput = PdfUtils.formatSelectedPagesLabel(set)
                            errorMessage = null
                        },
                        onRangeInputChange = { raw ->
                            splitRangeInput = raw
                            errorMessage = null
                            val current = pickedPdfs.firstOrNull()
                            if (current != null) {
                                PdfUtils.parsePageRange(raw, current.pageCount).onSuccess { parsed ->
                                    selectedPagesZeroBased = parsed.toSet()
                                }
                            }
                        },
                        onExtractAction = {
                            val current = pickedPdfs.firstOrNull() ?: return@PdfPageExtractorSection
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                val parsed = PdfUtils.parsePageRange(splitRangeInput, current.pageCount)
                                parsed.onFailure {
                                    errorMessage = it.localizedMessage ?: "Invalid page selection."
                                }.onSuccess { indices ->
                                    PdfProcessor.extractPages(
                                        context = context,
                                        pdfInfo = current,
                                        pageIndicesZeroBased = indices,
                                        fileSuffix = "extracted",
                                        resultLabel = "Extracted Pages PDF",
                                    ).onSuccess { pdfResults = listOf(it) }
                                        .onFailure { errorMessage = it.localizedMessage ?: "Extraction failed." }
                                }
                                isProcessing = false
                            }
                        },
                    )

                    ToolId.JPG_TO_PDF -> JpgToPdfSection(
                        pickedImageUris = pickedImageUris,
                        imageDisplayNames = imageDisplayNames,
                        pageSizePreset = pageSizePreset,
                        marginPreset = marginPreset,
                        accentColor = tool.category.accentColor,
                        isProcessing = isProcessing,
                        onPickPhotos = {
                            multiImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onBrowseImageFiles = {
                            multiImageDocPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                        },
                        onLoadSamplePhotos = {
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                PdfProcessor.createSampleImageUris(context)
                                    .onSuccess { uris -> appendImageUris(uris) }
                                    .onFailure { errorMessage = it.localizedMessage ?: "Could not load sample photos." }
                                isProcessing = false
                            }
                        },
                        onMoveImage = { from, to ->
                            pickedImageUris = PdfUtils.moveItem(pickedImageUris, from, to)
                            imageDisplayNames = PdfUtils.moveItem(imageDisplayNames, from, to)
                            pdfResults = emptyList()
                        },
                        onRemoveImage = { idx ->
                            pickedImageUris = pickedImageUris.filterIndexed { i, _ -> i != idx }
                            imageDisplayNames = imageDisplayNames.filterIndexed { i, _ -> i != idx }
                            pdfResults = emptyList()
                        },
                        onClearAll = {
                            pickedImageUris = emptyList()
                            imageDisplayNames = emptyList()
                            pdfResults = emptyList()
                            errorMessage = null
                        },
                        onPageSizeChange = { pageSizePreset = it },
                        onMarginChange = { marginPreset = it },
                        onConvert = {
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                PdfProcessor.imagesToPdf(
                                    context = context,
                                    imageUris = pickedImageUris,
                                    pageSize = pageSizePreset,
                                    marginPt = marginPreset.marginPt,
                                ).onSuccess { pdfResults = listOf(it) }
                                    .onFailure { errorMessage = it.localizedMessage ?: "Conversion failed." }
                                isProcessing = false
                            }
                        },
                    )

                    ToolId.PDF_COMPRESSOR -> PdfCompressorSection(
                        currentPdf = pickedPdfs.firstOrNull(),
                        compressionLevel = compressionLevel,
                        accentColor = tool.category.accentColor,
                        isProcessing = isProcessing,
                        onPickSinglePdf = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                        onLoadSamplePdf = ::loadSampleSinglePdf,
                        onLevelChange = { compressionLevel = it },
                        onCompress = {
                            val current = pickedPdfs.firstOrNull() ?: return@PdfCompressorSection
                            scope.launch {
                                isProcessing = true
                                errorMessage = null
                                PdfProcessor.compressPdf(context, current, compressionLevel)
                                    .onSuccess { pdfResults = listOf(it) }
                                    .onFailure { errorMessage = it.localizedMessage ?: "Compression failed." }
                                isProcessing = false
                            }
                        },
                    )

                    else -> Unit
                }

                if (pdfResults.isNotEmpty()) {
                    PdfResultsSection(
                        results = pdfResults,
                        originalTotalSizeBytes = pickedPdfs.sumOf { it.sizeBytes },
                        showCompressionStats = toolId == ToolId.PDF_COMPRESSOR,
                        accentColor = tool.category.accentColor,
                        onDownload = { result ->
                            pendingDownloadResult = result
                            savePdfLauncher.launch(result.suggestedFileName)
                        },
                        onShare = { result ->
                            scope.launch {
                                ExportHelper.shareBytes(
                                    context = context,
                                    bytes = result.bytes,
                                    fileName = result.suggestedFileName,
                                    mimeType = "application/pdf",
                                ).onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Unable to share PDF."
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
