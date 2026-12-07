package com.example.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.ExportHelper
import com.example.engine.TextCaseOption
import com.example.engine.TextToolsEngine
import com.example.model.ToolCatalog
import com.example.model.ToolId
import com.example.ui.components.ExportActionRow
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val tool = remember(toolId) { ToolCatalog.findById(toolId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var inputText by remember(toolId) {
        mutableStateOf(
            when (toolId) {
                ToolId.REMOVE_EXTRA_SPACES -> "  ToolBoxHub   makes   everyday   text   cleanup  \n\n\n  fast    and   effortless.   "
                else -> "ToolBoxHub gives everyone fast, private utility tools right on their device. No registration or limits."
            },
        )
    }

    var selectedCase by remember(toolId) { mutableStateOf(TextCaseOption.TITLE) }

    // Whitespace options
    var collapseSpaces by remember(toolId) { mutableStateOf(true) }
    var trimLines by remember(toolId) { mutableStateOf(true) }
    var removeBlankLines by remember(toolId) { mutableStateOf(true) }
    var removeAllLineBreaks by remember(toolId) { mutableStateOf(false) }
    var replaceTabs by remember(toolId) { mutableStateOf(true) }

    val outputText: String = remember(
        toolId,
        inputText,
        selectedCase,
        collapseSpaces,
        trimLines,
        removeBlankLines,
        removeAllLineBreaks,
        replaceTabs,
    ) {
        when (toolId) {
            ToolId.CASE_CONVERTER -> TextToolsEngine.convertCase(inputText, selectedCase)
            ToolId.REMOVE_EXTRA_SPACES -> TextToolsEngine.cleanWhitespace(
                text = inputText,
                collapseMultipleSpaces = collapseSpaces,
                trimEachLine = trimLines,
                removeBlankLines = removeBlankLines,
                removeAllLineBreaks = removeAllLineBreaks,
                replaceTabsWithSpaces = replaceTabs,
            )

            else -> inputText
        }
    }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ExportHelper.writeBytesToUri(context, uri, outputText.toByteArray(Charsets.UTF_8))
                    .onSuccess { snackbarHostState.showSnackbar("Text file saved.") }
                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Save failed.") }
            }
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
            ToolContentContainer {
                PrivacyLocalBadge()

                ToolSectionCard(
                    title = "Input Text",
                    trailing = {
                        TextButton(
                            onClick = { inputText = "" },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("clear_text_button"),
                        ) {
                            Text("Clear")
                        }
                    },
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Paste or type your text here…") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("text_tool_input"),
                    )
                }

                when (toolId) {
                    ToolId.WORD_COUNTER -> {
                        val stats = remember(inputText) { TextToolsEngine.analyzeWords(inputText) }
                        ToolSectionCard(title = "Live Statistics") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("Words", "${stats.words}", tool.category.accentColor, Modifier.weight(1f))
                                StatMetricTile("Characters", "${stats.characters}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("Sentences", "${stats.sentences}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                StatMetricTile("Paragraphs", "${stats.paragraphs}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("Read Time", stats.readingTimeLabel, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                StatMetricTile("Speak Time", stats.speakingTimeLabel, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            }
                            if (stats.topWords.isNotEmpty()) {
                                Text("Top Keywords", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    stats.topWords.forEach { (word, count) ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = tool.category.accentColor.copy(alpha = 0.12f),
                                        ) {
                                            Text(
                                                text = "$word ($count)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tool.category.accentColor,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            ExportActionRow(
                                onCopy = {
                                    val summary = "Words: ${stats.words}, Characters: ${stats.characters}, Sentences: ${stats.sentences}, Paragraphs: ${stats.paragraphs}, Reading Time: ${stats.readingTimeLabel}"
                                    ExportHelper.copyToClipboard(context, "Word Count", summary)
                                    scope.launch { snackbarHostState.showSnackbar("Stats copied.") }
                                },
                                onDownload = { saveTxtLauncher.launch("word_count_text.txt") },
                                downloadLabel = "Save .txt",
                                accentColor = tool.category.accentColor,
                            )
                        }
                    }

                    ToolId.CHARACTER_COUNTER -> {
                        val stats = remember(inputText) { TextToolsEngine.analyzeCharacters(inputText) }
                        ToolSectionCard(title = "Character Breakdown") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("With Spaces", "${stats.totalChars}", tool.category.accentColor, Modifier.weight(1f))
                                StatMetricTile("No Spaces", "${stats.noSpaces}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("Letters", "${stats.letters}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                StatMetricTile("Digits", "${stats.digits}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                StatMetricTile("UTF-8 Bytes", "${stats.utf8Bytes}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            }
                        }

                        ToolSectionCard(title = "Platform Character Limits") {
                            val limits = remember {
                                listOf(
                                    "Meta Description (SEO)" to 160,
                                    "SMS Single Segment" to 160,
                                    "X / Post" to 280,
                                    "Instagram Bio" to 150,
                                    "LinkedIn Post" to 3000,
                                )
                            }
                            limits.forEach { (platform, limit) ->
                                val ratio = (stats.totalChars.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                                val over = stats.totalChars > limit
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(platform, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "${stats.totalChars} / $limit",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (over) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = if (over) ErrorRed else tool.category.accentColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                    )
                                }
                            }
                        }
                    }

                    ToolId.CASE_CONVERTER -> {
                        ToolSectionCard(title = "Choose Case Style") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextCaseOption.entries.forEach { option ->
                                    FilterChip(
                                        selected = selectedCase == option,
                                        onClick = { selectedCase = option },
                                        label = { Text(option.label) },
                                        modifier = Modifier.testTag("case_chip_${option.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                        ToolSectionCard(title = "Converted Result (${selectedCase.label})") {
                            OutlinedTextField(
                                value = outputText,
                                onValueChange = {},
                                readOnly = true,
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("case_converter_output"),
                            )
                            ExportActionRow(
                                onCopy = {
                                    ExportHelper.copyToClipboard(context, "Converted Text", outputText)
                                    scope.launch { snackbarHostState.showSnackbar("Converted text copied.") }
                                },
                                onDownload = { saveTxtLauncher.launch("converted_text.txt") },
                                downloadLabel = "Save .txt",
                                accentColor = tool.category.accentColor,
                            )
                        }
                    }

                    ToolId.REMOVE_EXTRA_SPACES -> {
                        val removedChars = (inputText.length - outputText.length).coerceAtLeast(0)
                        ToolSectionCard(title = "Cleanup Options") {
                            ToggleOptionRow("Collapse multiple spaces", collapseSpaces) { collapseSpaces = it }
                            ToggleOptionRow("Trim leading & trailing spaces", trimLines) { trimLines = it }
                            ToggleOptionRow("Remove empty blank lines", removeBlankLines) { removeBlankLines = it }
                            ToggleOptionRow("Convert tabs to spaces", replaceTabs) { replaceTabs = it }
                            ToggleOptionRow("Remove all line breaks (single line)", removeAllLineBreaks) { removeAllLineBreaks = it }
                        }
                        ToolSectionCard(
                            title = "Cleaned Output",
                            subtitle = "$removedChars extra whitespace character(s) removed",
                        ) {
                            OutlinedTextField(
                                value = outputText,
                                onValueChange = {},
                                readOnly = true,
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cleaned_text_output"),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricTile("Before", "${inputText.length} chars", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                StatMetricTile("After", "${outputText.length} chars", SuccessGreen, Modifier.weight(1f))
                            }
                            ExportActionRow(
                                onCopy = {
                                    ExportHelper.copyToClipboard(context, "Cleaned Text", outputText)
                                    scope.launch { snackbarHostState.showSnackbar("Cleaned text copied.") }
                                },
                                onDownload = { saveTxtLauncher.launch("cleaned_text.txt") },
                                downloadLabel = "Save .txt",
                                accentColor = tool.category.accentColor,
                            )
                            OutlinedButton(
                                onClick = { inputText = outputText },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("apply_cleaned_text_button"),
                            ) {
                                Text("Apply Result Back to Input")
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun ToggleOptionRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
