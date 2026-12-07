package com.example.ui.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.net.URI

@Composable
fun AiBackendConfigCard(
    savedEndpoint: String,
    accentColor: Color,
    expandedByDefault: Boolean = false,
    onSaveEndpoint: (String) -> Result<String>,
    onDisconnect: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val isConnected = savedEndpoint.isNotBlank()
    val hostLabel = remember(savedEndpoint) {
        runCatching { URI(savedEndpoint).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: savedEndpoint
    }

    var isExpanded by rememberSaveable { mutableStateOf(expandedByDefault) }
    var showContract by rememberSaveable { mutableStateOf(false) }
    var urlDraft by remember(savedEndpoint) { mutableStateOf(savedEndpoint) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(expandedByDefault) {
        if (expandedByDefault) isExpanded = true
    }

    ToolSectionCard(
        title = "Optional Secure Backend API",
        subtitle = if (isConnected) {
            "Connected to $hostLabel (HTTPS)"
        } else {
            "Not connected • API keys stay on your server, never in this app"
        },
        trailing = {
            TextButton(
                onClick = { isExpanded = !isExpanded },
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("ai_backend_toggle_button"),
            ) {
                Text(if (isExpanded) "Hide" else if (isConnected) "Manage" else "Configure")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse backend settings" else "Expand backend settings",
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) SuccessGreen else WarningAmber),
            )
            Text(
                text = if (isConnected) {
                    "Live HTTPS backend configured • Zero client-side API keys"
                } else {
                    "No AI model connected • Local non-AI tools remain free & unlimited"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Point to your own HTTPS backend proxy that authenticates with your AI model provider server-side. Never put provider API keys in client apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = {
                        urlDraft = it
                        validationError = null
                    },
                    label = { Text("HTTPS Backend Endpoint URL") },
                    placeholder = { Text("https://api.yourdomain.com/v1/ai-generate") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "HTTPS endpoint",
                            tint = accentColor,
                        )
                    },
                    singleLine = true,
                    isError = validationError != null,
                    supportingText = validationError?.let { err ->
                        { Text(err, color = ErrorRed) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_backend_url_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            onSaveEndpoint(urlDraft)
                                .onSuccess { saved ->
                                    validationError = null
                                    if (saved.isBlank()) {
                                        onFeedback("AI backend disconnected.")
                                    } else {
                                        isExpanded = false
                                        onFeedback("Secure HTTPS AI backend saved.")
                                    }
                                }
                                .onFailure { err ->
                                    validationError = err.message ?: "Enter a valid HTTPS URL."
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_backend_save_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Save Endpoint", fontWeight = FontWeight.SemiBold)
                    }

                    if (isConnected) {
                        OutlinedButton(
                            onClick = {
                                urlDraft = ""
                                validationError = null
                                onDisconnect()
                                onFeedback("AI backend disconnected.")
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_backend_disconnect_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LinkOff,
                                contentDescription = "Disconnect AI backend",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect")
                        }
                    }
                }

                TextButton(
                    onClick = { showContract = !showContract },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ai_contract_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (showContract) "Hide Backend JSON Contract" else "View Backend JSON Contract")
                }

                AnimatedVisibility(visible = showContract) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "POST Request JSON (sent over HTTPS, no API keys):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = """{
  "tool": "text_rewriter | email_writer | paragraph_generator | text_summarizer | grammar_checker | social_caption_generator",
  "input": "User prompt or source text",
  "toneOrStyle": "Professional",
  "language": "English",
  "length": "Medium"
}""",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Expected Response JSON (HTTP 200):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = """{
  "output": "Generated response from your server-side AI model",
  "model": "optional-model-name"
}""",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
