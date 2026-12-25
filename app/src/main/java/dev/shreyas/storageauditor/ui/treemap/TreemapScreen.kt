package dev.shreyas.storageauditor.ui.treemap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.ui.browser.BrowserFile
import dev.shreyas.storageauditor.ui.dashboard.categoryIcon
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.dashboard.toneFor
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.CategoryTone
import dev.shreyas.storageauditor.ui.theme.LocalGroveTones
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import kotlin.math.floor

/** The "Trunk map": a rounded squarified treemap of the current folder. */
@Composable
fun ExploreMapPane(
    onOpenFile: (BrowserFile) -> Unit,
    viewModel: TreemapViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tones = LocalGroveTones.current
    val folderTones = remember(tones) {
        listOf(tones.docs, tones.apps, tones.images, tones.audio, tones.archives, tones.videos, tones.whatsapp)
    }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!state.atRoot) {
                TextButton(
                    onClick = viewModel::goUp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                ) {
                    Text("Up", style = typography.labelLarge, color = scheme.primary)
                }
            }
            state.crumbs.forEachIndexed { index, crumb ->
                if (index > 0) {
                    Text("›", style = typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
                }
                val current = index == state.crumbs.lastIndex
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (current) scheme.primaryContainer else Color.Transparent,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { viewModel.openFolder(crumb.path) },
                ) {
                    Text(
                        crumb.label,
                        style = typography.labelLarge,
                        color = if (current) scheme.onPrimaryContainer else scheme.primary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.crumbs.lastOrNull()?.label ?: "Internal storage",
                            style = typography.titleMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            "${CountFormat.folders(state.childFolders.toLong())} · ${CountFormat.files(state.directFiles.toLong())} directly here",
                            style = typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(ByteFormat.format(state.totalBytes), style = MonoStyle, color = scheme.onSurface)
                }
                Spacer(Modifier.height(10.dp))
                when {
                    state.loading && state.items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = scheme.primary) }
                    state.items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp)).background(scheme.surfaceVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Nothing in this folder yet", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                    else -> TreemapCanvas(
                        items = state.items,
                        folderTones = folderTones,
                        onOpenFolder = viewModel::openFolder,
                        onOpenFile = onOpenFile,
                        modifier = Modifier.fillMaxWidth().height(430.dp).clip(RoundedCornerShape(20.dp)),
                    )
                }
                if (state.items.size < state.childFolders + state.directFiles) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Showing the largest ${state.items.size} items of ${state.childFolders + state.directFiles} directly here. Open a folder to see everything inside it.",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Each block is sized by disk space. Tap a folder block to open it; tap a file block to preview it.",
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TreemapCanvas(
    items: List<MapItem>,
    folderTones: List<CategoryTone>,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (BrowserFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val tiles = remember(items) { Squarify.layout(items.map { it.bytes }) }
    val toneForFile: Map<Category, CategoryTone> = Category.entries.associateWith { toneFor(it) }

    fun toneForItem(item: MapItem, index: Int): CategoryTone =
        if (item.isFolder) folderTones[index % folderTones.size] else toneForFile[item.file?.category ?: Category.OTHER] ?: folderTones[0]

    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val gapPx = with(density) { 3.dp.toPx() }
        val cornerPx = with(density) { 12.dp.toPx() }
        val padPx = with(density) { 8.dp.toPx() }
        val minLabelWidthPx = with(density) { 56.dp.toPx() }
        val minLabelHeightPx = with(density) { 34.dp.toPx() }
        val showSizeHeightPx = with(density) { 62.dp.toPx() }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceVariant.copy(alpha = 0.45f))
                .pointerInput(items) {
                    detectTapGestures { position ->
                        val nx = position.x / size.width.coerceAtLeast(1)
                        val ny = position.y / size.height.coerceAtLeast(1)
                        val hit = tiles.firstOrNull { nx >= it.left && nx <= it.right && ny >= it.top && ny <= it.bottom }
                            ?: return@detectTapGestures
                        val item = items.getOrNull(hit.index) ?: return@detectTapGestures
                        if (item.isFolder) {
                            item.folderPath?.let(onOpenFolder)
                        } else {
                            item.file?.let { row ->
                                onOpenFile(
                                    BrowserFile(
                                        id = row.id,
                                        name = row.name,
                                        path = row.path,
                                        size = row.size,
                                        alloc = row.alloc,
                                        mtime = row.mtime,
                                        category = row.category,
                                    ),
                                )
                            }
                        }
                    }
                },
        ) {
            tiles.forEach { tile ->
                val item = items.getOrNull(tile.index) ?: return@forEach
                val left = tile.left * size.width + gapPx
                val top = tile.top * size.height + gapPx
                val right = tile.right * size.width - gapPx
                val bottom = tile.bottom * size.height - gapPx
                val w = right - left
                val h = bottom - top
                if (w <= 1f || h <= 1f) return@forEach
                val tone = toneForItem(item, tile.index)
                drawRoundRect(
                    color = tone.container,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                )
                if (w >= minLabelWidthPx && h >= minLabelHeightPx) {
                    val maxTextWidth = (w - padPx * 2).toInt().coerceAtLeast(1)
                    val nameLayout = textMeasurer.measure(
                        text = item.name,
                        style = typography.labelMedium.copy(color = tone.onContainer, fontWeight = FontWeight.SemiBold),
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = maxTextWidth),
                    )
                    drawText(
                        textLayoutResult = nameLayout,
                        topLeft = Offset(left + padPx, top + padPx * 0.7f),
                    )
                    if (h >= showSizeHeightPx) {
                        val sizeLayout = textMeasurer.measure(
                            text = ByteFormat.format(item.bytes),
                            style = typography.labelSmall.copy(color = tone.onContainer.copy(alpha = 0.85f)),
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1,
                            constraints = Constraints(maxWidth = maxTextWidth),
                        )
                        drawText(
                            textLayoutResult = sizeLayout,
                            topLeft = Offset(left + padPx, top + padPx * 0.7f + nameLayout.size.height + with(density) { 2.dp.toPx() }),
                        )
                    }
                }
            }
        }
    }
}
