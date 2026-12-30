package com.spidy.ai.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.spidy.ai.data.SecureStore
import com.spidy.ai.data.VoicePrefs
import com.spidy.ai.ui.chat.ChatScreen
import com.spidy.ai.ui.common.PlaceholderScreen
import com.spidy.ai.ui.home.HomeScreen
import com.spidy.ai.ui.settings.SettingsScreen
import com.spidy.ai.ui.voice.VoiceScreen

enum class SpidyDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Default.Home),
    CHAT("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    VOICE("voice", "Voice", Icons.Default.Mic),
    AUTOMATION("automation", "Automation", Icons.Default.AutoAwesome),
    CODING("coding", "Coding Lab", Icons.Default.Code),
    MEMORY("memory", "Memory", Icons.Default.Psychology),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun SpidyApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val context = LocalContext.current
    val store = remember { SecureStore(context) }
    val voicePrefs = remember { VoicePrefs(context) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                SpidyDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true
                                }
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SpidyDestination.HOME.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(SpidyDestination.HOME.route) {
                HomeScreen(
                    onMicClick = { navController.navigate(SpidyDestination.VOICE.route) }
                )
            }
            composable(SpidyDestination.CHAT.route) { ChatScreen(store) }
            composable(SpidyDestination.VOICE.route) { VoiceScreen(store, voicePrefs) }
            composable(SpidyDestination.AUTOMATION.route) {
                PlaceholderScreen("Automation", "Task automation Phase 8 mein.")
            }
            composable(SpidyDestination.CODING.route) {
                PlaceholderScreen("Coding Lab", "Coding assistant Phase 7 mein.")
            }
            composable(SpidyDestination.MEMORY.route) {
                PlaceholderScreen("Memory", "Personal memory Phase 8 mein.")
            }
            composable(SpidyDestination.SETTINGS.route) { SettingsScreen(store, voicePrefs) }
        }
    }
}
