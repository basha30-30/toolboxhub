package com.example.ui.tools

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.ImageOutputFormat
import com.example.engine.ImageStatsMath
import com.example.engine.LoadedImageInfo
import com.example.model.ToolId
import kotlin.math.roundToInt

@Composable
internal fun ImageToolSettingsContent(
    toolId: ToolId,
    info: LoadedImageInfo,
    accentColor: Color,
    quality: Float,
    onQualityChange: (Float) -> Unit,
    selectedFormat: ImageOutputFormat,
    onFormatChange: (ImageOutputFormat) -> Unit,
    enableCustomResize: Boolean,
    onEnableCustomResizeChange: (Boolean) -> Unit,
    widthInput: String,
    heightInput: String,
    lockAspect: Boolean,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleLockAspect: () -> Unit,
    onApplyPreset: (Int, Int) -> Unit,
    losslessWebp: Boolean,
    onLosslessWebpChange: (Boolean) -> Unit,
    matteColor: Int,
    onMatteColorChange: (Int) -> Unit,
) {
    when (toolId) {
        ToolId.IMAGE_COMPRESSOR -> {
            FormatSelectorRow(
                label = "Output Format",
                formats = listOf(ImageOutputFormat.JPEG, ImageOutputFormat.WEBP),
                selected = selectedFormat,
                onSelect = onFormatChange,
            )
            QualityControlBlock(
                label = "Compression Quality",
                quality = quality,
                range = 10f..98f,
                presets = listOf("Small (45%)" to 45f, "Balanced (70%)" to 70f, "High (88%)" to 88f),
                onQualityChange = onQualityChange,
            )
            OptionalResizeToggleBlock(
                info = info,
                accentColor = accentColor,
                enabled = enableCustomResize,
                onEnabledChange = onEnableCustomResizeChange,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
        }

        ToolId.IMAGE_RESIZER -> {
            DimensionInputsBlock(
                info = info,
                accentColor = accentColor,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
            FormatSelectorRow(
                label = "Save As Format",
                formats = ImageOutputFormat.entries,
                selected = selectedFormat,
                onSelect = onFormatChange,
            )
            if (selectedFormat != ImageOutputFormat.PNG) {
                QualityControlBlock(
                    label = "${selectedFormat.label} Quality",
                    quality = quality,
                    range = 20f..100f,
                    presets = listOf("Compact (65%)" to 65f, "Balanced (85%)" to 85f, "Max (95%)" to 95f),
                    onQualityChange = onQualityChange,
                )
            }
        }

        ToolId.JPG_TO_PNG -> {
            Text(
                text = "Lossless PNG encoding preserves crisp edges, text, and full alpha transparency with zero re-compression artifacts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OptionalResizeToggleBlock(
                info = info,
                accentColor = accentColor,
                enabled = enableCustomResize,
                onEnabledChange = onEnableCustomResizeChange,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
        }

        ToolId.PNG_TO_JPG -> {
            Text(
                text = "Background Matte (fills transparent PNG areas)",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val palette = listOf(
                    AndroidColor.WHITE to "White background",
                    AndroidColor.BLACK to "Black background",
                    0xFFF1F5F9.toInt() to "Slate background",
                    0xFF2563EB.toInt() to "Blue background",
                )
                palette.forEach { (colorInt, label) ->
                    val selected = matteColor == colorInt
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(colorInt))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                            .semantics { contentDescription = label }
                            .clickable { onMatteColorChange(colorInt) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Text(
                                text = "✓",
                                color = if (colorInt == AndroidColor.WHITE || colorInt == 0xFFF1F5F9.toInt()) {
                                    Color.Black
                                } else {
                                    Color.White
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            QualityControlBlock(
                label = "JPG Quality",
                quality = quality,
                range = 20f..100f,
                presets = listOf("Small (60%)" to 60f, "Balanced (85%)" to 85f, "High (95%)" to 95f),
                onQualityChange = onQualityChange,
            )
            OptionalResizeToggleBlock(
                info = info,
                accentColor = accentColor,
                enabled = enableCustomResize,
                onEnabledChange = onEnableCustomResizeChange,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
        }

        ToolId.WEBP_CONVERTER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lossless WebP", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Turn off for significantly smaller lossy WebP files",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = losslessWebp,
                    onCheckedChange = onLosslessWebpChange,
                    modifier = Modifier.testTag("lossless_webp_switch"),
                )
            }
            if (!losslessWebp) {
                QualityControlBlock(
                    label = "WebP Quality",
                    quality = quality,
                    range = 15f..100f,
                    presets = listOf("Web Small (60%)" to 60f, "Balanced (80%)" to 80f, "High (92%)" to 92f),
                    onQualityChange = onQualityChange,
                )
            }
            OptionalResizeToggleBlock(
                info = info,
                accentColor = accentColor,
                enabled = enableCustomResize,
                onEnabledChange = onEnableCustomResizeChange,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
        }

        else -> Unit
    }
}

@Composable
private fun FormatSelectorRow(
    label: String,
    formats: List<ImageOutputFormat>,
    selected: ImageOutputFormat,
    onSelect: (ImageOutputFormat) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            formats.forEach { fmt ->
                FilterChip(
                    selected = selected == fmt,
                    onClick = { onSelect(fmt) },
                    label = { Text(fmt.label) },
                    modifier = Modifier.testTag("format_chip_${fmt.extension}"),
                )
            }
        }
    }
}

@Composable
private fun QualityControlBlock(
    label: String,
    quality: Float,
    range: ClosedFloatingPointRange<Float>,
    presets: List<Pair<String, Float>>,
    onQualityChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${quality.roundToInt()}%",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = quality.coerceIn(range.start, range.endInclusive),
            onValueChange = onQualityChange,
            valueRange = range,
            modifier = Modifier.testTag("quality_slider"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            presets.forEach { (title, presetValue) ->
                FilterChip(
                    selected = quality.roundToInt() == presetValue.roundToInt(),
                    onClick = { onQualityChange(presetValue) },
                    label = { Text(title) },
                )
            }
        }
    }
}

@Composable
private fun OptionalResizeToggleBlock(
    info: LoadedImageInfo,
    accentColor: Color,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    widthInput: String,
    heightInput: String,
    lockAspect: Boolean,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleLockAspect: () -> Unit,
    onApplyPreset: (Int, Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Custom Dimensions (Optional)", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Resize width & height while processing",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("optional_resize_switch"),
            )
        }
        if (enabled) {
            DimensionInputsBlock(
                info = info,
                accentColor = accentColor,
                widthInput = widthInput,
                heightInput = heightInput,
                lockAspect = lockAspect,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleLockAspect = onToggleLockAspect,
                onApplyPreset = onApplyPreset,
            )
        }
    }
}

@Composable
private fun DimensionInputsBlock(
    info: LoadedImageInfo,
    accentColor: Color,
    widthInput: String,
    heightInput: String,
    lockAspect: Boolean,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleLockAspect: () -> Unit,
    onApplyPreset: (Int, Int) -> Unit,
) {
    val parsedW = widthInput.toIntOrNull()
    val parsedH = heightInput.toIntOrNull()
    val widthError = parsedW == null || parsedW !in ImageStatsMath.MIN_DIMENSION_PX..ImageStatsMath.MAX_DIMENSION_PX
    val heightError = parsedH == null || parsedH !in ImageStatsMath.MIN_DIMENSION_PX..ImageStatsMath.MAX_DIMENSION_PX

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = widthInput,
                onValueChange = onWidthChange,
                label = { Text("Width (px)") },
                isError = widthInput.isNotEmpty() && widthError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("resize_width_input"),
            )
            IconButton(
                onClick = onToggleLockAspect,
                modifier = Modifier
                    .defaultMinSize(48.dp, 48.dp)
                    .testTag("aspect_lock_button"),
            ) {
                Icon(
                    imageVector = if (lockAspect) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = if (lockAspect) "Aspect ratio locked" else "Aspect ratio unlocked",
                    tint = if (lockAspect) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                value = heightInput,
                onValueChange = onHeightChange,
                label = { Text("Height (px)") },
                isError = heightInput.isNotEmpty() && heightError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("resize_height_input"),
            )
        }
        if ((widthInput.isNotEmpty() && widthError) || (heightInput.isNotEmpty() && heightError)) {
            Text(
                text = "Dimensions must be between ${ImageStatsMath.MIN_DIMENSION_PX} and ${ImageStatsMath.MAX_DIMENSION_PX} px.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Text("Quick Presets", style = MaterialTheme.typography.labelMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                "25%" to 0.25,
                "50%" to 0.5,
                "75%" to 0.75,
                "1080px" to null,
                "Original" to 1.0,
            ).forEach { (label, factor) ->
                FilterChip(
                    selected = false,
                    onClick = {
                        val (newW, newH) = if (factor != null) {
                            (info.width * factor).roundToInt()
                                .coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX) to
                                (info.height * factor).roundToInt()
                                    .coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX)
                        } else {
                            val scale = 1080.0 / maxOf(info.width, info.height).coerceAtLeast(1)
                            (info.width * scale).roundToInt()
                                .coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX) to
                                (info.height * scale).roundToInt()
                                    .coerceIn(ImageStatsMath.MIN_DIMENSION_PX, ImageStatsMath.MAX_DIMENSION_PX)
                        }
                        onApplyPreset(newW, newH)
                    },
                    label = { Text(label) },
                )
            }
        }
    }
}
