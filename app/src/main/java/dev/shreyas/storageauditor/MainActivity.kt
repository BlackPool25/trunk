package dev.shreyas.storageauditor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.shreyas.storageauditor.ui.AppRoot
import dev.shreyas.storageauditor.ui.theme.StorageAuditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StorageAuditorTheme {
                AppRoot()
            }
        }
    }
}
