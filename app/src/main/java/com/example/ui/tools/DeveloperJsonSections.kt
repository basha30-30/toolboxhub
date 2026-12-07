package com.example.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.engine.DeveloperToolsEngine
import com.example.engine.ExportHelper
import com.example.engine.ImageStatsMath
import com.example.ui.components.ExportActionRow
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen

internal const val SAMPLE_COMPACT_JSON =
    """{"app":"ToolBoxHub","free":true,"categories":7,"tools":["Image","PDF","QR","Developer"],"meta":{"version":2,"localOnly":true}}"""

internal val SAMPLE_PRETTY_JSON = """
{
  "app": "ToolBoxHub",
  "free": true,
  "categories": 7,
  "tools": [
    "Image",
    "PDF",
    "QR",
    "Developer"
  ],
  "meta": {
    "version": 2,
    "localOnly": true
  }
}
""".trimIndent()

@Composable
internal fun DevErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ErrorRed.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dev_error_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Error, contentDescription = "Error", tint = ErrorRed)
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed,
            )
        }
    }
}

@Composable
internal fun JsonFormatterSection(
    codeInput: String,
    indentSpaces: Int,
    minifyMode: Boolean,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onIndentChange: (Int, Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val formattedResult = remember(codeInput, indentSpaces, minifyMode) {
        if (minifyMode) DeveloperToolsEngine.minifyJson(codeInput)
        else DeveloperToolsEngine.formatJson(codeInput, indentSpaces)
    }

    ToolSectionCard(
        title = "JSON Input",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange(SAMPLE_COMPACT_JSON) }) { Text("Sample") }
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
            placeholder = { Text("""{"key": "value"}""", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 5,
            maxLines = 10,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("json_formatter_input"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = !minifyMode && indentSpaces == 2,
                onClick = { onIndentChange(2, false) },
                label = { Text("2 Spaces") },
            )
            FilterChip(
                selected = !minifyMode && indentSpaces == 4,
                onClick = { onIndentChange(4, false) },
                label = { Text("4 Spaces") },
            )
            FilterChip(
                selected = minifyMode,
                onClick = { onIndentChange(indentSpaces, true) },
                label = { Text("Minify") },
            )
        }
    }

    ToolSectionCard(title = if (minifyMode) "Minified JSON Output" else "Formatted JSON Output") {
        formattedResult.onSuccess { out ->
            OutlinedTextField(
                value = out,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 6,
                maxLines = 14,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("json_formatter_output"),
            )
            ExportActionRow(
                onCopy = { onCopy(out) },
                onDownload = {
                    val name = if (minifyMode) "minified.json" else "formatted.json"
                    onDownload(out, name, "application/json")
                },
                downloadLabel = "Download .json",
                accentColor = accentColor,
            )
        }.onFailure { err ->
            DevErrorBanner(err.localizedMessage ?: "Invalid JSON syntax.")
        }
    }
}

@Composable
internal fun JsonValidatorSection(
    codeInput: String,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val validation = remember(codeInput) { DeveloperToolsEngine.validateJson(codeInput) }
    val prettyJson = remember(codeInput) { DeveloperToolsEngine.formatJson(codeInput, 2).getOrNull() }

    ToolSectionCard(
        title = "JSON to Validate",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange(SAMPLE_COMPACT_JSON) }) { Text("Sample") }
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
            placeholder = { Text("Paste JSON object or array to validate...", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 6,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("json_validator_input"),
        )
    }

    ToolSectionCard(title = "Validation Status") {
        if (validation.isValid) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SuccessGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen)
                    Text(
                        text = "Valid JSON — strict RFC-8259 syntax verified",
                        style = MaterialTheme.typography.titleSmall,
                        color = SuccessGreen,
                        modifier = Modifier.testTag("json_valid_badge"),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile("Root Type", validation.rootType, accentColor, Modifier.weight(1f))
                StatMetricTile("Top Items", "${validation.topLevelCount}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile("Total Keys", "${validation.totalKeys}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatMetricTile("Max Depth", "${validation.maxDepth}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
            if (prettyJson != null) {
                ExportActionRow(
                    onCopy = { onCopy(prettyJson) },
                    onDownload = { onDownload(prettyJson, "validated.json", "application/json") },
                    downloadLabel = "Download .json",
                    accentColor = accentColor,
                )
            }
        } else {
            DevErrorBanner(validation.errorMessage ?: "Invalid JSON")
        }
    }
}

@Composable
internal fun JsonMinifierSection(
    codeInput: String,
    monoStyle: TextStyle,
    accentColor: Color,
    onInputChange: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDownload: (String, String, String) -> Unit,
) {
    val minifiedResult = remember(codeInput) { DeveloperToolsEngine.minifyJson(codeInput) }

    ToolSectionCard(
        title = "Pretty JSON Input",
        trailing = {
            Row {
                TextButton(onClick = { onInputChange(SAMPLE_PRETTY_JSON) }) { Text("Sample") }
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
            placeholder = { Text("Paste formatted JSON to compress...", style = monoStyle) },
            textStyle = monoStyle,
            minLines = 6,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("json_minifier_input"),
        )
    }

    ToolSectionCard(title = "Minified JSON Output") {
        minifiedResult.onSuccess { out ->
            val origBytes = codeInput.toByteArray(Charsets.UTF_8).size.toLong()
            val minBytes = out.toByteArray(Charsets.UTF_8).size.toLong()
            val stats = ImageStatsMath.computeCompressionMetrics(origBytes, minBytes)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricTile("Original", ExportHelper.formatFileSize(origBytes), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatMetricTile("Minified", ExportHelper.formatFileSize(minBytes), accentColor, Modifier.weight(1f))
                StatMetricTile("Saved", stats.formattedSummary, if (stats.isSmaller) SuccessGreen else accentColor, Modifier.weight(1f))
            }

            OutlinedTextField(
                value = out,
                onValueChange = {},
                readOnly = true,
                textStyle = monoStyle,
                minLines = 4,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("json_minifier_output"),
            )

            ExportActionRow(
                onCopy = { onCopy(out) },
                onDownload = { onDownload(out, "minified.min.json", "application/json") },
                downloadLabel = "Download .json",
                accentColor = accentColor,
            )
        }.onFailure { err ->
            DevErrorBanner(err.localizedMessage ?: "Invalid JSON syntax.")
        }
    }
}
