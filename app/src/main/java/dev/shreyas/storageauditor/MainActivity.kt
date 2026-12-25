package dev.shreyas.storageauditor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.ui.AppRoot
import dev.shreyas.storageauditor.ui.theme.StorageAuditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { AppPreferences(applicationContext) }
            val changes by AppPreferences.changes.collectAsStateWithLifecycle()
            val mode = remember(changes) { prefs.themeMode }
            val dynamicColors = remember(changes) { prefs.useDynamicColors }
            val dark = when (mode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            StorageAuditorTheme(darkTheme = dark, dynamicColors = dynamicColors) {
                AppRoot()
            }
        }
    }
}
