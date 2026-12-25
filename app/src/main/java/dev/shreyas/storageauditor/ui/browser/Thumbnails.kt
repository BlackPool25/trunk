package dev.shreyas.storageauditor.ui.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.ui.dashboard.categoryIcon
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.dashboard.toneFor
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.savings.SavingsEstimator
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private const val THUMB_PX = 160
private const val PREVIEW_PX = 720

object ThumbnailLoader {
    private const val CACHE_BYTES = 16 * 1024 * 1024
    private val cache = object : android.util.LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val semaphore = Semaphore(2)

    fun cached(path: String, px: Int): ImageBitmap? = cache.get("$path@$px")

    suspend fun load(path: String, category: Category, px: Int): ImageBitmap? {
        val key = "$path@$px"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            semaphore.withPermit {
                cache.get(key)?.let { return@withPermit it }
                val bitmap = runCatching {
                    if (category == Category.VIDEO) decodeVideoFrame(path, px) else decodeImage(path, px)
                }.getOrNull()
                if (bitmap != null) cache.put(key, bitmap)
                bitmap
            }
        }
    }

    private fun decodeImage(path: String, px: Int): ImageBitmap {
        val source = ImageDecoder.createSource(File(path))
        val bitmap: Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            val largest = maxOf(width, height).coerceAtLeast(1)
            val scale = px.toFloat() / largest.toFloat()
            if (scale < 1f) {
                decoder.setTargetSize(max(1, (width * scale).roundToInt()), max(1, (height * scale).roundToInt()))
            }
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
        }
        return bitmap.asImageBitmap()
    }

    private fun decodeVideoFrame(path: String, px: Int): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val maxDim = maxOf(width, height)
            val (dstW, dstH) = if (maxDim > 0) {
                val scale = px.toFloat() / maxDim.toFloat()
                max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
            } else {
                px to px
            }
            val frame = retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, dstW, dstH)
                ?: retriever.frameAtTime
            frame?.asImageBitmap()
        } finally {
            runCatching { retriever.release() }
        }
    }
}

@Composable
fun FileThumbnail(file: BrowserFile, sizeDp: Dp = 40.dp, onClick: (() -> Unit)? = null, px: Int = THUMB_PX) {
    val scheme = MaterialTheme.colorScheme
    val tone = toneFor(file.category)
    val isMedia = file.category == Category.IMAGE || file.category == Category.VIDEO
    val bitmap by produceState<ImageBitmap?>(
        initialValue = if (isMedia) ThumbnailLoader.cached(file.path, px) else null,
        file.path, px,
    ) {
        if (isMedia && value == null) value = ThumbnailLoader.load(file.path, file.category, px)
    }
    val shape = RoundedCornerShape((sizeDp.value * 0.3f).dp)
    val modifier = Modifier
        .size(sizeDp)
        .clip(shape)
        .background(tone.container)
        .border(1.dp, tone.fill.copy(alpha = 0.35f), shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(onClickLabel = "Preview ${file.name}", onClick = onClick)
            } else {
                Modifier
            },
        )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val rawExt = remember(file.name) { file.name.substringAfterLast('.', "") }
            val badge = rawExt.uppercase()
            val showBadge = (file.category == Category.APK || file.category == Category.ARCHIVE || file.category == Category.OTHER) &&
                rawExt.length in 1..4 && badge.all { it.isLetterOrDigit() }
            if (showBadge) {
                // File-type badge ("APK", "ZIP", "DB") reads faster than a generic glyph.
                Text(
                    text = badge,
                    style = MonoStyle.copy(
                        fontSize = if (badge.length <= 3) (sizeDp.value * 0.27f).coerceIn(8.5f, 12f).sp else (sizeDp.value * 0.22f).coerceIn(7.5f, 10f).sp,
                        fontWeight = FontWeight.W600,
                    ),
                    color = tone.onContainer,
                    maxLines = 1,
                )
            } else {
                Icon(
                    painter = painterResource(categoryIcon(file.category)),
                    contentDescription = null,
                    tint = tone.onContainer,
                    modifier = Modifier.size(sizeDp * 0.5f),
                )
            }
        }
        if (file.category == Category.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(scheme.scrim.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    tint = scheme.inverseOnSurface,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
    }
}

