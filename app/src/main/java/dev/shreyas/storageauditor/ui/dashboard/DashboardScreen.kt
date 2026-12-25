package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun DashboardRoute(viewModel: DashboardViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(state = state, onScan = viewModel::scan)
}

@Composable
fun DashboardScreen(state: DashboardUiState, onScan: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp,
        ),
    ) {
        item(key = "header") {
            Column {
                Text("Trunk", style = typography.headlineMedium, color = scheme.onBackground)
                Text("Storage, accounted for.", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
        }
        item(key = "hero") { HeroCard(state, onScan) }
        if (state.error != null) {
            item(key = "error") {
                Column { Spacer(Modifier.height(12.dp)); ErrorCard(state.error) }
            }
        }
        if (state.categories.isNotEmpty()) {
            item(key = "categories_title") {
                Column { Spacer(Modifier.height(8.dp)); SectionTitle("What's in your storage") }
            }
            items(state.categories, key = { "cat_${it.category.name}" }) { slice ->
                CategoryRowRow(slice, state.totalAlloc)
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
                FolderRow(folder)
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
                "Scan storage to see a breakdown by type, age and folder. A scan usually takes a few seconds.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
