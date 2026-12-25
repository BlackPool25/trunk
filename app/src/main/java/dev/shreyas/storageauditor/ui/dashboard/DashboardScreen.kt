package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.LocalGroveTones
import dev.shreyas.storageauditor.ui.theme.enterFade

@Composable
fun DashboardRoute(
    onCategoryClick: (dev.shreyas.storageauditor.model.Category) -> Unit = {},
    onFolderClick: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onOpenClean: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshStorage()
        onPauseOrDispose { }
    }
    DashboardScreen(
        state = state,
        onScan = viewModel::scan,
        onCancelScan = viewModel::cancelScan,
        onCategoryClick = onCategoryClick,
        onFolderClick = onFolderClick,
        onSettingsClick = onSettingsClick,
        onOpenClean = onOpenClean,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onCategoryClick: (dev.shreyas.storageauditor.model.Category) -> Unit = {},
    onFolderClick: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onOpenClean: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().enterFade(0),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.trunk_logo),
                    contentDescription = "Trunk logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Trunk", style = typography.headlineMedium, color = scheme.onBackground)
                    Text("Storage, accounted for.", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Settings",
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        item(key = "hero") { HeroCard(state, onScan, onCancelScan, modifier = Modifier.enterFade(1)) }
        if (state.error != null) {
            item(key = "error") {
                Column { Spacer(Modifier.height(12.dp)); ErrorCard(state.error) }
            }
        }
        if (state.latestScan != null) {
            item(key = "clean_card") {
                Column { Spacer(Modifier.height(12.dp)); CleanupShortcutCard(state, onOpenClean) }
            }
        }
        if (state.categories.isNotEmpty()) {
            item(key = "categories_title") {
                Column { Spacer(Modifier.height(8.dp)); SectionTitle("What’s in your storage") }
            }
            items(state.categories, key = { "cat_${it.category.name}" }) { slice ->
                CategoryRowRow(slice, state.totalAlloc, onClick = { onCategoryClick(slice.category) })
            }
        } else if (state.latestScan == null && !state.scanning) {
            item(key = "intro") {
                Column { Spacer(Modifier.height(12.dp)); FirstScanNote() }
            }
        }
        if (state.topFolders.isNotEmpty()) {
            item(key = "folders_title") {
                Column { Spacer(Modifier.height(8.dp)); SectionTitle("Biggest folders") }
            }
            items(state.topFolders, key = { "folder_${it.path}" }) { folder ->
                FolderRow(folder, onClick = { onFolderClick(folder.path) })
            }
        }
        if (state.latestScan != null) {
            item(key = "else") {
                Column { Spacer(Modifier.height(12.dp)); EverythingElseCard(state) }
            }
            item(key = "foot") {
                Column { Spacer(Modifier.height(12.dp)); FootNote(state) }
            }
        }
    }
}

/** Bridges Home to the Clean tab: shows how much the instant cleanups could free. */
@Composable
private fun CleanupShortcutCard(state: DashboardUiState, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tones = LocalGroveTones.current
    val tone = tones.whatsapp
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(tone.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_clean), contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                val title = when {
                    !state.cleanupLoaded -> "Checking for cleanups…"
                    state.cleanupCount > 0 -> "${CountFormat.format(state.cleanupCount.toLong())} cleanup ${if (state.cleanupCount == 1) "pick" else "picks"} · ${ByteFormat.format(state.cleanupBytes)}"
                    else -> "No quick cleanups found"
                }
                Text(title, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (state.cleanupCount > 0) "Large files, old WhatsApp media, leftover installers — review before anything moves"
                    else "Open Clean to check for duplicates and similar photos",
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text("Review", style = typography.labelLarge, color = scheme.primary)
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun FirstScanNote() {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("No scan yet", style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "Scan storage to see what’s using space, by file type and folder. A scan usually takes a few seconds.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
