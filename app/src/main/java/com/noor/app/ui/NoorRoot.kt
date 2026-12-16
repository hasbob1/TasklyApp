package com.noor.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.noor.app.AppContainer

private enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "الصلاة", Icons.Filled.AccessTime),
    ADHKAR("adhkar", "الأذكار", Icons.Filled.MenuBook),
    ASSISTANT("assistant", "المساعد", Icons.Filled.AutoAwesome),
    SETTINGS("settings", "الإعدادات", Icons.Filled.Settings)
}

@Composable
fun NoorRoot(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    fun open(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) { container.uiActions.collect { open(it) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = { open(destination.route) },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController,
            startDestination = Destination.HOME.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).statusBarsPadding()
        ) {
            composable(Destination.HOME.route) { HomeScreen(container) }
            composable(Destination.ADHKAR.route) { AdhkarScreen(container) }
            composable(Destination.ASSISTANT.route) { AssistantScreen(container) }
            composable(Destination.SETTINGS.route) { SettingsScreen(container) }
        }
    }
}
