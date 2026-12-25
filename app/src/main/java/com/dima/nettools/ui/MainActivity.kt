package com.dima.nettools.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.settings.AppSettings
import com.dima.nettools.settings.ThemeMode
import com.dima.nettools.ui.theme.NetToolsTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Read the saved theme before the first frame so dark-mode users don't get a flash of
        // the light theme while DataStore loads. One tiny file read, once per launch.
        val initialSettings = runCatching { runBlocking { AppContainer.settings.state.first() } }
            .getOrDefault(AppSettings())
        setContent {
            val settings by AppContainer.settings.state.collectAsStateWithLifecycle(initialValue = initialSettings)
            val dark = when (settings.themeMode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.System -> isSystemInDarkTheme()
            }
            // System bar icons follow the app's theme, not the system's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            NetToolsTheme(darkTheme = dark, dynamicColor = settings.dynamicColor) {
                NetToolsApp()
            }
        }
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
