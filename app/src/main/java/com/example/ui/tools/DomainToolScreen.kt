package com.example.ui.tools

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.DomainCandidate
import com.example.engine.DomainCheckerEngine
import com.example.engine.DomainLookupStatus
import com.example.engine.ExportHelper
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainToolScreen(
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val tool = remember { ToolRegistry.findById(ToolId.FREE_DOMAIN_FINDER) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var projectNameInput by remember { mutableStateOf("toolboxhub") }
    var showFreeSubdomains by remember { mutableStateOf(true) }
    var isCheckingAll by remember { mutableStateOf(false) }
    val statusMap = remember { mutableStateMapOf<String, DomainLookupStatus>() }

    val sanitizedSlug = remember(projectNameInput) { DomainCheckerEngine.sanitizeSlug(projectNameInput) }
    val candidates = remember(sanitizedSlug, showFreeSubdomains) {
        if (showFreeSubdomains) {
            DomainCheckerEngine.buildFreeSubdomainCandidates(sanitizedSlug)
        } else {
            DomainCheckerEngine.buildStandardTldCandidates(sanitizedSlug)
        }
    }

    fun checkCandidates(list: List<DomainCandidate>) {
        if (list.isEmpty()) return
        scope.launch {
            isCheckingAll = true
            list.forEach { statusMap[it.fullDomain] = DomainLookupStatus.Checking }
            list.map { candidate ->
                async {
                    val result = DomainCheckerEngine.checkLiveDns(candidate.fullDomain)
                    statusMap[candidate.fullDomain] = result
                }
            }.awaitAll()
            isCheckingAll = false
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
                ToolSectionCard(
                    title = "Find a Free Domain or Subdomain",
                    subtitle = "Check live DNS records and claim a free domain on open hosting providers.",
                ) {
                    OutlinedTextField(
                        value = projectNameInput,
                        onValueChange = { projectNameInput = it },
                        label = { Text("Project or Brand Name") },
                        placeholder = { Text("e.g. toolboxhub") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = tool.category.accentColor)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("domain_name_input"),
                    )

                    if (sanitizedSlug.isNotEmpty()) {
                        Text(
                            text = "URL slug: $sanitizedSlug",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = showFreeSubdomains,
                            onClick = { showFreeSubdomains = true },
                            label = { Text("Free Subdomains ($0)") },
                            modifier = Modifier.testTag("filter_free_subdomains"),
                        )
                        FilterChip(
                            selected = !showFreeSubdomains,
                            onClick = { showFreeSubdomains = false },
                            label = { Text("Standard TLDs (.com / .dev)") },
                            modifier = Modifier.testTag("filter_standard_tlds"),
                        )
                    }

                    Button(
                        onClick = { checkCandidates(candidates) },
                        enabled = candidates.isNotEmpty() && !isCheckingAll,
                        colors = ButtonDefaults.buttonColors(containerColor = tool.category.accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("check_domains_button"),
                    ) {
                        if (isCheckingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Checking Live DNS…")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Check Live DNS Availability", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (candidates.isEmpty()) {
                    ToolSectionCard(title = "Enter a Name") {
                        Text(
                            text = "Type a project name using letters, numbers, or hyphens to generate free domain options.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    ToolSectionCard(
                        title = if (showFreeSubdomains) "Free Subdomain Options" else "Standard Domain Ideas",
                        subtitle = "Live DNS checks query public A records (no API key required). Claim directly on the provider.",
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            candidates.forEach { candidate ->
                                val status = statusMap[candidate.fullDomain] ?: DomainLookupStatus.Idle
                                DomainCandidateCard(
                                    candidate = candidate,
                                    status = status,
                                    accentColor = tool.category.accentColor,
                                    onCopy = {
                                        ExportHelper.copyToClipboard(context, "Domain", candidate.fullDomain)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Copied ${candidate.fullDomain}")
                                        }
                                    },
                                    onOpenProvider = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(candidate.providerUrl))
                                            context.startActivity(intent)
                                        }.onFailure {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Open ${candidate.providerUrl} in your browser.")
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainCandidateCard(
    candidate: DomainCandidate,
    status: DomainLookupStatus,
    accentColor: Color,
    onCopy: () -> Unit,
    onOpenProvider: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("domain_card_${candidate.suffix.removePrefix(".")}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = candidate.fullDomain,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${candidate.providerName} • ${candidate.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.defaultMinSize(48.dp, 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy ${candidate.fullDomain}",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DomainStatusBadge(status = status)
                OutlinedButton(
                    onClick = onOpenProvider,
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                ) {
                    Text(
                        text = if (candidate.isFreeSubdomain) "Claim Free" else "Check Registrar",
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DomainStatusBadge(status: DomainLookupStatus) {
    when (status) {
        DomainLookupStatus.Idle -> {
            Text(
                text = "Tap Check Live DNS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DomainLookupStatus.Checking -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("Checking DNS…", style = MaterialTheme.typography.labelSmall)
            }
        }

        DomainLookupStatus.LikelyAvailable -> {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SuccessGreen.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                    Text("No DNS Found", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        DomainLookupStatus.InUse -> {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = WarningAmber.copy(alpha = 0.15f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(14.dp))
                    Text("DNS Active (In Use)", style = MaterialTheme.typography.labelSmall, color = WarningAmber, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        is DomainLookupStatus.Error -> {
            Text(
                text = status.message,
                style = MaterialTheme.typography.labelSmall,
                color = ErrorRed,
            )
        }
    }
}
