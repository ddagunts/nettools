package com.dima.nettools.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dima.nettools.tools.dns.DnsScreen
import com.dima.nettools.tools.http.HttpScreen
import com.dima.nettools.tools.myip.MyIpScreen
import com.dima.nettools.tools.netinfo.NetInfoScreen
import com.dima.nettools.tools.ping.PingScreen
import com.dima.nettools.tools.port.PortScreen
import com.dima.nettools.tools.traceroute.TracerouteScreen
import com.dima.nettools.tools.whois.WhoisScreen
import com.dima.nettools.ui.screens.FavoritesScreen
import com.dima.nettools.ui.screens.HistoryScreen
import com.dima.nettools.ui.screens.SettingsScreen
import com.dima.nettools.ui.screens.ToolsHomeScreen

sealed class TopDest(val route: String, val label: String, val icon: ImageVector) {
    data object Tools : TopDest("tools", "Tools", Icons.Outlined.Build)
    data object History : TopDest("history", "History", Icons.Outlined.History)
    data object Favorites : TopDest("favorites", "Favorites", Icons.Outlined.Star)
    data object Settings : TopDest("settings", "Settings", Icons.Outlined.Settings)
}

private val topDestinations = listOf(TopDest.Tools, TopDest.History, TopDest.Favorites, TopDest.Settings)

@Composable
fun NetToolsApp() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()

    Scaffold(
        bottomBar = {
            NavigationBar {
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
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = TopDest.Tools.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(TopDest.Tools.route) {
                ToolsHomeScreen(onPick = { nav.navigate(it) })
            }
            composable(TopDest.History.route) { HistoryScreen(onOpen = { nav.navigate(it) }) }
            composable(TopDest.Favorites.route) { FavoritesScreen(onOpen = { nav.navigate(it) }) }
            composable(TopDest.Settings.route) { SettingsScreen() }

            composable("tool/ping") { PingScreen(onBack = { nav.popBackStack() }) }
            composable("tool/traceroute") { TracerouteScreen(onBack = { nav.popBackStack() }) }
            composable("tool/dns") { DnsScreen(onBack = { nav.popBackStack() }) }
            composable("tool/whois") { WhoisScreen(onBack = { nav.popBackStack() }) }
            composable("tool/http") { HttpScreen(onBack = { nav.popBackStack() }) }
            composable("tool/port") { PortScreen(onBack = { nav.popBackStack() }) }
            composable("tool/myip") { MyIpScreen(onBack = { nav.popBackStack() }) }
            composable("tool/netinfo") { NetInfoScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
