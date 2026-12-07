package com.example.ui.tools

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.QrCodeGenerator
import com.example.engine.QrResolutionPreset
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

private val qrForegroundSwatches = listOf(
    AndroidColor.BLACK to "Black",
    0xFF1D4ED8.toInt() to "Royal Blue",
    0xFF6D28D9.toInt() to "Deep Purple",
    0xFF047857.toInt() to "Emerald",
    0xFFB91C1C.toInt() to "Crimson",
    0xFF0F766E.toInt() to "Teal",
    0xFF334155.toInt() to "Slate",
    AndroidColor.WHITE to "White",
)

private val qrBackgroundSwatches = listOf(
    AndroidColor.WHITE to "Pure White",
    0xFFF8FAFC.toInt() to "Soft Slate",
    0xFFEFF6FF.toInt() to "Ice Blue",
    0xFFF3E8FF.toInt() to "Soft Lavender",
    0xFFFEF9C3.toInt() to "Warm Cream",
    0xFFECFDF5.toInt() to "Mint",
    0xFF0F172A.toInt() to "Dark Navy",
)

@Composable
internal fun QrAppearanceCard(
    fgColorInt: Int,
    bgColorInt: Int,
    qrSizePx: Float,
    onFgColorChange: (Int) -> Unit,
    onBgColorChange: (Int) -> Unit,
    onSizePxChange: (Float) -> Unit,
) {
    var fgHexInput by remember(fgColorInt) { mutableStateOf(QrCodeGenerator.formatHexColor(fgColorInt)) }
    var bgHexInput by remember(bgColorInt) { mutableStateOf(QrCodeGenerator.formatHexColor(bgColorInt)) }

    val contrast = remember(fgColorInt, bgColorInt) {
        QrCodeGenerator.contrastRatio(fgColorInt, bgColorInt)
    }

    ToolSectionCard(
        title = "Customize Colors & Resolution",
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(
                    onClick = {
                        val oldFg = fgColorInt
                        onFgColorChange(bgColorInt)
                        onBgColorChange(oldFg)
                    },
                    modifier = Modifier.testTag("qr_swap_colors_button"),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Swap")
                }
                TextButton(
                    onClick = {
                        onFgColorChange(AndroidColor.BLACK)
                        onBgColorChange(AndroidColor.WHITE)
                    },
                    modifier = Modifier.testTag("qr_reset_colors_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        },
    ) {
        // Foreground Color Picker
        Text("QR Code Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(
            swatches = qrForegroundSwatches,
            selectedColor = fgColorInt,
            testTagPrefix = "qr_fg_swatch",
            onSelect = onFgColorChange,
        )

        // Background Color Picker
        Text("Background Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(
            swatches = qrBackgroundSwatches,
            selectedColor = bgColorInt,
            testTagPrefix = "qr_bg_swatch",
            onSelect = onBgColorChange,
        )

        // Custom Hex Color Inputs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = fgHexInput,
                onValueChange = { raw ->
                    val filtered = raw.take(7)
                    fgHexInput = filtered
                    QrCodeGenerator.parseHexColorOrNull(filtered)?.let(onFgColorChange)
                },
                label = { Text("QR Hex") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .weight(1f)
                    .testTag("qr_fg_hex_input"),
            )
            OutlinedTextField(
                value = bgHexInput,
                onValueChange = { raw ->
                    val filtered = raw.take(7)
                    bgHexInput = filtered
                    QrCodeGenerator.parseHexColorOrNull(filtered)?.let(onBgColorChange)
                },
                label = { Text("Background Hex") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .weight(1f)
                    .testTag("qr_bg_hex_input"),
            )
        }

        if (contrast < 3.0) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Low color contrast — pick a darker QR color or lighter background for reliable scanning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        // Resolution Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("PNG Export Resolution", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${qrSizePx.roundToInt()} × ${qrSizePx.roundToInt()} px",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            QrResolutionPreset.entries.forEach { preset ->
                FilterChip(
                    selected = qrSizePx.roundToInt() == preset.sizePx,
                    onClick = { onSizePxChange(preset.sizePx.toFloat()) },
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("qr_res_${preset.sizePx}"),
                )
            }
        }

        Slider(
            value = qrSizePx.coerceIn(384f, 2048f),
            onValueChange = onSizePxChange,
            valueRange = 384f..2048f,
            modifier = Modifier.testTag("qr_resolution_slider"),
        )
    }
}

@Composable
private fun ColorSwatchRow(
    swatches: List<Pair<Int, String>>,
    selectedColor: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        swatches.forEachIndexed { idx, (colorInt, label) ->
            val selected = selectedColor == colorInt
            val isLight = QrCodeGenerator.contrastRatio(colorInt, AndroidColor.BLACK) > 7.0
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(colorInt))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .semantics { contentDescription = label }
                    .clickable { onSelect(colorInt) }
                    .testTag("${testTagPrefix}_$idx"),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Text(
                        text = "✓",
                        color = if (isLight) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
