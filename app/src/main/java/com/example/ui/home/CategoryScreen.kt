package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.AiFirebaseNoticeBanner
import com.example.ui.components.CategoryPillChip
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.ToolScreenTopBar

@Composable
fun CategoryScreen(
    category: ToolCategory,
    isDarkTheme: Boolean,
    isAiBackendConnected: Boolean = false,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectCategory: (ToolCategory) -> Unit = {},
    onOpenTool: (ToolId) -> Unit,
) {
    val tools = remember(category) { ToolRegistry.toolsInCategory(category) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ToolScreenTopBar(
                title = category.title,
                subtitle = "${tools.size} tools available",
                accentColor = category.accentColor,
                isDarkTheme = isDarkTheme,
                onBack = onBack,
                onToggleTheme = onToggleTheme,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Quick switcher across all 7 dedicated category pages
                item(key = "category_switcher") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ToolCategory.entries, key = { it.id }) { cat ->
                            CategoryPillChip(
                                category = cat,
                                selected = cat == category,
                                onClick = { onSelectCategory(cat) },
                            )
                        }
                    }
                }

                item(key = "header") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = category.accentColor.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, category.accentColor.copy(alpha = 0.25f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(category.accentColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = category.title,
                                        tint = category.accentColor,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Text(
                                        text = category.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (category == ToolCategory.AI) {
                                AiFirebaseNoticeBanner(isConnected = isAiBackendConnected)
                            } else {
                                PrivacyLocalBadge()
                            }
                        }
                    }
                }

                items(tools, key = { it.id.routeId }) { tool ->
                    ToolListRowCard(
                        tool = tool,
                        onClick = { onOpenTool(tool.id) },
                    )
                }
            }
        }
    }
}
