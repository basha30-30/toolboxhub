package com.example.ui.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.DeveloperToolsEngine
import com.example.engine.ExportHelper
import com.example.engine.UrlEncodingMode
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class CreateCodeFileContract : ActivityResultContract<Pair<String, String>, Uri?>() {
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
fun DeveloperToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTool: (ToolId) -> Unit = {},
) {
    val tool = remember(toolId) { ToolRegistry.findById(toolId) }
    val devTools = remember { ToolRegistry.toolsInCategory(ToolCategory.DEVELOPER) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val monoStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, lineHeight = 19.sp)

    // Tool-scoped input states
    var codeInput by remember(toolId) {
        mutableStateOf(
            when (toolId) {
                ToolId.JSON_FORMATTER, ToolId.JSON_VALIDATOR -> SAMPLE_COMPACT_JSON
                ToolId.JSON_MINIFIER -> SAMPLE_PRETTY_JSON
                ToolId.BASE64_TOOL -> "Hello from ToolBoxHub Developer Tools!"
                ToolId.BASE64_DECODER -> "SGVsbG8gZnJvbSBUb29sQm94SHViIQ=="
                ToolId.HTML_FORMATTER -> SAMPLE_HTML
                ToolId.URL_ENCODER_DECODER -> SAMPLE_URL
                ToolId.JS_FORMATTER -> SAMPLE_JS
                else -> ""
            },
        )
    }
    var indentSpaces by remember(toolId) { mutableIntStateOf(2) }
    var minifyMode by remember(toolId) { mutableStateOf(false) }

    // Base64 states
    var base64UrlSafe by remember(toolId) { mutableStateOf(false) }
    var base64OmitPadding by remember(toolId) { mutableStateOf(false) }

    // URL Encoder/Decoder states
    var urlEncodeMode by remember(toolId) { mutableStateOf(true) }
    var urlEncodingStyle by remember(toolId) { mutableStateOf(UrlEncodingMode.COMPONENT) }

    // UUID states
    var uuidCount by remember(toolId) { mutableFloatStateOf(5f) }
    var uuidUpper by remember(toolId) { mutableStateOf(false) }
    var uuidNoHyphens by remember(toolId) { mutableStateOf(false) }
    var uuids by remember(toolId) {
        mutableStateOf(DeveloperToolsEngine.generateUuids(5, uppercase = false, removeHyphens = false))
    }

    var pendingExportText by remember(toolId) { mutableStateOf("") }
    val saveCodeLauncher = rememberLauncherForActivityResult(
        contract = CreateCodeFileContract(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ExportHelper.writeBytesToUri(context, uri, pendingExportText.toByteArray(Charsets.UTF_8))
                    .onSuccess { snackbarHostState.showSnackbar("File downloaded successfully.") }
                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Download failed.") }
            }
        }
    }

    fun copyOutput(label: String, text: String) {
        ExportHelper.copyToClipboard(context, label, text)
        scope.launch { snackbarHostState.showSnackbar("$label copied to clipboard.") }
    }

    fun downloadOutput(text: String, fileName: String, mimeType: String) {
        pendingExportText = text
        saveCodeLauncher.launch(fileName to mimeType)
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
            // Quick switcher across all dedicated Developer Tool pages
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(devTools, key = { it.id.name }) { item ->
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
                        modifier = Modifier.testTag("dev_tool_switch_${item.id.routeId}"),
                    )
                }
            }

            ToolContentContainer {
                PrivacyLocalBadge()

                when (toolId) {
                    ToolId.JSON_FORMATTER -> JsonFormatterSection(
                        codeInput = codeInput,
                        indentSpaces = indentSpaces,
                        minifyMode = minifyMode,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onIndentChange = { spaces, minify ->
                            indentSpaces = spaces
                            minifyMode = minify
                        },
                        onCopy = { copyOutput("JSON", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.JSON_VALIDATOR -> JsonValidatorSection(
                        codeInput = codeInput,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onCopy = { copyOutput("JSON", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.JSON_MINIFIER -> JsonMinifierSection(
                        codeInput = codeInput,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onCopy = { copyOutput("Minified JSON", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.BASE64_TOOL -> Base64EncoderSection(
                        codeInput = codeInput,
                        urlSafe = base64UrlSafe,
                        omitPadding = base64OmitPadding,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onUrlSafeChange = { base64UrlSafe = it },
                        onOmitPaddingChange = { base64OmitPadding = it },
                        onCopy = { copyOutput("Base64", it) },
                        onDownload = ::downloadOutput,
                        onOpenDecoder = { onSelectTool(ToolId.BASE64_DECODER) },
                    )

                    ToolId.BASE64_DECODER -> Base64DecoderSection(
                        codeInput = codeInput,
                        urlSafe = base64UrlSafe,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onUrlSafeChange = { base64UrlSafe = it },
                        onCopy = { copyOutput("Decoded Text", it) },
                        onDownload = ::downloadOutput,
                        onOpenEncoder = { onSelectTool(ToolId.BASE64_TOOL) },
                    )

                    ToolId.UUID_GENERATOR -> UuidGeneratorSection(
                        uuidCount = uuidCount,
                        uuidUpper = uuidUpper,
                        uuidNoHyphens = uuidNoHyphens,
                        uuids = uuids,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onCountChange = { uuidCount = it },
                        onUpperChange = {
                            uuidUpper = it
                            uuids = DeveloperToolsEngine.generateUuids(uuidCount.roundToInt(), it, uuidNoHyphens)
                        },
                        onNoHyphensChange = {
                            uuidNoHyphens = it
                            uuids = DeveloperToolsEngine.generateUuids(uuidCount.roundToInt(), uuidUpper, it)
                        },
                        onGenerate = {
                            uuids = DeveloperToolsEngine.generateUuids(uuidCount.roundToInt(), uuidUpper, uuidNoHyphens)
                        },
                        onClear = { uuids = emptyList() },
                        onCopySingle = { copyOutput("UUID", it) },
                        onCopyAll = { copyOutput("All UUIDs", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.HTML_FORMATTER -> HtmlFormatterSection(
                        codeInput = codeInput,
                        indentSpaces = indentSpaces,
                        minifyMode = minifyMode,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onModeChange = { spaces, minify ->
                            indentSpaces = spaces
                            minifyMode = minify
                        },
                        onCopy = { copyOutput("HTML", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.URL_ENCODER_DECODER -> UrlEncoderDecoderSection(
                        codeInput = codeInput,
                        encodeMode = urlEncodeMode,
                        encodingMode = urlEncodingStyle,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onEncodeModeChange = { urlEncodeMode = it },
                        onEncodingStyleChange = { urlEncodingStyle = it },
                        onSwap = { out ->
                            codeInput = out
                            urlEncodeMode = !urlEncodeMode
                        },
                        onCopy = { copyOutput("URL Output", it) },
                        onDownload = ::downloadOutput,
                    )

                    ToolId.JS_FORMATTER -> JsFormatterSection(
                        codeInput = codeInput,
                        indentSpaces = indentSpaces,
                        minifyMode = minifyMode,
                        monoStyle = monoStyle,
                        accentColor = tool.category.accentColor,
                        onInputChange = { codeInput = it },
                        onModeChange = { spaces, minify ->
                            indentSpaces = spaces
                            minifyMode = minify
                        },
                        onCopy = { copyOutput("JavaScript", it) },
                        onDownload = ::downloadOutput,
                    )

                    else -> Unit
                }
            }
        }
    }
}
