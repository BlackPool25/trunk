package dev.shreyas.storageauditor.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences

@Composable
fun SettingsRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    var folder by remember { mutableStateOf(prefs.defaultOutputFolder) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    SettingsScreen(
        defaultOutputFolder = folder,
        versionName = version,
        onBack = onBack,
        onSelectFolder = { selected ->
            prefs.defaultOutputFolder = selected
            folder = selected
        },
    )
}

@Composable
fun SettingsScreen(
    defaultOutputFolder: String,
    versionName: String,
    onBack: () -> Unit,
    onSelectFolder: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 2.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = scheme.onBackground)
                }
                Text("Settings", style = typography.headlineMedium, color = scheme.onBackground)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "output_folder") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Default output folder", style = typography.titleLarge, color = scheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Archives and compressed files will be saved in this folder by default. The setting is saved now and used when archiving and compression arrive in the next release.",
                                style = typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Internal storage / ${defaultOutputFolder}/",
                                style = typography.bodySmall,
                                color = scheme.primary,
                            )
                        }
                    }
                }
                item(key = "options_header") {
                    Text(
                        "Choose a folder",
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
                    )
                }
                item(key = "options") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).selectableGroup()) {
                        AppPreferences.OUTPUT_FOLDER_OPTIONS.forEach { option ->
                            val selected = option == defaultOutputFolder
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelectFolder(option) })
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(option, style = typography.bodyLarge, color = scheme.onSurface)
                                    Text(
                                        "in Internal storage",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "about") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("About Trunk", style = typography.titleMedium, color = scheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Version ${versionName.ifEmpty { "0.3.0" }}. Trunk has no internet permission and never sends your data anywhere. Scans read file names, sizes and dates only.",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