private data class PreviewMeta(val dimensions: String?, val durationMs: Long?)

/**
 * Preview sheet for any file. [actionLabel] names the one action (for example "Add to basket" or
 * "Select for cleanup"); [actionEmphasized] uses the filled primary style for the additive action
 * and a quieter tonal style for removal.
 */
@Composable
fun PreviewDialog(
    file: BrowserFile,
    actionLabel: String,
    actionEmphasized: Boolean,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    actionEnabled: Boolean = true,
    extraDetails: List<Pair<String, String>> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isMedia = file.category == Category.IMAGE || file.category == Category.VIDEO
    var bitmap by remember(file.path) { mutableStateOf(ThumbnailLoader.cached(file.path, PREVIEW_PX)) }
    var meta by remember(file.path) { mutableStateOf<PreviewMeta?>(null) }
    LaunchedEffect(file.path) {
        if (isMedia && bitmap == null) {
            bitmap = ThumbnailLoader.load(file.path, file.category, PREVIEW_PX)
        }
        meta = withContext(Dispatchers.IO) { runCatching { loadPreviewMeta(file) }.getOrNull() }
    }
    val estimate = remember(file.name, file.size) { SavingsEstimator.estimate(file.name, file.size) }
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    val relativePath = remember(file.path, root) {
        runCatching { SafePaths.relativeTo(file.path, root) }.getOrDefault(file.path)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null && isMedia) {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = "Preview of ${file.name}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(categoryIcon(file.category)),
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(file.name, style = typography.titleLarge, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(relativePath, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(14.dp))
                DetailLine("Size", ByteFormat.format(file.size))
                DetailLine("On disk", ByteFormat.format(file.alloc))
                DetailLine("Modified", if (file.mtime > 0) formatDay(file.mtime) else "Unknown")
                DetailLine("Type", categoryLabel(file.category))
                extraDetails.forEach { (label, value) -> DetailLine(label, value) }
                meta?.dimensions?.let { DetailLine("Dimensions", it) }
                meta?.durationMs?.takeIf { it > 0 }?.let { DetailLine("Duration", formatDuration(it)) }
                if (estimate != null) {
                    DetailLine("Estimated saving", "up to ${ByteFormat.format(estimate.estimatedSavedBytes)} · ${estimate.method.label}")
                    Text(
                        "${estimate.note} Estimates only — archiving is available from the basket; compression presets arrive later.",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                val context = LocalContext.current
                Button(
                    onClick = {
                        SoundFx.play(context, if (actionEmphasized) Sfx.SELECT else Sfx.DESELECT)
                        onAction()
                    },
                    enabled = actionEnabled,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (actionEmphasized) scheme.primary else scheme.secondaryContainer,
                        contentColor = if (actionEmphasized) scheme.onPrimary else scheme.onSecondaryContainer,
                    ),
                ) {
                    Text(actionLabel, style = typography.labelLarge)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Close", style = typography.labelLarge, color = scheme.primary)
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.width(118.dp))
        Text(value, style = typography.bodyMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
    }
}

private fun loadPreviewMeta(file: BrowserFile): PreviewMeta {
    return when (file.category) {
        Category.IMAGE -> {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                PreviewMeta("${options.outWidth} × ${options.outHeight}", null)
            } else {
                PreviewMeta(null, null)
            }
        }
        Category.VIDEO -> {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.path)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val dims = if (width != null && height != null) {
                    if (rotation % 180 == 90) "$height × $width" else "$width × $height"
                } else {
                    null
                }
                PreviewMeta(dims, duration)
            } finally {
                runCatching { retriever.release() }
            }
        }
        Category.AUDIO -> {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.path)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                PreviewMeta(null, duration)
            } finally {
                runCatching { retriever.release() }
            }
        }
        else -> PreviewMeta(null, null)
    }
}

private fun formatDay(ms: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) "${minutes}m ${seconds}s" else "${seconds}s"
}
