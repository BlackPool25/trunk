package dev.shreyas.storageauditor.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.ui.dashboard.categoryIcon
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.dashboard.toneFor
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.LocalGroveOutlineStrong
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HeaderCard(state: BrowserUiState, onAskDeleteFolder: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(state.explanation, style = typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (state.totalAlloc > 0 || state.totalCount > 0) {
                Spacer(Modifier.height(12.dp))
                val line = buildString {
                    append(ByteFormat.format(state.totalAlloc))
                    append(" · ")
                    append(CountFormat.files(state.totalCount.toLong()))
                    if (state.largest > 0) {
                        append(" · largest ")
                        append(ByteFormat.format(state.largest))
                    }
                }
                Text(line, style = typography.titleMedium, color = scheme.onSurface)
                if (state.newest > 0 && state.oldest > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Dates span ${monthYear(state.oldest)} – ${monthYear(state.newest)}",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (state.canDeleteFolder) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onAskDeleteFolder,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Move folder to Trash", style = typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun BrowseSearch(
    query: String,
    selectedCategory: Category?,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (Category?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(26.dp),
            placeholder = { Text("Search files or folders", style = typography.bodyMedium) },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = scheme.onSurfaceVariant)
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = "Clear search",
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = scheme.primary,
                unfocusedBorderColor = LocalGroveOutlineStrong.current,
                focusedContainerColor = scheme.surface,
                unfocusedContainerColor = scheme.surface,
                cursorColor = scheme.primary,
                focusedTextColor = scheme.onSurface,
                unfocusedTextColor = scheme.onSurface,
            ),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onCategoryFilter(null) },
                label = { Text("All", style = typography.labelMedium) },
                shape = RoundedCornerShape(20.dp),
            )
            for (category in Category.entries) {
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onCategoryFilter(if (selectedCategory == category) null else category) },
                    label = { Text(categoryLabel(category), style = typography.labelMedium) },
                    shape = RoundedCornerShape(20.dp),
                )
            }
        }
    }
}

@Composable
fun SectionHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

@Composable
fun FolderBrowserRow(folder: BrowserFolder, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_folder),
                contentDescription = null,
                tint = scheme.onSecondaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.name, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${CountFormat.files(folder.fileCount.toLong())} · ${ByteFormat.format(folder.alloc)}",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun FileBrowserRow(file: BrowserFile, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tone = toneFor(file.category)
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    val meta = remember(file.path, file.mtime, root) {
        buildString {
            append(parentLabel(file.path, root))
            if (file.mtime > 0) {
                append(" · ")
                append(formatDate(file.mtime))
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) scheme.secondaryContainer.copy(alpha = 0.6f) else Color.Transparent)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(categoryIcon(file.category)),
                contentDescription = null,
                tint = tone.onContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                style = typography.bodyLarge.copy(fontWeight = FontWeight.W500),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                meta,
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            ByteFormat.format(file.alloc),
            style = MonoStyle,
            color = scheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else Color.Transparent)
                .border(2.dp, if (selected) scheme.primary else scheme.onSurfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = "Selected",
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyFilesState(state: BrowserUiState) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val message = when {
        state.deadFolder -> "This folder is no longer in the index. Scan storage again to refresh."
        state.query.isNotEmpty() -> "No files match “${state.query}”."
        state.categoryFilter != null -> "No files in ${categoryLabel(state.categoryFilter)}."
        state.folderPath != null -> "No files in this folder."
        else -> "No files here yet. Scan storage to build the index."
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
        Text(
            message,
            style = typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

private fun parentLabel(path: String, root: String): String {
    val parent = path.substringBeforeLast('/', "")
    if (parent.isEmpty()) return "Internal storage"
    val relative = runCatching { SafePaths.relativeTo(parent, root) }.getOrDefault(parent)
    return relative.ifEmpty { "Internal storage" }
}

private fun formatDate(ms: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))

private fun monthYear(ms: Long): String =
    SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(ms))
