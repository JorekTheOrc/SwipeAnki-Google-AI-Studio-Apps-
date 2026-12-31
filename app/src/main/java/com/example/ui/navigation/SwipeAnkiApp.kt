package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.local.StudyFilter
import com.example.data.local.StudyFocus
import com.example.di.AppContainer
import com.example.ui.screens.decks.DeckDetailScreen
import com.example.ui.screens.decks.DeckDetailViewModel
import com.example.ui.screens.decks.DecksScreen
import com.example.ui.screens.decks.DecksViewModel
import com.example.ui.screens.decks.ExcludedCardsScreen
import com.example.ui.screens.decks.ExcludedCardsViewModel
import com.example.ui.screens.generator.GeneratorImportScreen
import com.example.ui.screens.generator.GeneratorViewModel
import com.example.ui.screens.stats.ShopScreen
import com.example.ui.screens.stats.ShopViewModel
import com.example.ui.screens.stats.StatsSettingsScreen
import com.example.ui.screens.stats.StatsViewModel
import com.example.ui.screens.study.StudyScreen
import com.example.ui.screens.study.StudyViewModel
import com.example.ui.theme.ShadcnTheme
import kotlinx.serialization.Serializable

@Serializable
object DecksRoute

@Serializable
data class DeckDetailRoute(val deckId: Long)

@Serializable
object ExcludedCardsRoute

@Serializable
object ShopRoute

@Serializable
data class GeneratorRoute(val deckId: Long = -1L)

@Serializable
object StatsRoute

@Serializable
data class StudyRoute(
    val deckId: Long,
    val tagFilter: String = "",
    val studyFilter: String = StudyFilter.MIXED.name,
    val practiceAll: Boolean = false,
    val focusFilter: String = StudyFocus.DEFAULT.name
)

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector,
    val testTag: String
)

@Composable
fun SwipeAnkiApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val colors = ShadcnTheme.colors

    val showChrome = currentDestination?.hasRoute<StudyRoute>() != true &&
        currentDestination?.hasRoute<DeckDetailRoute>() != true &&
        currentDestination?.hasRoute<ExcludedCardsRoute>() != true &&
        currentDestination?.hasRoute<ShopRoute>() != true

    val destinations = listOf(
        TopLevelDestination(
            route = DecksRoute,
            labelRes = R.string.nav_decks,
            iconSelected = Icons.Filled.Style,
            iconUnselected = Icons.Outlined.Style,
            testTag = "nav_decks"
        ),
        TopLevelDestination(
            route = GeneratorRoute(),
            labelRes = R.string.nav_generator,
            iconSelected = Icons.Filled.AutoAwesome,
            iconUnselected = Icons.Outlined.AutoAwesome,
            testTag = "nav_generator"
        ),
        TopLevelDestination(
            route = StatsRoute,
            labelRes = R.string.nav_stats,
            iconSelected = Icons.Filled.BarChart,
            iconUnselected = Icons.Outlined.BarChart,
            testTag = "nav_stats"
        )
    )

    fun isSelected(dest: TopLevelDestination): Boolean = when (dest.route) {
        is DecksRoute -> currentDestination?.hasRoute<DecksRoute>() == true
        is GeneratorRoute -> currentDestination?.hasRoute<GeneratorRoute>() == true
        is StatsRoute -> currentDestination?.hasRoute<StatsRoute>() == true
        else -> false
    }

    fun navigateTopLevel(dest: TopLevelDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail && showChrome) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = colors.background,
                    contentColor = colors.foreground,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    destinations.forEach { dest ->
                        val selected = isSelected(dest)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                    contentDescription = stringResource(dest.labelRes),
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.primaryForeground,
                                selectedTextColor = colors.foreground,
                                indicatorColor = colors.primary,
                                unselectedIconColor = colors.mutedForeground,
                                unselectedTextColor = colors.mutedForeground
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = colors.border
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    SwipeAnkiNavHost(
                        navController = navController,
                        container = container
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = colors.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showChrome) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.background)
                        ) {
                            HorizontalDivider(thickness = 1.dp, color = colors.border)
                            NavigationBar(
                                containerColor = colors.background,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets(0.dp),
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                destinations.forEach { dest ->
                                    val selected = isSelected(dest)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.primaryForeground,
                                            selectedTextColor = colors.foreground,
                                            indicatorColor = colors.primary,
                                            unselectedIconColor = colors.mutedForeground,
                                            unselectedTextColor = colors.mutedForeground
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                SwipeAnkiNavHost(
                    navController = navController,
                    container = container,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun SwipeAnkiNavHost(
    navController: NavHostController,
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = DecksRoute,
        modifier = modifier
    ) {
        composable<DecksRoute> {
            val vm: DecksViewModel = viewModel(
                factory = DecksViewModel.Factory(container.repository)
            )
            DecksScreen(
                viewModel = vm,
                onStartStudy = { deckId, tagFilter, studyFilter, practiceAll ->
                    navController.navigate(
                        StudyRoute(
                            deckId = deckId,
                            tagFilter = tagFilter.orEmpty(),
                            studyFilter = studyFilter.name,
                            practiceAll = practiceAll
                        )
                    )
                },
                onOpenDeckDetail = { deckId ->
                    navController.navigate(DeckDetailRoute(deckId = deckId))
                },
                onOpenExcludedCards = {
                    navController.navigate(ExcludedCardsRoute)
                },
                onOpenSettings = {
                    navController.navigate(StatsRoute) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenShop = {
                    navController.navigate(ShopRoute) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<ShopRoute> {
            val vm: ShopViewModel = viewModel(
                factory = ShopViewModel.Factory(container.repository)
            )
            ShopScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<DeckDetailRoute> { entry ->
            val route = entry.toRoute<DeckDetailRoute>()
            val vm: DeckDetailViewModel = viewModel(
                factory = DeckDetailViewModel.Factory(container.repository, route.deckId)
            )
            DeckDetailScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onStartFocusStudy = { deckId, filter, focus ->
                    navController.navigate(
                        StudyRoute(
                            deckId = deckId,
                            studyFilter = filter.name,
                            practiceAll = true,
                            focusFilter = focus.name
                        )
                    )
                }
            )
        }

        composable<ExcludedCardsRoute> {
            val vm: ExcludedCardsViewModel = viewModel(
                factory = ExcludedCardsViewModel.Factory(container.repository)
            )
            ExcludedCardsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<GeneratorRoute> { entry ->
            val route = entry.toRoute<GeneratorRoute>()
            val initialDeckId = route.deckId.takeIf { it > 0L }
            val vm: GeneratorViewModel = viewModel(
                factory = GeneratorViewModel.Factory(container.repository, initialDeckId)
            )
            GeneratorImportScreen(
                viewModel = vm,
                preselectedDeckId = initialDeckId
            )
        }

        composable<StatsRoute> {
            val vm: StatsViewModel = viewModel(
                factory = StatsViewModel.Factory(container.repository)
            )
            StatsSettingsScreen(viewModel = vm)
        }

        composable<StudyRoute> { entry ->
            val route = entry.toRoute<StudyRoute>()
            val vm: StudyViewModel = viewModel(
                factory = StudyViewModel.Factory(
                    repository = container.repository,
                    appContext = container.appContext,
                    deckId = route.deckId,
                    tagFilter = route.tagFilter.ifBlank { null },
                    studyFilter = StudyFilter.fromKey(route.studyFilter),
                    practiceAll = route.practiceAll,
                    focusFilter = StudyFocus.fromKey(route.focusFilter)
                )
            )
            StudyScreen(
                viewModel = vm,
                onExit = { navController.popBackStack() }
            )
        }
    }
}
