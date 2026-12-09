package com.example.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.InfoPage
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import com.example.ui.components.GlobalSearchDropdownOverlay
import com.example.ui.components.GlobalSearchHeader
import com.example.ui.components.LocalNavigateHome
import com.example.ui.home.CategoryScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.InfoScreen
import com.example.ui.tools.AiToolScreen
import com.example.ui.tools.ApiKeyToolScreen
import com.example.ui.tools.CalculatorToolScreen
import com.example.ui.tools.DeveloperToolScreen
import com.example.ui.tools.DomainToolScreen
import com.example.ui.tools.ImageToolScreen
import com.example.ui.tools.PdfToolScreen
import com.example.ui.tools.QrToolScreen
import com.example.ui.tools.TextToolScreen
import com.example.viewmodel.ToolBoxViewModel

object Routes {
    const val HOME = "home"
    const val CATEGORY = "category/{categoryId}"
    const val TOOL = "tool/{toolId}"
    const val INFO = "info/{pageId}"

    fun category(category: ToolCategory) = "category/${category.id}"
    fun tool(toolId: ToolId) = "tool/${toolId.routeId}"
    fun info(page: InfoPage) = "info/${page.routeId}"
}

@Composable
fun ToolBoxNavHost(
    viewModel: ToolBoxViewModel,
    isDarkTheme: Boolean,
    onSignOut: () -> Unit = {},
) {
    val navController = rememberNavController()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val recentTools by viewModel.recentTools.collectAsStateWithLifecycle()
    val savedResultsState by viewModel.savedResultsState.collectAsStateWithLifecycle()
    var isSearchOverlayVisible by rememberSaveable { mutableStateOf(false) }

    val navigateHome: () -> Unit = {
        isSearchOverlayVisible = false
        viewModel.updateSearchQuery("")
        navController.navigate(Routes.HOME) {
            popUpTo(Routes.HOME) { inclusive = true }
            launchSingleTop = true
        }
    }

    CompositionLocalProvider(LocalNavigateHome provides navigateHome) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        GlobalSearchHeader(
            query = searchQuery,
            isExpanded = isSearchOverlayVisible,
            isDarkTheme = isDarkTheme,
            userDisplayName = viewModel.userDisplayName,
            onQueryChange = viewModel::updateSearchQuery,
            onExpandedChange = { isSearchOverlayVisible = it },
            onLogoClick = navigateHome,
            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
            onSignOut = onSignOut,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(modifier = Modifier.weight(1f)) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        searchQuery = searchQuery,
                        recentTools = recentTools,
                        savedResultsState = savedResultsState,
                        isDarkTheme = isDarkTheme,
                        onSearchChange = viewModel::updateSearchQuery,
                        onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                        onOpenCategory = { cat ->
                            isSearchOverlayVisible = false
                            navController.navigate(Routes.category(cat))
                        },
                        onOpenTool = { id ->
                            isSearchOverlayVisible = false
                            viewModel.recordToolOpened(id)
                            navController.navigate(Routes.tool(id))
                        },
                        onOpenInfo = { page ->
                            isSearchOverlayVisible = false
                            navController.navigate(Routes.info(page))
                        },
                        onToggleSavedResultPin = viewModel::toggleSavedResultPin,
                        onDeleteSavedResult = viewModel::deleteSavedResult,
                    )
                }

                composable(
                    route = Routes.CATEGORY,
                    arguments = listOf(navArgument("categoryId") { type = NavType.StringType }),
                ) { entry ->
                    val catId = entry.arguments?.getString("categoryId").orEmpty()
                    val category = ToolCategory.fromId(catId) ?: ToolCategory.IMAGE
                    CategoryScreen(
                        category = category,
                        isDarkTheme = isDarkTheme,
                        isAiBackendConnected = true,
                        onBack = { navController.popBackStack() },
                        onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                        onSelectCategory = { nextCat ->
                            if (nextCat != category) {
                                navController.navigate(Routes.category(nextCat)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        onOpenTool = { id ->
                            isSearchOverlayVisible = false
                            viewModel.recordToolOpened(id)
                            navController.navigate(Routes.tool(id))
                        },
                    )
                }

                composable(
                    route = Routes.TOOL,
                    arguments = listOf(navArgument("toolId") { type = NavType.StringType }),
                ) { entry ->
                    val routeId = entry.arguments?.getString("toolId").orEmpty()
                    val tool = ToolRegistry.findByRouteId(routeId) ?: ToolRegistry.findById(ToolId.WORD_COUNTER)
                    val toolId = tool.id

                    when (tool.category) {
                        ToolCategory.IMAGE -> ImageToolScreen(
                            toolId = toolId,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                            onSelectTool = { nextToolId ->
                                viewModel.recordToolOpened(nextToolId)
                                navController.navigate(Routes.tool(nextToolId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )

                        ToolCategory.PDF -> PdfToolScreen(
                            toolId = toolId,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                            onSelectTool = { nextToolId ->
                                viewModel.recordToolOpened(nextToolId)
                                navController.navigate(Routes.tool(nextToolId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )

                        ToolCategory.TEXT -> TextToolScreen(
                            toolId = toolId,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                        )

                        ToolCategory.CALCULATOR -> CalculatorToolScreen(
                            toolId = toolId,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                        )

                        ToolCategory.QR_CODE -> QrToolScreen(
                            toolId = toolId,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                            onSelectTool = { nextToolId ->
                                viewModel.recordToolOpened(nextToolId)
                                navController.navigate(Routes.tool(nextToolId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )

                        ToolCategory.DEVELOPER -> {
                            when (toolId) {
                                ToolId.FREE_DOMAIN_FINDER -> DomainToolScreen(
                                    isDarkTheme = isDarkTheme,
                                    onBack = { navController.popBackStack() },
                                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                                )

                                ToolId.API_KEY_GENERATOR -> ApiKeyToolScreen(
                                    isDarkTheme = isDarkTheme,
                                    onBack = { navController.popBackStack() },
                                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                                )

                                else -> DeveloperToolScreen(
                                    toolId = toolId,
                                    isDarkTheme = isDarkTheme,
                                    onBack = { navController.popBackStack() },
                                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                                    onSelectTool = { nextToolId ->
                                        viewModel.recordToolOpened(nextToolId)
                                        navController.navigate(Routes.tool(nextToolId)) {
                                            popUpTo(Routes.HOME) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }

                        ToolCategory.AI -> AiToolScreen(
                            toolId = toolId,
                            viewModel = viewModel,
                            isDarkTheme = isDarkTheme,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                            onSelectTool = { nextToolId ->
                                viewModel.recordToolOpened(nextToolId)
                                navController.navigate(Routes.tool(nextToolId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }

                composable(
                    route = Routes.INFO,
                    arguments = listOf(navArgument("pageId") { type = NavType.StringType }),
                ) { entry ->
                    val pageId = entry.arguments?.getString("pageId").orEmpty()
                    InfoScreen(
                        page = InfoPage.fromRouteId(pageId),
                        isDarkTheme = isDarkTheme,
                        onBack = { navController.popBackStack() },
                        onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                    )
                }
            }

            GlobalSearchDropdownOverlay(
                query = searchQuery,
                isVisible = isSearchOverlayVisible,
                onDismiss = { isSearchOverlayVisible = false },
                onResetQuery = { viewModel.updateSearchQuery("") },
                onSelectCategory = { category ->
                    isSearchOverlayVisible = false
                    viewModel.updateSearchQuery("")
                    navController.navigate(Routes.category(category)) {
                        launchSingleTop = true
                    }
                },
                onSelectTool = { toolId ->
                    isSearchOverlayVisible = false
                    viewModel.updateSearchQuery("")
                    viewModel.recordToolOpened(toolId)
                    navController.navigate(Routes.tool(toolId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
    }
}
