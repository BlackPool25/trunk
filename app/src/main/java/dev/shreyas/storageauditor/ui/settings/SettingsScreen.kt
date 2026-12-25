package dev.shreyas.storageauditor.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.ui.clean.ScreenHeader
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx

@Composable
fun SettingsRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val changes by AppPreferences.changes.collectAsStateWithLifecycle()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    SettingsScreen(
        defaultOutputFolder = remember(changes) { prefs.defaultOutputFolder },
        retentionDays = remember(changes) { prefs.retentionDays },
        autoPurge = remember(changes) { prefs.autoPurgeExpired },
        recentGuardDays = remember(changes) { prefs.recentGuardDays },
        themeMode = remember(changes) { prefs.themeMode },
        dynamicColors = remember(changes) { prefs.useDynamicColors },
        soundFeedback = remember(changes) { prefs.soundFeedback },
        protectedFolders = remember(changes) { prefs.protectedFolders.sorted() },
        versionName = version,
        onBack = onBack,
        onSelectFolder = { prefs.defaultOutputFolder = it },
        onRetention = { prefs.retentionDays = it },
        onAutoPurge = { prefs.autoPurgeExpired = it },
        onRecentGuard = { prefs.recentGuardDays = it },
        onThemeMode = { prefs.themeMode = it },
        onDynamicColors = { prefs.useDynamicColors = it },
        onSound = { enabled ->
            prefs.soundFeedback = enabled
            if (enabled) SoundFx.play(context, Sfx.CONFIRM)
        },
        onUnprotect = { prefs.unprotectFolder(it) },
    )
}

@Composable
fun SettingsScreen(
    defaultOutputFolder: String,
    retentionDays: Int,
    autoPurge: Boolean,
    recentGuardDays: Int,
    themeMode: Int,
    dynamicColors: Boolean,
    soundFeedback: Boolean,
    protectedFolders: List<String>,
    versionName: String,
    onBack: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onRetention: (Int) -> Unit,
    onAutoPurge: (Boolean) -> Unit,
    onRecentGuard: (Int) -> Unit,
    onThemeMode: (Int) -> Unit,
    onDynamicColors: (Boolean) -> Unit,
    onSound: (Boolean) -> Unit,
    onUnprotect: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.statusBarsPadding()) {
            ScreenHeader(title = "Settings", onBack = onBack)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().displayCutoutPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        ) {
            item(key = "storage_title") { SettingsSection("Storage") }
            item(key = "output_folder") {
                SettingsCard(
                    title = "Default output folder",
                    caption = "Archives and compressed copies are saved here. Internal storage / $defaultOutputFolder/",
                ) {
                    Column(Modifier.fillMaxWidth().selectableGroup()) {
                        AppPreferences.OUTPUT_FOLDER_OPTIONS.forEach { option ->
                            val selected = option == defaultOutputFolder
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelectFolder(option) })
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(option, style = typography.bodyLarge, color = scheme.onSurface)
                                    Text("Internal storage / $option/", style = typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "trash") {
                SettingsCard(
                    title = "Trash",
                    caption = "Move-to-Trash items can be restored from History for $retentionDays days. When expired, they are purged.",
                ) {
                    Text("Keep items for", style = typography.bodyMedium, color = scheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    ChoiceChips(
                        options = AppPreferences.RETENTION_OPTIONS.map { it to "$it days" },
                        selected = retentionDays,
                        onSelect = onRetention,
                    )
                    Spacer(Modifier.height(10.dp))
                    SwitchRow(
                        title = "Purge expired items automatically",
                        caption = "Runs when Trunk opens. Only items past their retention window are purged.",
                        checked = autoPurge,
                        onCheckedChange = onAutoPurge,
                    )
                }
            }
            item(key = "safety_title") { SettingsSection("Safety") }
            item(key = "recent_guard") {
                SettingsCard(
                    title = "Recent-file guard",
                    caption = "Files changed within this window are never pre-selected in cleanup suggestions, so fresh photos and chats aren’t touched by accident. You can still tick them yourself.",
                ) {
                    ChoiceChips(
                        options = AppPreferences.RECENT_GUARD_OPTIONS.map { it to if (it == 0) "Off" else "$it days" },
                        selected = recentGuardDays,
                        onSelect = onRecentGuard,
                    )
                }
            }
            item(key = "protected") {
                SettingsCard(
                    title = "Protected folders",
                    caption = "Trash is blocked for these folders and everything inside them. Open any folder and tap “Protect folder” to add it here.",
                ) {
                    if (protectedFolders.isEmpty()) {
                        Text("No protected folders yet.", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                    } else {
                        protectedFolders.forEach { path ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        path.substringAfterLast('/').ifEmpty { "Folder" },
                                        style = typography.bodyLarge,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val relative = runCatching { SafePaths.relativeTo(path, root) }.getOrDefault(path)
                                    Text(
                                        "Internal storage / $relative/",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { onUnprotect(path) }) {
                                    Text("Unprotect", style = typography.labelLarge, color = scheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "appearance_title") { SettingsSection("Appearance & feedback") }
            item(key = "theme") {
                SettingsCard(title = "Theme", caption = "Calm Grove keeps its palette in light and dark. Wallpaper colors stay optional.") {
                    ChoiceChips(
                        options = listOf(0 to "System", 1 to "Light", 2 to "Dark"),
                        selected = themeMode,
                        onSelect = onThemeMode,
                    )
                    Spacer(Modifier.height(10.dp))
                    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    SwitchRow(
                        title = "Use wallpaper colors",
                        caption = if (supportsDynamic) {
                            "Takes colors from your wallpaper on Android 12+. Category colors stay the same."
                        } else {
                            "Needs Android 12 or newer."
                        },
                        checked = dynamicColors && supportsDynamic,
                        enabled = supportsDynamic,
                        onCheckedChange = onDynamicColors,
                    )
                }
            }
            item(key = "sound") {
                SettingsCard(title = "Sound effects", caption = "Feedback sounds for picking files, moving them to Trash and finishing jobs.") {
                    SwitchRow(
                        title = "Sound effects",
                        caption = "Soft synthesized ticks for selecting, moving to Trash and finishing a job. Stays quiet in silent or vibrate mode.",
                        checked = soundFeedback,
                        onCheckedChange = onSound,
                    )
                }
            }
            item(key = "about_title") { SettingsSection("About") }
            item(key = "about") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.Top) {
                        Image(
                            painter = painterResource(R.drawable.trunk_logo),
                            contentDescription = "Trunk logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Trunk", style = typography.titleMedium, color = scheme.onSurface)
                            Text("Version ${versionName.ifEmpty { "—" }}", style = typography.bodySmall, color = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "No internet permission. Scans read file names, sizes and dates; previews, content checks, compression, archiving and extraction work on this phone only. Licensed GPL-3.0; bundled fonts under OFL.",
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

@Composable
private fun SettingsSection(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(
    title: String,
    caption: String,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(title, style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(caption, style = typography.bodySmall, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ChoiceChips(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, if (isSelected) scheme.primary.copy(alpha = 0.5f) else scheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(value) }),
            ) {
                Text(
                    label,
                    style = typography.labelLarge,
                    color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    caption: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = typography.bodyLarge, color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant)
            Text(caption, style = typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
