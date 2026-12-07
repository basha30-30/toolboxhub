package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ExportHelper
import com.example.engine.ImageProcessor
import com.example.engine.QrCodeGenerator
import com.example.engine.WifiEncryption
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.ExportActionRow
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun QrToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTool: (ToolId) -> Unit = {},
) {
    val tool = remember(toolId) { ToolRegistry.findById(toolId) }
    val qrTools = remember { ToolRegistry.toolsInCategory(ToolCategory.QR_CODE) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // URL state
    var urlText by remember(toolId) { mutableStateOf("https://toolboxhub.app") }

    // Wi-Fi state
    var wifiSsid by remember(toolId) { mutableStateOf("Office_WiFi") }
    var wifiPassword by remember(toolId) { mutableStateOf("") }
    var wifiEncryption by remember(toolId) { mutableStateOf(WifiEncryption.WPA) }
    var wifiHidden by remember(toolId) { mutableStateOf(false) }

    // WhatsApp state
    var waCountryCode by remember(toolId) { mutableStateOf("+1") }
    var waPhone by remember(toolId) { mutableStateOf("5551234567") }
    var waMessage by remember(toolId) { mutableStateOf("Hello! Reaching out via ToolBoxHub.") }

    // Text state
    var plainText by remember(toolId) { mutableStateOf("Welcome to ToolBoxHub — Free Instant QR Codes!") }

    // Email state
    var emailTo by remember(toolId) { mutableStateOf("hello@example.com") }
    var emailSubject by remember(toolId) { mutableStateOf("Quick Inquiry") }
    var emailBody by remember(toolId) { mutableStateOf("Hi there,\nI scanned your QR code and wanted to connect.") }

    // Style & Resolution state
    var qrFgColorInt by remember(toolId) { mutableIntStateOf(AndroidColor.BLACK) }
    var qrBgColorInt by remember(toolId) { mutableIntStateOf(AndroidColor.WHITE) }
    var qrSizePx by remember(toolId) { mutableFloatStateOf(1024f) }
    var qrPreviewBitmap by remember(toolId) { mutableStateOf<Bitmap?>(null) }
    var pendingDownloadResolutionPx by remember(toolId) { mutableIntStateOf(1024) }

    val payload = when (toolId) {
        ToolId.URL_QR_CODE -> QrCodeGenerator.buildUrlPayload(urlText)
        ToolId.WIFI_QR_CODE -> if (wifiSsid.isBlank()) "" else {
            QrCodeGenerator.buildWifiPayload(wifiSsid, wifiPassword, wifiEncryption, wifiHidden)
        }

        ToolId.WHATSAPP_QR_CODE -> if (waPhone.filter { it.isDigit() }.isEmpty()) "" else {
            QrCodeGenerator.buildWhatsAppPayload(waCountryCode, waPhone, waMessage)
        }

        ToolId.TEXT_QR_CODE -> QrCodeGenerator.buildTextPayload(plainText)

        ToolId.EMAIL_QR_CODE -> QrCodeGenerator.buildEmailPayload(emailTo, emailSubject, emailBody)

        else -> ""
    }

    // Generate fast 512px live preview with a brief debounce for silky-smooth typing
    LaunchedEffect(payload, qrFgColorInt, qrBgColorInt) {
        if (payload.isNotBlank()) {
            delay(60)
            qrPreviewBitmap = QrCodeGenerator.generateBitmap(
                content = payload,
                sizePx = 512,
                foregroundColor = qrFgColorInt,
                backgroundColor = qrBgColorInt,
            ).getOrNull()
        } else {
            qrPreviewBitmap = null
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        if (uri != null && payload.isNotBlank()) {
            scope.launch {
                val targetRes = pendingDownloadResolutionPx
                QrCodeGenerator.generateBitmap(
                    content = payload,
                    sizePx = targetRes,
                    foregroundColor = qrFgColorInt,
                    backgroundColor = qrBgColorInt,
                ).onSuccess { hiResBmp ->
                    val bytes = QrCodeGenerator.bitmapToPngBytesAsync(hiResBmp)
                    hiResBmp.recycle()
                    ExportHelper.writeBytesToUri(context, uri, bytes)
                        .onSuccess {
                            snackbarHostState.showSnackbar("Saved ${targetRes}×${targetRes} PNG QR Code.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.localizedMessage ?: "Save failed.")
                        }
                }.onFailure {
                    snackbarHostState.showSnackbar(it.localizedMessage ?: "Failed to render QR code.")
                }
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
            // Quick switcher across all 5 dedicated QR Code Generator pages
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(qrTools, key = { it.id.name }) { item ->
                    val isSelected = item.id == toolId
                    FilterChip(
                        selected = isSelected,
                        onClick = { if (!isSelected) onSelectTool(item.id) },
                        label = { Text(item.name.removeSuffix(" Generator")) },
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
                        modifier = Modifier.testTag("qr_tool_switch_${item.id.routeId}"),
                    )
                }
            }

            ToolContentContainer {
                PrivacyLocalBadge()

                ToolSectionCard(title = "QR Code Content") {
                    when (toolId) {
                        ToolId.URL_QR_CODE -> {
                            OutlinedTextField(
                                value = urlText,
                                onValueChange = { urlText = it },
                                label = { Text("Website URL") },
                                placeholder = { Text("https://example.com") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_url_input"),
                                maxLines = 3,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                listOf("https://", "https://www.", "Clear").forEach { quick ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            urlText = if (quick == "Clear") "" else {
                                                val stripped = urlText.removePrefix("https://").removePrefix("http://")
                                                "$quick$stripped"
                                            }
                                        },
                                        label = { Text(quick) },
                                    )
                                }
                            }
                        }

                        ToolId.WIFI_QR_CODE -> {
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                label = { Text("Network Name (SSID)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_wifi_ssid_input"),
                            )
                            Text("Security Type", style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                WifiEncryption.entries.forEach { enc ->
                                    FilterChip(
                                        selected = wifiEncryption == enc,
                                        onClick = { wifiEncryption = enc },
                                        label = { Text(enc.label) },
                                    )
                                }
                            }
                            if (wifiEncryption != WifiEncryption.NONE) {
                                OutlinedTextField(
                                    value = wifiPassword,
                                    onValueChange = { wifiPassword = it },
                                    label = { Text("Wi-Fi Password") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_wifi_password_input"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Hidden Network", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = wifiHidden, onCheckedChange = { wifiHidden = it })
                            }
                        }

                        ToolId.WHATSAPP_QR_CODE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = waCountryCode,
                                    onValueChange = { waCountryCode = it },
                                    label = { Text("Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.weight(0.35f),
                                )
                                OutlinedTextField(
                                    value = waPhone,
                                    onValueChange = { waPhone = it },
                                    label = { Text("WhatsApp Phone Number") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .weight(0.65f)
                                        .testTag("qr_whatsapp_phone_input"),
                                )
                            }
                            OutlinedTextField(
                                value = waMessage,
                                onValueChange = { waMessage = it },
                                label = { Text("Pre-filled Message (Optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                            )
                        }

                        ToolId.TEXT_QR_CODE -> {
                            OutlinedTextField(
                                value = plainText,
                                onValueChange = { if (it.length <= 1000) plainText = it },
                                label = { Text("Plain Text, Note, or Code") },
                                placeholder = { Text("Type any text to encode into a QR code...") },
                                supportingText = { Text("${plainText.length} / 1000 characters") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_text_input"),
                                minLines = 3,
                                maxLines = 6,
                            )
                        }

                        ToolId.EMAIL_QR_CODE -> {
                            OutlinedTextField(
                                value = emailTo,
                                onValueChange = { emailTo = it },
                                label = { Text("Recipient Email Address") },
                                placeholder = { Text("name@example.com") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_email_to_input"),
                            )
                            OutlinedTextField(
                                value = emailSubject,
                                onValueChange = { emailSubject = it },
                                label = { Text("Subject Line (Optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_email_subject_input"),
                            )
                            OutlinedTextField(
                                value = emailBody,
                                onValueChange = { emailBody = it },
                                label = { Text("Email Body (Optional)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_email_body_input"),
                                minLines = 2,
                                maxLines = 5,
                            )
                        }

                        else -> Unit
                    }
                }

                // Live QR Preview & Download Card (kept right below inputs for immediate feedback!)
                ToolSectionCard(
                    title = "Live QR Code Preview",
                    subtitle = if (payload.isNotBlank()) {
                        "Instant preview • Export resolution ${qrSizePx.roundToInt()}×${qrSizePx.roundToInt()} px"
                    } else {
                        "Enter details above to generate your QR code"
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(qrBgColorInt))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = qrPreviewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Generated QR code preview",
                                modifier = Modifier
                                    .size(228.dp)
                                    .testTag("qr_preview_image"),
                            )
                        } else {
                            Text(
                                text = "Enter valid details above to generate a QR code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF475569),
                            )
                        }
                    }

                    if (payload.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = payload,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    ExportActionRow(
                        enabled = qrPreviewBitmap != null && payload.isNotBlank(),
                        onCopy = {
                            ExportHelper.copyToClipboard(context, "QR Payload", payload)
                            scope.launch { snackbarHostState.showSnackbar("QR content copied.") }
                        },
                        onDownload = {
                            val res = qrSizePx.roundToInt()
                            pendingDownloadResolutionPx = res
                            savePngLauncher.launch("toolboxhub_${tool.id.routeId}_${res}px.png")
                        },
                        onShare = {
                            if (payload.isBlank()) return@ExportActionRow
                            scope.launch {
                                val res = qrSizePx.roundToInt()
                                QrCodeGenerator.generateBitmap(
                                    content = payload,
                                    sizePx = res,
                                    foregroundColor = qrFgColorInt,
                                    backgroundColor = qrBgColorInt,
                                ).onSuccess { bmp ->
                                    val bytes = QrCodeGenerator.bitmapToPngBytesAsync(bmp)
                                    bmp.recycle()
                                    ExportHelper.shareBytes(
                                        context = context,
                                        bytes = bytes,
                                        fileName = "toolboxhub_${tool.id.routeId}_${res}px.png",
                                        mimeType = "image/png",
                                    ).onFailure { err ->
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to share QR code.")
                                    }
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to render QR code.")
                                }
                            }
                        },
                        downloadLabel = "Download PNG",
                        accentColor = tool.category.accentColor,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingDownloadResolutionPx = QrCodeGenerator.MAX_RESOLUTION_PX
                                savePngLauncher.launch("toolboxhub_${tool.id.routeId}_2048px_hd.png")
                            },
                            enabled = qrPreviewBitmap != null && payload.isNotBlank(),
                            border = BorderStroke(1.dp, tool.category.accentColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("qr_download_high_res_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = null,
                                tint = tool.category.accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "HD (2048px)",
                                color = tool.category.accentColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            OutlinedButton(
                                onClick = {
                                    if (payload.isBlank()) return@OutlinedButton
                                    scope.launch {
                                        val res = qrSizePx.roundToInt()
                                        QrCodeGenerator.generateBitmap(
                                            content = payload,
                                            sizePx = res,
                                            foregroundColor = qrFgColorInt,
                                            backgroundColor = qrBgColorInt,
                                        ).onSuccess { bmp ->
                                            val bytes = QrCodeGenerator.bitmapToPngBytesAsync(bmp)
                                            bmp.recycle()
                                            ImageProcessor.saveToGalleryIfSupported(
                                                context = context,
                                                bytes = bytes,
                                                fileName = "toolboxhub_${tool.id.routeId}_${res}px.png",
                                                mimeType = "image/png",
                                            ).onSuccess { msg ->
                                                snackbarHostState.showSnackbar(msg)
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Save failed.")
                                            }
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to render QR code.")
                                        }
                                    }
                                },
                                enabled = qrPreviewBitmap != null && payload.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("qr_save_photos_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Save Photos",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Foreground Color, Background Color, Hex Inputs & Resolution Controls
                QrAppearanceCard(
                    fgColorInt = qrFgColorInt,
                    bgColorInt = qrBgColorInt,
                    qrSizePx = qrSizePx,
                    onFgColorChange = { qrFgColorInt = it },
                    onBgColorChange = { qrBgColorInt = it },
                    onSizePxChange = { qrSizePx = it },
                )
            }
        }
    }
}
