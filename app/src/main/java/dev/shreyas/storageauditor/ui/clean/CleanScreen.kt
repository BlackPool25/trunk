package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.clean.AnalysisStage
import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.clean.SuggestionSummary
import dev.shreyas.storageauditor.jobs.ActiveJob
import dev.shreyas.storageauditor.ui.dashboard.toneFor
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.format.TimeFormat
import dev.shreyas.storageauditor.ui.theme.CategoryTone
import dev.shreyas.storageauditor.ui.theme.GroveSectionTitle
import dev.shreyas.storageauditor.ui.theme.LocalGroveAccent
import dev.shreyas.storageauditor.ui.theme.rememberAnimatedFractions
import dev.shreyas.storageauditor.ui.theme.LocalGroveTones

@Composable
fun CleanRoute(
    onOpenSuggestion: (SuggestionKind) -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenSimilar: () -> Unit,
    onOpenBlurry: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenPeriodArchive: () -> Unit,
    onOpenArchives: () -> Unit,
    onOpenCompressPhotos: () -> Unit,
    onOpenCompressAudio: () -> Unit,
    onOpenCompressVideos: () -> Unit,
    onOpenAppCaches: () -> Unit,
    onOpenJob: () -> Unit,
    viewModel: CleanViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CleanScreen(
        state = state,
        onOpenSuggestion = onOpenSuggestion,
        onOpenDuplicates = onOpenDuplicates,
        onOpenSimilar = onOpenSimilar,
        onOpenBlurry = onOpenBlurry,
        onOpenWhatsApp = onOpenWhatsApp,
        onOpenPeriodArchive = onOpenPeriodArchive,
        onOpenArchives = onOpenArchives,
        onOpenCompressPhotos = onOpenCompressPhotos,
        onOpenCompressAudio = onOpenCompressAudio,
        onOpenCompressVideos = onOpenCompressVideos,
        onOpenAppCaches = onOpenAppCaches,
        onOpenJob = onOpenJob,
        onAnalyze = viewModel::analyze,
        onCancelAnalysis = viewModel::cancelAnalysis,
        onReindex = viewModel::reindex,
    )
}

