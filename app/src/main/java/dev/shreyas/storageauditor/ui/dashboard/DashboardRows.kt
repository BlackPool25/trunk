package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.scan.ScanPhase
import dev.shreyas.storageauditor.scan.ScanProgress
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.TimeFormat
import dev.shreyas.storageauditor.ui.theme.CategoryTone
import dev.shreyas.storageauditor.ui.theme.LocalGroveTones
import dev.shreyas.storageauditor.ui.theme.MonoStyle

@Composable
fun CategoryRowRow(slice: CategorySlice, totalAlloc: Long) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tone = toneFor(slice.category)
    val fraction = if (totalAlloc > 0) slice.alloc.toFloat() / totalAlloc.toFloat() else 0f
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(categoryIcon(slice.category)), contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(categoryLabel(slice.category), style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                "${slice.count} files · ${(fraction * 100).toInt()}% of your files",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(scheme.surfaceVariant)) {
                Box(
                    Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp)).background(tone.fill),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(ByteFormat.format(slice.alloc), style = MonoStyle.copy(fontWeight = FontWeight.W500), color = scheme.onSurface)
    }
}

@Composable
fun FolderRow(item: FolderItem) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.relativePath.ifEmpty { "Internal storage" },
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(ByteFormat.format(item.alloc), style = MonoStyle, color = scheme.onSurface)
            Text("${item.fileCount} files", style = typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EverythingElseCard(state: DashboardUiState) {
    if (state.latestScan == null || state.storageTotal <= 0) return
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val remainder = (state.storageTotal - state.storageFree - state.totalAlloc).coerceAtLeast(0)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Everything else", style = typography.titleMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
                Text(ByteFormat.format(remainder), style = MonoStyle, color = scheme.onSurface)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Apps, system and protected data (like Android/data and obb) that Trunk cannot see.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ErrorCard(message: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "Scan didn't finish: $message. Try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
fun FootNote(state: DashboardUiState) {
    val scheme = MaterialTheme.colorScheme
    val scan = state.latestScan ?: return
    val typography = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (state.freedSinceFirst > 0) {
            Text("Freed so far: ${ByteFormat.format(state.freedSinceFirst)}", style = typography.bodySmall, color = scheme.primary)
        }
        Text(
            "Index: ${scan.files} files · ${scan.dirs} folders · ${ByteFormat.format(state.dbSizeBytes)} on disk",
            style = typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}
