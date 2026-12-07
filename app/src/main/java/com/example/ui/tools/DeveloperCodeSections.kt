package com.example.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CodeFormattersEngine
import com.example.engine.DeveloperToolsEngine
import com.example.engine.UrlEncodingMode
import com.example.model.ToolId
import com.example.ui.components.ExportActionRow
import com.example.ui.components.ToolSectionCard
import kotlin.math.roundToInt

internal const val SAMPLE_HTML =
    """<section class="hero"><h1>ToolBoxHub</h1><p>Fast <strong>free</strong> developer utilities.</p><br/><button type="button">Launch</button></section>"""

internal const val SAMPLE_JS =
    """function formatTools(items){const active=items.filter(x=>x.free);for(let i=0;i<active.length;i++){console.log("Tool:",active[i].name);}return active;}"""

internal const val SAMPLE_URL =
    "https://toolboxhub.app/search?q=json formatter & base64&lang=en-US"

@Composable
internal fun Base64EncoderSection(
    codeInput: String,
    urlSafe: Boolean,
    omitPadding: Boolean,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onUrlSafeChange: (Boolean) -> Unit,
    onOmitPaddingChange: (Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
    onOpenDecoder: () -> Unit,
) {
    val encoded = remember(codeInput, urlSafe, omitPadding) {
        CodeFormattersEngine.encodeBase64(codeInput, urlSafe = urlSafe, omitPadding = omitPadding)
    }

    ToolSectionCard(
        title = "Plain Text Input (UTF-8)",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange("Hello from ToolBoxHub Developer Tools!") }) { Text("Sample") }
                TextButton(
                    onClick = { onInputChange("") },
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        OutlinedTextField(
            value = codeInput,
            onValueChange = onInputChange,
            placeholder = { Text("Enter plain text to encode to Base64...", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("base64_encoder_input"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("URL-Safe Alphabet (- and _)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = urlSafe, onCheckedChange = onUrlSafeChange)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Omit trailing '=' padding", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = omitPadding, onCheckedChange = onOmitPaddingChange)
        }
    }

    ToolSectionCard(title = "Encoded Base64 Output") {
        if (codeInput.isEmpty()) {
            Text(
                text = "Type or paste text above to encode instantaneously.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            OutlinedTextField(
                value = encoded,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("base64_encoder_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(encoded) },
                onDownload = { onDownload(encoded, "base64_encoded.txt", "text/plain") },
                downloadLabel = "Download .txt",
                accentColor = accentColor,
            )
        }
        OutlinedButton(
            onClick = onOpenDecoder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Switch to Base64 Decoder")
        }
    }
}

@Composable
internal fun Base64DecoderSection(
    codeInput: String,
    urlSafe: Boolean,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onUrlSafeChange: (Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
    onOpenEncoder: () -> Unit,
) {
    val decodedResult = remember(codeInput, urlSafe) {
        CodeFormattersEngine.decodeBase64(codeInput, urlSafe = urlSafe)
    }

    ToolSectionCard(
        title = "Base64 String Input",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange("SGVsbG8gZnJvbSBUb29sQm94SHViIQ==") }) { Text("Sample") }
                TextButton(
                    onClick = { onInputChange("") },
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        OutlinedTextField(
            value = codeInput,
            onValueChange = onInputChange,
            placeholder = { Text("Paste Base64 string (e.g. SGVsbG8=)", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("base64_decoder_input"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Accept URL-Safe Base64 (- and _)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = urlSafe, onCheckedChange = onUrlSafeChange)
        }
    }

    ToolSectionCard(title = "Decoded UTF-8 Output") {
        decodedResult.onSuccess { out ->
            OutlinedTextField(
                value = out,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("base64_decoder_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(out) },
                onDownload = { onDownload(out, "base64_decoded.txt", "text/plain") },
                downloadLabel = "Download .txt",
                accentColor = accentColor,
            )
        }.onFailure { err ->
            DevErrorBanner(err.localizedMessage ?: "Invalid Base64 string.")
        }
        OutlinedButton(
            onClick = onOpenEncoder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Switch to Base64 Encoder")
        }
    }
}

@Composable
internal fun UuidGeneratorSection(
    uuidCount: Float,
    uuidUpper: Boolean,
    uuidNoHyphens: Boolean,
    uuids: List<String>,
    monoStyle: TextStyle,
    accentColor: Color,
    onCountChange: (Float) -> Unit,
    onUpperChange: (Boolean) -> Unit,
    onNoHyphensChange: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onClear: () -> Unit,
    onCopySingle: (String) -> Unit,
    onCopyAll: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    ToolSectionCard(title = "UUID v4 Options") {
        Text(
            text = "Quantity: ${uuidCount.roundToInt()} UUIDs",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = uuidCount,
            onValueChange = onCountChange,
            valueRange = 1f..25f,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("UPPERCASE letters", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = uuidUpper, onCheckedChange = onUpperChange)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Remove hyphens", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = uuidNoHyphens, onCheckedChange = onNoHyphensChange)
        }
        Button(
            onClick = onGenerate,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("generate_uuid_button"),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Generate New UUIDs", fontWeight = FontWeight.SemiBold)
        }
    }

    ToolSectionCard(
        title = "Generated UUIDs (${uuids.size})",
        subtitle = "Tap any UUID to copy it individually",
        trailing = {
            if (uuids.isNotEmpty()) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        if (uuids.isEmpty()) {
            Text(
                text = "Tap Generate New UUIDs above to create cryptographically random v4 IDs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uuids.forEach { id ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCopySingle(id) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = id,
                                style = monoStyle,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy UUID",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val allJoined = uuids.joinToString("\n")
            ExportActionRow(
                onCopy = { onCopyAll(allJoined) },
                onDownload = { onDownload(allJoined, "uuids.txt", "text/plain") },
                downloadLabel = "Download .txt",
                accentColor = accentColor,
            )
        }
    }
}

@Composable
internal fun HtmlFormatterSection(
    codeInput: String,
    indentSpaces: Int,
    minifyMode: Boolean,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onModeChange: (Int, Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val htmlOut = remember(codeInput, indentSpaces, minifyMode) {
        if (minifyMode) DeveloperToolsEngine.minifyHtml(codeInput)
        else DeveloperToolsEngine.formatHtml(codeInput, indentSpaces)
    }

    ToolSectionCard(
        title = "HTML Source Input",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange(SAMPLE_HTML) }) { Text("Sample") }
                TextButton(
                    onClick = { onInputChange("") },
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        OutlinedTextField(
            value = codeInput,
            onValueChange = onInputChange,
            placeholder = { Text("<div><p>Paste HTML here...</p></div>", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 5,
            maxLines = 10,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("html_formatter_input"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = !minifyMode && indentSpaces == 2,
                onClick = { onModeChange(2, false) },
                label = { Text("Beautify (2sp)") },
            )
            FilterChip(
                selected = !minifyMode && indentSpaces == 4,
                onClick = { onModeChange(4, false) },
                label = { Text("Beautify (4sp)") },
            )
            FilterChip(
                selected = minifyMode,
                onClick = { onModeChange(indentSpaces, true) },
                label = { Text("Minify") },
            )
        }
    }

    ToolSectionCard(title = if (minifyMode) "Minified HTML Output" else "Formatted HTML Output") {
        if (codeInput.isBlank()) {
            DevErrorBanner("Enter HTML markup above to format or minify.")
        } else {
            OutlinedTextField(
                value = htmlOut,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 6,
                maxLines = 14,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("html_formatter_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(htmlOut) },
                onDownload = {
                    val file = if (minifyMode) "minified.html" else "formatted.html"
                    onDownload(htmlOut, file, "text/html")
                },
                downloadLabel = "Download .html",
                accentColor = accentColor,
            )
        }
    }
}

@Composable
internal fun UrlEncoderDecoderSection(
    codeInput: String,
    encodeMode: Boolean,
    encodingMode: UrlEncodingMode,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onEncodeModeChange: (Boolean) -> Unit,
    onEncodingStyleChange: (UrlEncodingMode) -> Unit,
    onSwap: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val result = remember(codeInput, encodeMode, encodingMode) {
        if (encodeMode) {
            if (codeInput.isEmpty()) Result.failure(IllegalArgumentException("Enter a URL or text to encode."))
            else Result.success(CodeFormattersEngine.encodeUrl(codeInput, encodingMode))
        } else {
            CodeFormattersEngine.decodeUrl(codeInput, encodingMode)
        }
    }

    ToolSectionCard(
        title = if (encodeMode) "URL / Text to Encode" else "Encoded URL to Decode",
        trailing = {
            Row {
                TextButton(
                    onClick = {
                        onInputChange(
                            if (encodeMode) SAMPLE_URL
                            else CodeFormattersEngine.encodeUrl(SAMPLE_URL, encodingMode),
                        )
                    },
                ) { Text("Sample") }
                TextButton(
                    onClick = { onInputChange("") },
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = encodeMode,
                onClick = { onEncodeModeChange(true) },
                label = { Text("Encode URL") },
                modifier = Modifier.testTag("url_mode_encode"),
            )
            FilterChip(
                selected = !encodeMode,
                onClick = { onEncodeModeChange(false) },
                label = { Text("Decode URL") },
                modifier = Modifier.testTag("url_mode_decode"),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            UrlEncodingMode.entries.forEach { style ->
                FilterChip(
                    selected = encodingMode == style,
                    onClick = { onEncodingStyleChange(style) },
                    label = { Text(style.label) },
                )
            }
        }
        OutlinedTextField(
            value = codeInput,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    text = if (encodeMode) "https://example.com/path?name=Jane Doe" else "https%3A%2F%2Fexample.com",
                    style = monoStyle,
                )
            },
            textStyle = monoStyle,
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("url_codec_input"),
        )
    }

    ToolSectionCard(title = if (encodeMode) "Encoded Output" else "Decoded Output") {
        result.onSuccess { out ->
            OutlinedTextField(
                value = out,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_codec_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(out) },
                onDownload = { onDownload(out, "url_output.txt", "text/plain") },
                downloadLabel = "Download .txt",
                accentColor = accentColor,
            )
            OutlinedButton(
                onClick = { onSwap(out) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Swap Output to Input & Flip Mode")
            }
        }.onFailure { err ->
            DevErrorBanner(err.localizedMessage ?: "Invalid URL encoding.")
        }
    }
}

@Composable
internal fun JsFormatterSection(
    codeInput: String,
    indentSpaces: Int,
    minifyMode: Boolean,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onModeChange: (Int, Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val jsResult = remember(codeInput, indentSpaces, minifyMode) {
        if (minifyMode) CodeFormattersEngine.minifyJavaScript(codeInput)
        else CodeFormattersEngine.formatJavaScript(codeInput, indentSpaces)
    }

    ToolSectionCard(
        title = "JavaScript Input",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange(SAMPLE_JS) }) { Text("Sample") }
                TextButton(
                    onClick = { onInputChange("") },
                    modifier = Modifier.testTag("dev_clear_button"),
                ) { Text("Clear") }
            }
        },
    ) {
        OutlinedTextField(
            value = codeInput,
            onValueChange = onInputChange,
            placeholder = { Text("function hello(name) { return `Hi ${'$'}{name}`; }", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 5,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("js_formatter_input"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = !minifyMode && indentSpaces == 2,
                onClick = { onModeChange(2, false) },
                label = { Text("Beautify (2sp)") },
            )
            FilterChip(
                selected = !minifyMode && indentSpaces == 4,
                onClick = { onModeChange(4, false) },
                label = { Text("Beautify (4sp)") },
            )
            FilterChip(
                selected = minifyMode,
                onClick = { onModeChange(indentSpaces, true) },
                label = { Text("Minify") },
            )
        }
    }

    ToolSectionCard(title = if (minifyMode) "Minified JavaScript" else "Formatted JavaScript") {
        jsResult.onSuccess { out ->
            OutlinedTextField(
                value = out,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 6,
                maxLines = 14,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("js_formatter_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(out) },
                onDownload = {
                    val file = if (minifyMode) "script.min.js" else "formatted.js"
                    onDownload(out, file, "application/javascript")
                },
                downloadLabel = "Download .js",
                accentColor = accentColor,
            )
        }.onFailure { err ->
            DevErrorBanner(err.localizedMessage ?: "Invalid JavaScript syntax.")
        }
    }
}
