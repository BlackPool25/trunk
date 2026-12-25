package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import dev.shreyas.storageauditor.ui.theme.rememberAnimatedFractions

@Composable
fun CategoryRowRow(slice: CategorySlice, totalAlloc: Long, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tone = toneFor(slice.category)
    val fraction = if (totalAlloc > 0) slice.alloc.toFloat() / totalAlloc.toFloat() else 0f
    val animatedFraction = rememberAnimatedFractions(listOf(fraction))[0].coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(categoryIcon(slice.category)), contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(categoryLabel(slice.category), style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                "${CountFormat.files(slice.count.toLong())} · ${CountFormat.percent(fraction)} of your storage",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.surfaceVariant.copy(alpha = 0.85f))) {
                Box(
                    Modifier.fillMaxWidth(animatedFraction).fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp)).background(tone.fill),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            ByteFormat.format(slice.alloc),
            style = MonoStyle,
            color = scheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 82.dp),
        )
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun FolderRow(item: FolderItem, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surface.copy(alpha = 0.66f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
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
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(min = 82.dp),
        ) {
            Text(ByteFormat.format(item.alloc), style = MonoStyle, color = scheme.onSurface, textAlign = TextAlign.End, maxLines = 1)
            Text(
                CountFormat.files(item.fileCount.toLong()),
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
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
    val clean = message.trim().trimEnd('.').ifEmpty { "Unknown error" }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "Scan didn’t finish: $clean. Try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier
                .padding(16.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

@Composable
fun FootNote(state: DashboardUiState) {
    val scheme = MaterialTheme.colorScheme
    val scan = state.latestScan ?: return
    val typography = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        if (state.freedSinceFirst > 0) {
            Text(
                "Freed so far: ${ByteFormat.format(state.freedSinceFirst)}",
                style = typography.bodySmall,
                color = scheme.primary,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
        Text(
            "Index: ${CountFormat.files(scan.files.toLong())} · ${CountFormat.folders(scan.dirs.toLong())} · ${ByteFormat.format(state.dbSizeBytes)} on disk",
            style = typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}
