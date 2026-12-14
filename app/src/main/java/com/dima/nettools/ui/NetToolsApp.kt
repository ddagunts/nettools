package com.dima.nettools.ui

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dima.nettools.R
import com.dima.nettools.core.Tool
import com.dima.nettools.tools.dns.DnsScreen
import com.dima.nettools.tools.http.HttpScreen
import com.dima.nettools.tools.myip.MyIpScreen
import com.dima.nettools.tools.netinfo.NetInfoScreen
import com.dima.nettools.tools.ping.PingScreen
import com.dima.nettools.tools.port.PortScreen
import com.dima.nettools.tools.traceroute.TracerouteScreen
import com.dima.nettools.tools.whois.WhoisScreen
import com.dima.nettools.ui.common.LocalToolLauncher
import com.dima.nettools.ui.common.ToolLauncher
import com.dima.nettools.ui.screens.FavoritesScreen
import com.dima.nettools.ui.screens.HistoryDetailScreen
import com.dima.nettools.ui.screens.HistoryScreen
import com.dima.nettools.ui.screens.SettingsScreen
import com.dima.nettools.ui.screens.ToolsHomeScreen

sealed class TopDest(val route: String, @param:StringRes val label: Int, val icon: ImageVector) {
    data object Tools : TopDest("tools", R.string.tab_tools, Icons.Outlined.Build)
    data object History : TopDest("history", R.string.tab_history, Icons.Outlined.History)
    data object Favorites : TopDest("favorites", R.string.tab_favorites, Icons.Outlined.Star)
    data object Settings : TopDest("settings", R.string.tab_settings, Icons.Outlined.Settings)
}

private val topDestinations = listOf(TopDest.Tools, TopDest.History, TopDest.Favorites, TopDest.Settings)

@Composable
fun NetToolsApp() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()

    // Lets any output view open another tool on an address it shows (tap an IP → ping it).
    val launcher = remember(nav) {
        ToolLauncher { tool, prefill -> nav.navigate(tool.destination(autorun = true, prefill = prefill)) }
    }

    CompositionLocalProvider(LocalToolLauncher provides launcher) {
        Scaffold(
            // Each screen draws its own top bar (and status-bar inset); this Scaffold only owns the bottom bar.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    topDestinations.forEach { dest ->
                        val selected = backStack?.destination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(dest.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.label)) },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = TopDest.Tools.route,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
                // No motion between screens: each one appears at once.
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                composable(TopDest.Tools.route) {
                    ToolsHomeScreen(
                        onPick = { nav.navigate(it.destination()) },
                        onOpenRecent = { tool, id -> nav.navigate(tool.destination(historyId = id)) },
                    )
                }
                composable(TopDest.History.route) {
                    HistoryScreen(onOpen = { id -> nav.navigate("history/$id") })
                }
                composable(
                    "history/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    HistoryDetailScreen(
                        id = entry.arguments?.getLong("id") ?: -1L,
                        onBack = { nav.popBackStack() },
                        onRunAgain = { tool, id, autorun -> nav.navigate(tool.destination(historyId = id, autorun = autorun)) },
                    )
                }
                composable(TopDest.Favorites.route) {
                    FavoritesScreen(
                        onOpen = { tool, id, autorun -> nav.navigate(tool.destination(favoriteId = id, autorun = autorun)) },
                    )
                }
                composable(TopDest.Settings.route) { SettingsScreen() }

                Tool.entries.forEach { tool ->
                    composable(
                        tool.routePattern,
                        arguments = listOf(
                            navArgument(Tool.ARG_FAV) { type = NavType.LongType; defaultValue = -1L },
                            navArgument(Tool.ARG_HIST) { type = NavType.LongType; defaultValue = -1L },
                            navArgument(Tool.ARG_AUTORUN) { type = NavType.BoolType; defaultValue = false },
                            navArgument(Tool.ARG_PREFILL) { type = NavType.StringType; nullable = true; defaultValue = null },
                        ),
                    ) {
                        ToolScreen(tool, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolScreen(tool: Tool, onBack: () -> Unit) = when (tool) {
    Tool.Ping -> PingScreen(onBack)
    Tool.Traceroute -> TracerouteScreen(onBack)
    Tool.Dns -> DnsScreen(onBack)
    Tool.Whois -> WhoisScreen(onBack)
    Tool.Http -> HttpScreen(onBack)
    Tool.Port -> PortScreen(onBack)
    Tool.MyIp -> MyIpScreen(onBack)
    Tool.NetInfo -> NetInfoScreen(onBack)
}
