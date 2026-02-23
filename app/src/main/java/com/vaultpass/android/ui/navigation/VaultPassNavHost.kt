package com.vaultpass.android.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.navigation
import androidx.navigation.toRoute
import com.vaultpass.android.ui.auth.SetupScreen
import com.vaultpass.android.ui.auth.UnlockScreen
import com.vaultpass.android.ui.generator.GeneratorScreen
import com.vaultpass.android.ui.settings.SettingsScreen
import com.vaultpass.android.ui.vault.VaultAddScreen
import com.vaultpass.android.ui.vault.VaultDetailScreen
import com.vaultpass.android.ui.vault.VaultListScreen

private data class BottomNavItem<T : Any>(
    val route: T,
    val label: String,
    val icon: ImageVector,
)

private val bottomNavItems = listOf(
    BottomNavItem(VaultListRoute, "Vault", Icons.Default.Key),
    BottomNavItem(GeneratorRoute, "Generator", Icons.Default.Password),
    BottomNavItem(SettingsRoute, "Settings", Icons.Default.Settings),
)

@Composable
fun VaultPassNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    appLifecycleObserver: AppLifecycleObserver? = null,
) {
    // Register lifecycle observer for session lock detection
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(appLifecycleObserver) {
        appLifecycleObserver?.let {
            lifecycleOwner.lifecycle.addObserver(it)
        }
    }

    // Auto-redirect to auth when session is locked after background timeout
    LaunchedEffect(appLifecycleObserver?.isSessionLocked()) {
        if (appLifecycleObserver?.isSessionLocked() == true) {
            navController.navigate(AuthGraph) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AuthGraph,
        modifier = modifier,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(300),
            )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(200))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(300),
            )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(200))
        },
    ) {
        // --- Auth Graph ---
        navigation<AuthGraph>(startDestination = UnlockRoute) {
            composable<UnlockRoute> {
                UnlockScreen(
                    onUnlocked = {
                        navController.navigate(MainGraph) {
                            popUpTo(AuthGraph) { inclusive = true }
                        }
                    },
                    onFirstLaunch = {
                        navController.navigate(SetupRoute)
                    },
                )
            }
            composable<SetupRoute> {
                SetupScreen(
                    onSetupComplete = {
                        navController.navigate(MainGraph) {
                            popUpTo(AuthGraph) { inclusive = true }
                        }
                    },
                )
            }
        }

        // --- Main Graph (tab destinations with bottom nav) ---
        navigation<MainGraph>(startDestination = VaultListRoute) {
            composable<VaultListRoute>(
                deepLinks = listOf(
                    navDeepLink { uriPattern = "vaultpass://vault" },
                ),
                enterTransition = { fadeIn(animationSpec = tween(200)) },
                exitTransition = { fadeOut(animationSpec = tween(200)) },
                popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                popExitTransition = { fadeOut(animationSpec = tween(200)) },
            ) {
                MainScaffold(navController = navController) {
                    VaultListScreen(
                        onAddEntry = {
                            navController.navigate(VaultAddRoute)
                        },
                        onEntryClick = { entryId ->
                            navController.navigate(VaultDetailRoute(entryId))
                        },
                        onNavigateToSettings = {
                            navController.navigate(SettingsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            }

            composable<GeneratorRoute>(
                enterTransition = { fadeIn(animationSpec = tween(200)) },
                exitTransition = { fadeOut(animationSpec = tween(200)) },
                popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                popExitTransition = { fadeOut(animationSpec = tween(200)) },
            ) {
                MainScaffold(navController = navController) {
                    GeneratorScreen(
                        onNavigateBack = {
                            navController.popBackStack()
                        },
                    )
                }
            }

            composable<SettingsRoute>(
                enterTransition = { fadeIn(animationSpec = tween(200)) },
                exitTransition = { fadeOut(animationSpec = tween(200)) },
                popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                popExitTransition = { fadeOut(animationSpec = tween(200)) },
            ) {
                MainScaffold(navController = navController) {
                    SettingsScreen(
                        onLock = {
                            navController.navigate(AuthGraph) {
                                popUpTo(MainGraph) { inclusive = true }
                            }
                        },
                        onNavigateBack = {
                            navController.popBackStack()
                        },
                    )
                }
            }

            // --- Detail destinations (no bottom nav) ---
            composable<VaultDetailRoute>(
                deepLinks = listOf(
                    navDeepLink { uriPattern = "vaultpass://vault/{entryId}" },
                ),
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<VaultDetailRoute>()
                VaultDetailScreen(
                    entryId = route.entryId,
                    onNavigateBack = { navController.popBackStack() },
                    onEditEntry = { entryId ->
                        navController.navigate(VaultEditRoute(entryId))
                    },
                )
            }

            composable<VaultAddRoute> {
                VaultAddScreen(
                    onSaved = { navController.popBackStack() },
                    onNavigateToGenerator = {
                        navController.navigate(GeneratorRoute)
                    },
                )
            }

            composable<VaultEditRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<VaultEditRoute>()
                VaultAddScreen(
                    onSaved = { navController.popBackStack() },
                    onNavigateToGenerator = {
                        navController.navigate(GeneratorRoute)
                    },
                )
            }
        }
    }
}

/**
 * Wraps content with a bottom navigation bar for the main tab destinations.
 * Supports state preservation when switching between tabs.
 */
@Composable
private fun MainScaffold(
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                bottomNavItems.forEach { item ->
                    val selected = currentDestination?.hasRoute(item.route::class) == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            content()
        }
    }
}
