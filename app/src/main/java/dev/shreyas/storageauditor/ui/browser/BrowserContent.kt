package dev.shreyas.storageauditor.ui.browser

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import dev.shreyas.storageauditor.ui.clean.TrunkCheckbox
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.theme.LocalGroveAccent
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.LocalGroveOutlineStrong
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val folderShape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(folderShape)
            .background(scheme.surface.copy(alpha = 0.78f))
            .border(1.dp, scheme.outline.copy(alpha = 0.45f), folderShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
fun FileBrowserRow(
    file: BrowserFile,
    selected: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
    isProtected: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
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
    val shape = RoundedCornerShape(18.dp)
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer.copy(alpha = 0.8f) else scheme.surface.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "rowBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> scheme.primary.copy(alpha = 0.6f)
            isProtected -> LocalGroveAccent.current.copy(alpha = 0.6f)
            else -> scheme.outline.copy(alpha = 0.45f)
        },
        animationSpec = tween(180),
        label = "rowBorder",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClickLabel = "Preview ${file.name}", onClick = onPreview)
            .padding(start = 8.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileThumbnail(file = file, sizeDp = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                style = typography.bodyLarge.copy(fontWeight = FontWeight.W600),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (isProtected) "Backup · protected" else meta,
                style = typography.bodySmall,
                color = if (isProtected) LocalGroveAccent.current else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            ByteFormat.format(file.alloc),
            style = MonoStyle,
            color = scheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        if (isProtected) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(48.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "Protected backup, can't be selected" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_shield),
                    contentDescription = null,
                    tint = LocalGroveAccent.current,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            TrunkCheckbox(
                checked = selected,
                onCheckedChange = { onToggle() },
                contentDescription = if (selected) "Remove ${file.name} from basket" else "Add ${file.name} to basket",
            )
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
