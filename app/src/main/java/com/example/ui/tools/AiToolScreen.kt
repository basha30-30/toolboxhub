package com.example.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiBackendContract
import com.example.data.AiRequest
import com.example.data.AiToolType
import com.example.engine.ExportHelper
import com.example.model.ToolCatalog
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.AiFirebaseNoticeBanner
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.AiUiState
import com.example.viewmodel.ToolBoxViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiToolScreen(
    toolId: ToolId,
    viewModel: ToolBoxViewModel,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTool: (ToolId) -> Unit = {},
) {
    val tool = remember(toolId) { ToolCatalog.findById(toolId) }
    val aiTools = remember { ToolRegistry.toolsInCategory(ToolCategory.AI) }
    val aiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val savedBackendEndpoint by viewModel.aiBackendEndpoint.collectAsStateWithLifecycle()
    val isCustomBackendConnected = savedBackendEndpoint.isNotBlank()
    val isBackendConnected = true
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(toolId) {
        viewModel.resetAiState()
        onDispose { viewModel.resetAiState() }
    }

    val aiType = remember(toolId) {
        when (toolId) {
            ToolId.AI_TEXT_REWRITER -> AiToolType.REWRITER
            ToolId.AI_EMAIL_WRITER -> AiToolType.EMAIL_WRITER
            ToolId.AI_PARAGRAPH_GENERATOR -> AiToolType.PARAGRAPH_GENERATOR
            ToolId.AI_SUMMARIZER -> AiToolType.SUMMARIZER
            ToolId.AI_GRAMMAR_CHECKER -> AiToolType.GRAMMAR_CHECKER
            ToolId.AI_SOCIAL_CAPTION_GENERATOR -> AiToolType.SOCIAL_CAPTION_GENERATOR
            else -> AiToolType.REWRITER
        }
    }

    val styleOptions = remember(aiType) {
        when (aiType) {
            AiToolType.REWRITER -> listOf("Professional", "Concise", "Friendly", "Academic")
            AiToolType.EMAIL_WRITER -> listOf("Professional", "Follow-Up", "Polite Decline", "Outreach")
            AiToolType.PARAGRAPH_GENERATOR -> listOf("Informative", "Persuasive", "Technical", "Storytelling")
            AiToolType.SUMMARIZER -> listOf("Bullet Points", "One Paragraph", "Executive Brief")
            AiToolType.GRAMMAR_CHECKER -> listOf("Fix Grammar & Spelling", "Clarity & Conciseness", "Formal Polish", "Explain Corrections")
            AiToolType.SOCIAL_CAPTION_GENERATOR -> listOf("Engaging", "Professional", "Witty", "Inspirational")
        }
    }

    val socialPlatforms = remember { listOf("Instagram", "LinkedIn", "X / Twitter", "TikTok", "YouTube Shorts") }

    var primaryInput by remember(toolId) { mutableStateOf("") }
    var secondaryInput by remember(toolId) { mutableStateOf("") }
    var selectedStyle by remember(toolId) { mutableStateOf(styleOptions.first()) }
    var selectedLanguage by remember(toolId) { mutableStateOf(AiBackendContract.supportedLanguages.first()) }
    var lengthOption by remember(toolId) { mutableStateOf("Medium") }
    var selectedPlatform by remember(toolId) { mutableStateOf(socialPlatforms.first()) }
    var includeHashtags by remember(toolId) { mutableStateOf(true) }
    var includeEmojis by remember(toolId) { mutableStateOf(true) }
    var openBackendSettings by remember(toolId) { mutableStateOf(false) }
    var isSavingToCloud by remember(toolId) { mutableStateOf(false) }

    val outputText = when (val state = aiState) {
        is AiUiState.Streaming -> state.text
        is AiUiState.Success -> state.response.output
        else -> ""
    }
    val isBusy = aiState is AiUiState.Loading || aiState is AiUiState.Streaming

    val saveResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null && outputText.isNotBlank()) {
            scope.launch {
                ExportHelper.writeBytesToUri(context, uri, outputText.toByteArray(Charsets.UTF_8))
                    .onSuccess { snackbarHostState.showSnackbar("AI output saved as .txt.") }
                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Unable to save file.") }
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
                // Quick 6-tool AI switcher
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("ai_tool_switcher_row"),
                ) {
                    items(aiTools, key = { it.id.routeId }) { item ->
                        val isSelected = item.id == toolId
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { if (!isSelected) onSelectTool(item.id) }
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("ai_switch_${item.id.routeId}"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) tool.category.accentColor else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) tool.category.accentColor else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else tool.category.accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = item.name.removePrefix("AI "),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                // Firebase AI Logic status notice
                AiFirebaseNoticeBanner(
                    isConnected = isBackendConnected,
                    customBackendActive = isCustomBackendConnected,
                )

                // Optional Secure HTTPS Backend Configuration Card (never exposes API keys in client)
                AiBackendConfigCard(
                    savedEndpoint = savedBackendEndpoint,
                    accentColor = tool.category.accentColor,
                    expandedByDefault = openBackendSettings,
                    onSaveEndpoint = { rawUrl -> viewModel.saveAiBackendEndpoint(rawUrl) },
                    onDisconnect = { viewModel.clearAiBackendEndpoint() },
                    onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                )

                // Input & Options Card
                ToolSectionCard(
                    title = "Input & Settings",
                    subtitle = tool.description,
                    trailing = {
                        TextButton(
                            onClick = {
                                primaryInput = ""
                                secondaryInput = ""
                                viewModel.resetAiState()
                            },
                            enabled = primaryInput.isNotEmpty() || secondaryInput.isNotEmpty() || aiState !is AiUiState.Idle,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("ai_clear_input_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear input and output",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    },
                ) {
                    if (aiType == AiToolType.EMAIL_WRITER) {
                        OutlinedTextField(
                            value = secondaryInput,
                            onValueChange = { secondaryInput = it },
                            label = { Text("Recipient Name or Role (Optional)") },
                            placeholder = { Text("e.g., Hiring Manager, Sarah Chen, Client Team") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_secondary_input"),
                        )
                    }

                    if (aiType == AiToolType.SOCIAL_CAPTION_GENERATOR) {
                        Text("Social Platform", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            socialPlatforms.forEach { platform ->
                                FilterChip(
                                    selected = selectedPlatform == platform,
                                    onClick = { selectedPlatform = platform },
                                    label = { Text(platform) },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = primaryInput,
                        onValueChange = { primaryInput = it },
                        label = {
                            Text(
                                when (aiType) {
                                    AiToolType.REWRITER -> "Text to Rewrite"
                                    AiToolType.EMAIL_WRITER -> "Key Points & Email Purpose"
                                    AiToolType.PARAGRAPH_GENERATOR -> "Topic or Key Idea"
                                    AiToolType.SUMMARIZER -> "Article, Document, or Notes to Summarize"
                                    AiToolType.GRAMMAR_CHECKER -> "Text to Check for Grammar & Clarity"
                                    AiToolType.SOCIAL_CAPTION_GENERATOR -> "Post Topic, Product, or Moment"
                                },
                            )
                        },
                        placeholder = {
                            Text(
                                when (aiType) {
                                    AiToolType.REWRITER -> "Paste a sentence or paragraph to rewrite…"
                                    AiToolType.EMAIL_WRITER -> "e.g., Follow up on our Tuesday design review and share next milestones."
                                    AiToolType.PARAGRAPH_GENERATOR -> "e.g., How local-first mobile utilities protect user privacy."
                                    AiToolType.SUMMARIZER -> "Paste long meeting notes or an article excerpt…"
                                    AiToolType.GRAMMAR_CHECKER -> "Paste text to check spelling, punctuation, and sentence flow…"
                                    AiToolType.SOCIAL_CAPTION_GENERATOR -> "e.g., Launching our new dark-mode workspace update this Friday."
                                },
                            )
                        },
                        minLines = 4,
                        maxLines = 9,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_primary_input"),
                    )

                    Text(
                        text = when (aiType) {
                            AiToolType.SUMMARIZER -> "Summary Format"
                            AiToolType.GRAMMAR_CHECKER -> "Correction Focus"
                            else -> "Tone / Style"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        styleOptions.forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(style) },
                            )
                        }
                    }

                    if (aiType == AiToolType.PARAGRAPH_GENERATOR || aiType == AiToolType.SUMMARIZER) {
                        Text("Output Length", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Short", "Medium", "Detailed").forEach { len ->
                                FilterChip(
                                    selected = lengthOption == len,
                                    onClick = { lengthOption = len },
                                    label = { Text(len) },
                                )
                            }
                        }
                    }

                    if (aiType == AiToolType.SOCIAL_CAPTION_GENERATOR) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Include Hashtags", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = includeHashtags,
                                onCheckedChange = { includeHashtags = it },
                                modifier = Modifier.testTag("ai_hashtags_switch"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Include Emojis", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = includeEmojis,
                                onCheckedChange = { includeEmojis = it },
                                modifier = Modifier.testTag("ai_emojis_switch"),
                            )
                        }
                    }

                    // Output Language Selection
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Output language",
                            tint = tool.category.accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Output Language", style = MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("ai_language_selector"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiBackendContract.supportedLanguages.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang) },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.runAiTool(
                                AiRequest(
                                    type = aiType,
                                    primaryInput = primaryInput,
                                    toneOrStyle = selectedStyle,
                                    language = selectedLanguage,
                                    secondaryInput = secondaryInput,
                                    lengthOption = lengthOption,
                                    platform = if (aiType == AiToolType.SOCIAL_CAPTION_GENERATOR) selectedPlatform else "",
                                    includeHashtags = includeHashtags,
                                    includeEmojis = includeEmojis,
                                ),
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = tool.category.accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("ai_generate_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (aiState is AiUiState.Streaming) "Streaming Gemini Output…" else "Generating with Gemini…",
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isCustomBackendConnected) "Generate via Custom Backend" else "Generate with Gemini AI",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Always-visible AI Output Card with Copy, Clear, Save to Cloud & Export controls
                ToolSectionCard(
                    title = "AI Output",
                    subtitle = when (val s = aiState) {
                        is AiUiState.Success -> s.response.notice ?: "Generated via Firebase AI Logic."
                        is AiUiState.Streaming -> "Receiving live response from Gemini…"
                        is AiUiState.Loading -> if (isCustomBackendConnected) {
                            "Waiting for response from your custom HTTPS backend…"
                        } else {
                            "Sending request to Gemini via Firebase AI Logic…"
                        }
                        is AiUiState.BackendNotConfigured -> "Configure an optional backend or clear the URL to use Firebase AI Logic."
                        is AiUiState.Error -> "Request could not be completed."
                        AiUiState.Idle -> "Ready • Output in $selectedLanguage will appear below."
                    },
                    trailing = {
                        TextButton(
                            onClick = { viewModel.resetAiState() },
                            enabled = outputText.isNotEmpty() || aiState is AiUiState.Error || aiState is AiUiState.BackendNotConfigured,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("ai_clear_output_button"),
                        ) {
                            Text("Clear")
                        }
                    },
                ) {
                    when (val state = aiState) {
                        is AiUiState.BackendNotConfigured -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = WarningAmber.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_backend_required_notice"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = "AI backend not connected",
                                            tint = WarningAmber,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = "Live AI Model Not Connected",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = { openBackendSettings = true },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("ai_open_backend_config_button"),
                                    ) {
                                        Text("Configure Optional HTTPS Backend")
                                    }
                                }
                            }
                        }

                        is AiUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ErrorRed.copy(alpha = 0.09f),
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_error_notice"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = ErrorRed,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed,
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }

                    OutlinedTextField(
                        value = outputText,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = {
                            Text(
                                if (isBackendConnected) {
                                    "Your AI-generated result will appear here after tapping Generate with AI."
                                } else {
                                    "AI output stays blank until a real HTTPS AI backend is connected — no fake or hardcoded responses."
                                },
                            )
                        },
                        minLines = 5,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_output_field"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                ExportHelper.copyToClipboard(context, tool.title, outputText)
                                scope.launch { snackbarHostState.showSnackbar("Copied AI output to clipboard.") }
                            },
                            enabled = outputText.isNotBlank() && !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_copy_output_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy AI output",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }

                        Button(
                            onClick = { saveResultLauncher.launch("${tool.id.routeId}.txt") },
                            enabled = outputText.isNotBlank() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = tool.category.accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_download_output_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download AI output as text file",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Save .txt")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (outputText.isBlank() || isSavingToCloud) return@OutlinedButton
                            scope.launch {
                                isSavingToCloud = true
                                val label = primaryInput.trim().lineSequence().firstOrNull().orEmpty().take(72)
                                    .ifBlank { tool.title }
                                viewModel.saveResultToCloud(
                                    tool = tool,
                                    title = label,
                                    content = outputText,
                                ).onSuccess {
                                    snackbarHostState.showSnackbar("Saved to your Cloud Workspace in Firestore.")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to save to cloud.")
                                }
                                isSavingToCloud = false
                            }
                        },
                        enabled = outputText.isNotBlank() && !isBusy && !isSavingToCloud,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_save_cloud_button"),
                    ) {
                        if (isSavingToCloud) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Saving to Cloud…")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Save result to cloud",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Save to Cloud Workspace")
                        }
                    }
                }
            }
        }
    }
}