@Composable
fun CleanScreen(
    state: CleanUiState,
    onOpenSuggestion: (SuggestionKind) -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenSimilar: () -> Unit,
    onOpenBlurry: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenPeriodArchive: () -> Unit,
    onOpenArchives: () -> Unit,
    onOpenCompressPhotos: () -> Unit,
    onOpenCompressAudio: () -> Unit,
    onOpenCompressVideos: () -> Unit,
    onOpenAppCaches: () -> Unit,
    onOpenJob: () -> Unit,
    onAnalyze: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onReindex: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tones = LocalGroveTones.current
    val now = System.currentTimeMillis()
    var showInfo by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
    ) {
        item(key = "header") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Clean", style = typography.headlineMedium, color = scheme.onBackground)
                        Text(
                            "Review what could be freed. Nothing moves until you confirm.",
                            style = typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showInfo = true }) {
                        Icon(
                            painterResource(R.drawable.ic_info),
                            contentDescription = "How the photo & duplicate check works",
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        item(key = "index") {
            IndexStrip(
                updatedAt = state.indexUpdatedAt,
                scanning = state.scanning,
                now = now,
                onReindex = onReindex,
            )
        }
        val job = state.activeJob
        if (job != null && !job.finished) {
            item(key = "active_job") {
                ActiveJobBanner(job = job, onClick = onOpenJob)
            }
        }
        item(key = "analysis") {
            AnalysisCard(
                state = state,
                now = now,
                onAnalyze = onAnalyze,
                onCancelAnalysis = onCancelAnalysis,
                onOpenDuplicates = onOpenDuplicates,
                onOpenSimilar = onOpenSimilar,
                onOpenBlurry = onOpenBlurry,
            )
        }
        if (state.suggestions.any { it.count > 0 }) {
            item(key = "suggestions_title") { SectionHeading("Suggested cleanups") }
            items(state.suggestions.filter { it.count > 0 }, key = { "sugg_${it.kind.name}" }) { suggestion ->
                SuggestionCard(suggestion = suggestion, onClick = { onOpenSuggestion(suggestion.kind) })
            }
        } else if (!state.loading) {
            item(key = "tidy") {
                Column {
                    SectionHeading("Suggested cleanups")
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("No quick cleanups found", style = typography.titleMedium, color = scheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Trunk didn’t find large files, old WhatsApp media, leftover installers, thumbnail caches, empty folders or zero-byte files. Run the check above for duplicates, similar and blurry photos.",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        item(key = "tools_title") { SectionHeading("Tools") }
        item(key = "tool_whatsapp") {
            CleanListRow(
                icon = R.drawable.ic_chat,
                tone = tones.whatsapp,
                title = "WhatsApp files",
                subtitle = "Browse media by folder and age; backups stay protected",
                onClick = onOpenWhatsApp,
            )
        }
        item(key = "tool_period") {
            CleanListRow(
                icon = R.drawable.ic_archive,
                tone = tones.archives,
                title = "Archive by period",
                subtitle = "Group old files into dated ZIPs in your output folder",
                onClick = onOpenPeriodArchive,
            )
        }
        item(key = "tool_archives") {
            CleanListRow(
                icon = R.drawable.ic_folder,
                tone = tones.apps,
                title = "Archives",
                subtitle = if (state.archiveCount == 0) "ZIPs you create appear here to view and extract" else "View or extract your ${state.archiveCount} ${if (state.archiveCount == 1) "archive" else "archives"}",
                onClick = onOpenArchives,
            )
        }
        item(key = "tool_photos") {
            CleanListRow(
                icon = R.drawable.ic_image,
                tone = tones.images,
                title = "Compress photos",
                subtitle = "Save JPEG and PNG photos as smaller WebP copies",
                onClick = onOpenCompressPhotos,
            )
        }
        item(key = "tool_audio") {
            CleanListRow(
                icon = R.drawable.ic_audio,
                tone = tones.audio,
                title = "Compress audio",
                subtitle = "Convert WAV recordings to lossless FLAC",
                onClick = onOpenCompressAudio,
            )
        }
        item(key = "tool_videos") {
            CleanListRow(
                icon = R.drawable.ic_video,
                tone = tones.videos,
                title = "Compress videos",
                subtitle = "Balanced, Save space or Fit under 16 MB / 50 MB",
                onClick = onOpenCompressVideos,
            )
        }
        item(key = "tool_apps") {
            CleanListRow(
                icon = R.drawable.ic_apk,
                tone = tones.apps,
                title = "App caches",
                subtitle = "See which apps hold the most cache and open App info",
                onClick = onOpenAppCaches,
            )
        }
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "Photo & duplicate check",
            body = "The check compares file sizes and SHA-256 hashes for exact copies, uses combined dHash + pHash fingerprints to group burst and lookalike photos taken within a day, and rates every photo at a fixed size for sharpness (best tiles, Laplacian variance, Tenengrad edges), lighting, resolution and detail.\n\n" +
                "Similar photos keep the best-scoring frame as Kept and name the reason it won. Blurry photos lists Very blurry (pre-ticked) and Soft (unticked) shots; low-contrast scenes, tiny images and screenshots are skipped so they aren't mislabelled.\n\n" +
                "Everything runs on this phone and is cached, so later visits are instant. Run the check again after adding photos. Space is only freed after you purge Trash.",
            onDismiss = { showInfo = false },
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    GroveSectionTitle(
        text = text,
        accent = LocalGroveAccent.current,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
    )
}

@Composable
private fun IndexStrip(updatedAt: Long, scanning: Boolean, now: Long, onReindex: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val text = when {
        scanning -> "Updating the index…"
        updatedAt > 0 -> "Index updated ${TimeFormat.relative((now - updatedAt).coerceAtLeast(0))}"
        else -> "Not indexed yet"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (scanning) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.primary)
        } else {
            TextButton(
                onClick = onReindex,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Text("Re-index", style = typography.labelLarge, color = scheme.primary)
            }
        }
    }
}

@Composable
private fun ActiveJobBanner(job: ActiveJob, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    job.title,
                    style = typography.titleMedium,
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Text("View", style = typography.labelLarge, color = scheme.primary)
            }
            if (job.total > 0) {
                Spacer(Modifier.height(8.dp))
                val fraction = if (job.total > 0) {
                    ((job.done + job.itemProgress / 100f) / job.total).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = scheme.primary,
                    trackColor = scheme.surface.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${job.done} of ${job.total} done" + if (job.currentName.isNotEmpty()) " · ${job.currentName}" else "",
                    style = typography.bodySmall,
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AnalysisCard(
    state: CleanUiState,
    now: Long,
    onAnalyze: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenSimilar: () -> Unit,
    onOpenBlurry: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("Photo & duplicate check", style = typography.titleLarge, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "Finds exact copies, lookalike and blurry photos, and rates sharpness and lighting — on this phone only.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            if (state.analyzing) {
                val progress = state.analysisProgress
                Spacer(Modifier.height(14.dp))
                val stage = when (progress?.stage) {
                    AnalysisStage.DUPLICATES -> "Comparing file contents"
                    AnalysisStage.PHOTOS -> "Fingerprinting photos"
                    null -> "Getting ready"
                }
                val fraction = if (progress != null && progress.total > 0) progress.done.toFloat() / progress.total else 0f
                val animatedFraction = rememberAnimatedFractions(listOf(fraction), 400).firstOrNull() ?: 0f
                LinearProgressIndicator(
                    progress = { animatedFraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = scheme.primary,
                    trackColor = scheme.surfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        append(stage)
                        if (progress != null && progress.total > 0) {
                            append(" · ${CountFormat.format(progress.done.toLong())} of ${CountFormat.format(progress.total.toLong())}")
                        }
                        if (!progress?.currentName.isNullOrEmpty()) append(" · ${progress?.currentName}")
                    },
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onCancelAnalysis, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("Stop check", style = typography.labelLarge, color = scheme.primary)
                }
            } else {
                if (state.analysisAt > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Last checked ${TimeFormat.relative((now - state.analysisAt).coerceAtLeast(0))}",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (!state.analysisMessage.isNullOrEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.analysisMessage, style = typography.bodyMedium, color = scheme.primary)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onAnalyze,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    Text(
                        if (state.analysisAt > 0 || state.duplicateGroups.isNotEmpty() || state.similarGroups.isNotEmpty() || state.blurryPhotos.isNotEmpty()) "Check again" else "Check photos & duplicates",
                        style = typography.labelLarge,
                    )
                }
            }
            if (state.duplicateGroups.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ResultRow(
                    title = "Duplicate files",
                    detail = "${state.duplicateGroups.size} ${if (state.duplicateGroups.size == 1) "group" else "groups"} · ${state.duplicateFiles} files · ${ByteFormat.format(state.duplicateBytes)} freeable",
                    onClick = onOpenDuplicates,
                )
            }
            if (state.similarGroups.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                ResultRow(
                    title = "Similar photos",
                    detail = "${state.similarGroups.size} ${if (state.similarGroups.size == 1) "group" else "groups"} · ${state.similarPhotos} photos · ${ByteFormat.format(state.similarBytes)} freeable",
                    onClick = onOpenSimilar,
                )
            }
            if (state.blurryPhotos.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                val very = state.veryBlurryPhotos.size
                val soft = state.softPhotos
                ResultRow(
                    title = "Blurry photos",
                    detail = buildString {
                        append("$very very blurry")
                        if (soft > 0) append(" · $soft soft")
                        if (state.veryBlurryBytes > 0) append(" · ${ByteFormat.format(state.veryBlurryBytes)} freeable")
                    },
                    onClick = onOpenBlurry,
                )
            }
        }
    }
}

@Composable
private fun ResultRow(title: String, detail: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.primaryContainer.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = typography.titleMedium, color = scheme.onSurface)
            Text(detail, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

private data class SuggestionCopy(val title: String, val blurb: String, val icon: Int)

private fun suggestionCopy(kind: SuggestionKind, fileCount: Int): SuggestionCopy {
    val files = CountFormat.files(fileCount.toLong())
    return when (kind) {
        SuggestionKind.LARGE_FILES -> SuggestionCopy(
            title = "Large files",
            blurb = "Single files over 100 MB. Nothing is pre-selected — tick what you no longer need.",
            icon = R.drawable.ic_folder,
        )
        SuggestionKind.OLD_WHATSAPP -> SuggestionCopy(
            title = "Old WhatsApp media",
            blurb = "Photos, videos and voice notes older than 6 months. Backups stay protected.",
            icon = R.drawable.ic_chat,
        )
        SuggestionKind.LEFTOVER_APKS -> SuggestionCopy(
            title = "Leftover installers",
            blurb = "APK files downloaded more than 30 days ago — usually safe to remove after installing.",
            icon = R.drawable.ic_apk,
        )
        SuggestionKind.THUMBNAIL_CACHES -> SuggestionCopy(
            title = "Thumbnail caches",
            blurb = "Hidden preview caches (.thumbnails, thumbdata) that apps rebuild on their own.",
            icon = R.drawable.ic_image,
        )
        SuggestionKind.EMPTY_FOLDERS -> SuggestionCopy(
            title = "Empty folders",
            blurb = "Folders with no files anywhere inside them.",
            icon = R.drawable.ic_folder,
        )
        SuggestionKind.ZERO_BYTE -> SuggestionCopy(
            title = "Zero-byte files",
            blurb = "$files hold no content at all. .nomedia markers are kept.",
            icon = R.drawable.ic_doc,
        )
    }
}

@Composable
private fun suggestionTone(kind: SuggestionKind): CategoryTone {
    val tones = LocalGroveTones.current
    return when (kind) {
        SuggestionKind.LARGE_FILES -> tones.apps
        SuggestionKind.OLD_WHATSAPP -> tones.whatsapp
        SuggestionKind.LEFTOVER_APKS -> tones.apps
        SuggestionKind.THUMBNAIL_CACHES -> tones.images
        SuggestionKind.EMPTY_FOLDERS -> tones.archives
        SuggestionKind.ZERO_BYTE -> tones.docs
    }
}

@Composable
private fun SuggestionCard(suggestion: SuggestionSummary, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val copy = suggestionCopy(suggestion.kind, suggestion.count)
    val tone = suggestionTone(suggestion.kind)
    val metric = if (suggestion.bytes > 0) {
        "${CountFormat.format(suggestion.count.toLong())} · ${ByteFormat.format(suggestion.bytes)}"
    } else {
        CountFormat.format(suggestion.count.toLong())
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(tone.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(copy.icon), contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        copy.title,
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(metric, style = typography.labelLarge, color = scheme.primary, maxLines = 1)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    copy.blurb,
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun CleanListRow(
    icon: Int,
    tone: CategoryTone,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tone.onContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}
