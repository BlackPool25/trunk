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

fun categoryLabel(category: Category): String = when (category) {
    Category.IMAGE -> "Images"
    Category.VIDEO -> "Videos"
    Category.AUDIO -> "Audio"
    Category.DOCUMENT -> "Documents"
    Category.APK -> "APKs"
    Category.ARCHIVE -> "Archives"
    Category.OTHER -> "Other files"
}

fun categoryIcon(category: Category): Int = when (category) {
    Category.IMAGE -> R.drawable.ic_image
    Category.VIDEO -> R.drawable.ic_video
    Category.AUDIO -> R.drawable.ic_audio
    Category.DOCUMENT -> R.drawable.ic_doc
    Category.APK -> R.drawable.ic_apk
    Category.ARCHIVE -> R.drawable.ic_archive
    Category.OTHER -> R.drawable.ic_other
}

@Composable
fun toneFor(category: Category): CategoryTone {
    val tones = LocalGroveTones.current
    return when (category) {
        Category.IMAGE -> tones.images
        Category.VIDEO -> tones.videos
        Category.AUDIO -> tones.audio
        Category.DOCUMENT -> tones.docs
        Category.APK -> tones.apps
        Category.ARCHIVE -> tones.archives
        Category.OTHER -> tones.other
    }
}

@Composable
fun HeroCard(state: DashboardUiState, onScan: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp)) {
            Text(
                "FREE SPACE",
                style = typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (state.storageTotal > 0) ByteFormat.format(state.storageFree) else "—",
                style = typography.displayLarge,
                color = scheme.onSurface,
            )
            Text(
                if (state.storageTotal > 0) "free of ${ByteFormat.format(state.storageTotal)}" else "Reading storage…",
                style = typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            StorageBar(state)
            Spacer(Modifier.height(12.dp))
            val remainder = (state.storageTotal - state.storageFree - state.totalAlloc).coerceAtLeast(0)
            Text(
                "Your files ${ByteFormat.format(state.totalAlloc)}  ·  Everything else ${ByteFormat.format(remainder)}  ·  Free ${ByteFormat.format(state.storageFree)}",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onScan,
                enabled = !state.scanning,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                    disabledContainerColor = scheme.primaryContainer,
                    disabledContentColor = scheme.onPrimaryContainer,
                ),
            ) {
                if (state.scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = scheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Scanning…", style = typography.labelLarge)
                } else {
                    Icon(painterResource(R.drawable.ic_scan), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.latestScan == null) "Scan storage" else "Scan again", style = typography.labelLarge)
                }
            }
            Spacer(Modifier.height(12.dp))
            ScanStatusLine(state)
        }
    }
}

@Composable
private fun ScanStatusLine(state: DashboardUiState) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    if (state.scanning) {
        val progress = state.progress ?: ScanProgress(ScanPhase.ENUMERATING)
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = scheme.primary,
            trackColor = scheme.surfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val current = progress.currentDir?.substringAfterLast('/')
        val detail = buildString {
            append("${progress.filesSeen} files seen")
            if (progress.bytesSeen > 0) append(" · ${ByteFormat.format(progress.bytesSeen)}")
            if (!current.isNullOrEmpty()) append(" · $current")
        }
        Text(detail, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else {
        val scan = state.latestScan
        if (scan != null) {
            val relative = TimeFormat.relative((System.currentTimeMillis() - scan.finishedAt).coerceAtLeast(0))
            val speed = if (scan.filesPerSec > 0) " · ${scan.filesPerSec} files/s" else ""
            Text(
                "Scanned $relative · ${scan.files} files · ${TimeFormat.duration(scan.durationMs)}$speed",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Trunk reads file names, sizes and dates only. Nothing leaves your phone.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun StorageBar(state: DashboardUiState) {
    val scheme = MaterialTheme.colorScheme
    val tones = LocalGroveTones.current
    val remainder = (state.storageTotal - state.storageFree - state.totalAlloc).coerceAtLeast(0)
    val free = state.storageFree.coerceAtLeast(0)
    val segments = buildList {
        for (slice in state.categories) {
            if (slice.alloc > 0) add(toneFor(slice.category).fill to slice.alloc)
        }
        if (remainder > 0) add(scheme.outline to remainder)
        if (free > 0) add(scheme.surfaceVariant to free)
    }
    val total = segments.sumOf { it.second }.coerceAtLeast(1L)
    Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
        if (segments.isEmpty()) {
            drawRoundRect(color = scheme.surfaceVariant, cornerRadius = CornerRadius(size.height / 2f))
            return@Canvas
        }
        val gap = 3.dp.toPx()
        val radius = CornerRadius(size.height / 2f)
        var x = 0f
        for ((color, value) in segments) {
            val fraction = value.toFloat() / total.toFloat()
            val width = size.width * fraction
            if (width > gap + 1f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(width - gap, size.height),
                    cornerRadius = radius,
                )
                x += width
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}
