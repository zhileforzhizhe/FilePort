package com.fileport.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fileport.app.FilePortApp
import com.fileport.app.ui.theme.FilePortTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun FilePortRoot() {
    val settings by FilePortApp.settings.settingsFlow.collectAsStateWithLifecycle()
    FilePortTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
        AppNav()
    }
}

private data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val iconSelected: ImageVector,
)

private val navItems = listOf(
    NavItem("home", "首页", Icons.Outlined.Home, Icons.Filled.Home),
    NavItem("share", "共享", Icons.Outlined.FolderOpen, Icons.Filled.FolderOpen),
    NavItem("log", "日志", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    NavItem("settings", "设置", Icons.Outlined.Settings, Icons.Filled.Settings),
)

private val bottomBarRoutes = navItems.map { it.route }.toSet()

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in bottomBarRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    navItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    if (selected) item.iconSelected else item.icon,
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(200)) },
        ) {
            composable("home") { HomeScreen(onAbout = { nav.navigate("about") }) }
            composable("share") { ShareScreen() }
            composable("log") { LogScreen() }
            composable("settings") { SettingsScreen() }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
