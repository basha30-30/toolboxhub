package com.example.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ApiKeyFormat
import com.example.engine.DeveloperToolsEngine
import com.example.engine.ExportHelper
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.ExportActionRow
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiKeyToolScreen(
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val tool = remember { ToolRegistry.findById(ToolId.API_KEY_GENERATOR) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val monoStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, lineHeight = 19.sp)

    var format by remember { mutableStateOf(ApiKeyFormat.BASE64_URL) }
    var prefix by remember { mutableStateOf("sk_live_") }
    var keyLength by remember { mutableFloatStateOf(32f) }
    var batchCount by remember { mutableFloatStateOf(3f) }
    var uppercaseHex by remember { mutableStateOf(false) }

    var generatedKeys by remember {
        mutableStateOf(
            DeveloperToolsEngine.generateApiKeys(
                count = 3,
                length = 32,
                format = ApiKeyFormat.BASE64_URL,
                prefix = "sk_live_",
                uppercase = false,
            ),
        )
    }

    val entropyBits = remember(keyLength, format) {
        DeveloperToolsEngine.estimateEntropyBits(keyLength.roundToInt(), format)
    }
    val strengthLabel = when {
        entropyBits >= 192 -> "Very Strong"
        entropyBits >= 128 -> "Strong"
        else -> "Moderate"
    }
    val strengthColor = if (entropyBits >= 128) SuccessGreen else WarningAmber

    fun regenerate() {
        generatedKeys = DeveloperToolsEngine.generateApiKeys(
            count = batchCount.roundToInt(),
            length = keyLength.roundToInt(),
            format = format,
            prefix = prefix,
            uppercase = uppercaseHex,
        )
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = generatedKeys.joinToString("\n").toByteArray(Charsets.UTF_8)
                ExportHelper.writeBytesToUri(context, uri, payload)
                    .onSuccess { snackbarHostState.showSnackbar("API keys saved.") }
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
                title = tool.name,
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
                    title = "Key Configuration",
                    subtitle = "Generated locally using Android SecureRandom CSPRNG",
                ) {
                    Text("Key Format", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ApiKeyFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = format == fmt,
                                onClick = {
                                    format = fmt
                                    regenerate()
                                },
                                label = { Text(fmt.label) },
                                modifier = Modifier.testTag("api_key_format_${fmt.name.lowercase()}"),
                            )
                        }
                    }

                    Text("Prefix Presets", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("" to "None", "sk_live_" to "sk_live_", "pk_live_" to "pk_live_", "api_" to "api_", "tok_" to "tok_")
                            .forEach { (value, label) ->
                                FilterChip(
                                    selected = prefix == value,
                                    onClick = {
                                        prefix = value
                                        regenerate()
                                    },
                                    label = { Text(label) },
                                )
                            }
                    }

                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it },
                        label = { Text("Custom Prefix (Optional)") },
                        placeholder = { Text("e.g. tb_live_") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = tool.category.accentColor)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_prefix_input"),
                    )

                    Text(
                        text = "Random Body Length: ${keyLength.roundToInt()} characters",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = keyLength,
                        onValueChange = { keyLength = it },
                        valueRange = 16f..64f,
                        modifier = Modifier.testTag("api_key_length_slider"),
                    )

                    Text(
                        text = "Quantity: ${batchCount.roundToInt()} key(s)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = batchCount,
                        onValueChange = { batchCount = it },
                        valueRange = 1f..15f,
                    )

                    if (format == ApiKeyFormat.HEX || format == ApiKeyFormat.UUID_TOKEN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("UPPERCASE Hex Characters", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = uppercaseHex,
                                onCheckedChange = {
                                    uppercaseHex = it
                                    regenerate()
                                },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMetricTile(
                            label = "Entropy",
                            value = "$entropyBits bits",
                            accentColor = strengthColor,
                            modifier = Modifier.weight(1f),
                        )
                        StatMetricTile(
                            label = "Strength",
                            value = strengthLabel,
                            accentColor = strengthColor,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Button(
                        onClick = { regenerate() },
                        colors = ButtonDefaults.buttonColors(containerColor = tool.category.accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("generate_api_keys_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate API Keys", fontWeight = FontWeight.SemiBold)
                    }
                }

                ToolSectionCard(
                    title = "Generated API Keys (${generatedKeys.size})",
                    subtitle = "Tap any key to copy immediately. Store production keys in environment secrets.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        generatedKeys.forEachIndexed { idx, key ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ExportHelper.copyToClipboard(context, "API Key", key)
                                        scope.launch { snackbarHostState.showSnackbar("API key copied to clipboard.") }
                                    }
                                    .testTag("generated_api_key_$idx"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = key,
                                        style = monoStyle,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy API key",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    val allJoined = generatedKeys.joinToString("\n")
                    ExportActionRow(
                        onCopy = {
                            ExportHelper.copyToClipboard(context, "API Keys", allJoined)
                            scope.launch { snackbarHostState.showSnackbar("All ${generatedKeys.size} keys copied.") }
                        },
                        onDownload = { saveLauncher.launch("toolboxhub_api_keys.txt") },
                        onShare = {
                            scope.launch {
                                ExportHelper.shareBytes(
                                    context = context,
                                    bytes = allJoined.toByteArray(Charsets.UTF_8),
                                    fileName = "toolboxhub_api_keys.txt",
                                    mimeType = "text/plain",
                                ).onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to share API keys.")
                                }
                            }
                        },
                        downloadLabel = "Save .txt",
                        accentColor = tool.category.accentColor,
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tool.category.accentColor.copy(alpha = 0.08f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = tool.category.accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Keys are created purely on-device and never logged or transmitted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
