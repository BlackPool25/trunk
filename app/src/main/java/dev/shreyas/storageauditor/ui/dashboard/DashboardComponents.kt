package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.scan.ScanPhase
import dev.shreyas.storageauditor.scan.ScanProgress
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.format.TimeFormat
import dev.shreyas.storageauditor.ui.theme.CategoryTone
import dev.shreyas.storageauditor.ui.theme.GroveTones
import dev.shreyas.storageauditor.ui.theme.LocalGroveOutlineStrong
import dev.shreyas.storageauditor.ui.theme.GroveSectionTitle
import dev.shreyas.storageauditor.ui.theme.LocalGroveAccent
import dev.shreyas.storageauditor.ui.theme.LocalGroveTones
import dev.shreyas.storageauditor.ui.theme.rememberAnimatedFractions
import kotlinx.coroutines.delay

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

fun tonesFor(tones: GroveTones, category: Category): CategoryTone = when (category) {
    Category.IMAGE -> tones.images
    Category.VIDEO -> tones.videos
    Category.AUDIO -> tones.audio
    Category.DOCUMENT -> tones.docs
    Category.APK -> tones.apps
    Category.ARCHIVE -> tones.archives
    Category.OTHER -> tones.other
}

@Composable
fun toneFor(category: Category): CategoryTone = tonesFor(LocalGroveTones.current, category)

@Composable
fun HeroCard(state: DashboardUiState, onScan: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
        // Fanned keepsake cards peeking out behind the hero — Trunk's logo motif as layout.
        Box(
            Modifier
                .matchParentSize()
                .padding(start = 2.dp, end = 10.dp, top = 12.dp, bottom = 0.dp)
                .graphicsLayer { rotationZ = -2.4f }
                .clip(RoundedCornerShape(30.dp))
                .background(scheme.secondaryContainer),
        )
        Box(
            Modifier
                .matchParentSize()
                .padding(start = 10.dp, end = 2.dp, top = 10.dp, bottom = 2.dp)
                .graphicsLayer { rotationZ = 1.9f }
                .clip(RoundedCornerShape(30.dp))
                .background(scheme.tertiaryContainer.copy(alpha = 0.92f)),
        )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surface,
        border = BorderStroke(1.5.dp, scheme.outline.copy(alpha = 0.6f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp)) {
            Text(
                "FREE SPACE",
                style = typography.labelSmall.copy(letterSpacing = 0.12.em, fontWeight = FontWeight.Bold),
                color = LocalGroveAccent.current,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.storageTotal > 0) ByteFormat.format(state.storageFree) else "—",
                style = typography.displayLarge,
                color = scheme.onSurface,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 46.sp, stepSize = 2.sp),
            )
            Text(
                if (state.storageTotal > 0) "free of ${ByteFormat.format(state.storageTotal)}" else "Reading storage…",
                style = typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            StorageBar(state)
            if (state.storageTotal > 0) {
                Spacer(Modifier.height(12.dp))
                val used = (state.storageTotal - state.storageFree).coerceAtLeast(0)
                val remainder = (used - state.totalAlloc).coerceAtLeast(0)
                val summary = if (state.latestScan != null) {
                    "Your files ${ByteFormat.format(state.totalAlloc)} · Everything else ${ByteFormat.format(remainder)} · Free ${ByteFormat.format(state.storageFree)}"
                } else {
                    "Used ${ByteFormat.format(used)} · Free ${ByteFormat.format(state.storageFree)}"
                }
                Text(summary, style = typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onScan,
                    enabled = !state.scanning,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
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
                        Text(if (state.latestScan == null) "Scan storage" else "Re-index storage", style = typography.labelLarge)
                    }
                }
                if (state.scanning) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 56.dp),
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, LocalGroveOutlineStrong.current),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    ) {
                        Text("Cancel", style = typography.labelLarge, color = scheme.onSurface)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ScanStatusLine(state)
        }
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
            append("${CountFormat.format(progress.filesSeen.toLong())} files seen")
            append(" · ${CountFormat.folders(progress.dirsDone.toLong())}")
            if (progress.bytesSeen > 0) append(" · ${ByteFormat.format(progress.bytesSeen)}")
            if (progress.errorDirs > 0) append(" · ${progress.errorDirs} unreadable")
            if (!current.isNullOrEmpty()) append(" · $current")
        }
        Text(detail, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else {
        val scan = state.latestScan
        if (scan != null) {
            val now by produceState(initialValue = System.currentTimeMillis(), scan.finishedAt) {
                while (true) {
                    delay(30_000L)
                    value = System.currentTimeMillis()
                }
            }
            val statusModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            if (!scan.complete) {
                Text(
                    "Last scan didn’t finish. Scan again to complete it.",
                    style = typography.bodySmall,
                    color = scheme.error,
                    modifier = statusModifier,
                )
            } else {
                val relative = TimeFormat.relative((now - scan.finishedAt).coerceAtLeast(0))
                val speed = if (scan.filesPerSec > 0) " · ${CountFormat.format(scan.filesPerSec.toLong())} files/s" else ""
                Text(
                    "Index updated $relative · ${CountFormat.files(scan.files.toLong())} · ${TimeFormat.duration(scan.durationMs)}$speed",
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = statusModifier,
                )
            }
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
    val segments: List<BarSegment> = remember(
        state.categories, state.totalAlloc, state.storageTotal, state.storageFree, state.latestScan,
    ) {
        StorageBarModel.build(
            categories = state.categories.map { it.category to it.alloc },
            totalAlloc = state.totalAlloc,
            storageTotal = state.storageTotal,
            storageFree = state.storageFree,
            hasScan = state.latestScan != null,
        )
    }
    val colors: List<Color> = segments.map { segment ->
        when (segment.kind) {
            BarSegmentKind.CATEGORY -> tonesFor(tones, segment.category ?: Category.OTHER).fill
            BarSegmentKind.EVERYTHING_ELSE -> scheme.onSurfaceVariant
            BarSegmentKind.FREE -> scheme.surfaceContainerHighest
        }
    }
    val totalValue = segments.sumOf { it.value }.coerceAtLeast(1L)
    val targets = remember(segments) { segments.map { it.value.toFloat() / totalValue.toFloat() } }
    val fractions = rememberAnimatedFractions(targets, durationMs = 650)
    val trackColor = scheme.surfaceVariant.copy(alpha = 0.5f)
    Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
        val radius = CornerRadius(size.height / 2f)
        if (segments.isEmpty()) {
            drawRoundRect(color = trackColor, cornerRadius = radius)
            return@Canvas
        }
        val gap = 4.dp.toPx()
        var x = 0f
        segments.forEachIndexed { index, _ ->
            val fraction = fractions.getOrElse(index) { 0f }.coerceIn(0f, 1f)
            val segmentWidth = size.width * fraction
            val isLast = index == segments.lastIndex
            val drawnWidth = if (isLast) segmentWidth else (segmentWidth - gap).coerceAtLeast(0f)
            if (drawnWidth > 0.5f) {
                drawRoundRect(
                    color = colors[index],
                    topLeft = Offset(x, 0f),
                    size = Size(drawnWidth, size.height),
                    cornerRadius = radius,
                )
            }
            x += segmentWidth
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    GroveSectionTitle(
        text = text,
        accent = MaterialTheme.colorScheme.tertiary,
        modifier = modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}
