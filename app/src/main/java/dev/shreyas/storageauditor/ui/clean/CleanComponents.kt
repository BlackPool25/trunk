package dev.shreyas.storageauditor.ui.clean

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.ui.browser.BrowserFile
import dev.shreyas.storageauditor.ui.browser.FileThumbnail
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import java.text.SimpleDateFormat
import java.util.Date

fun BrowseFileRow.toBrowserFile(): BrowserFile =
    BrowserFile(id = id, name = name, path = path, size = size, alloc = alloc, mtime = mtime, category = category)

@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    onInfo: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = scheme.onBackground)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = typography.headlineMedium, color = scheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
        if (onInfo != null) {
            IconButton(onClick = onInfo) {
                Icon(painterResource(R.drawable.ic_info), contentDescription = "About this screen", tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Minimal one-line summary of a screen's totals instead of a tall header card. */
@Composable
fun MetaLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

/** Slim single-line "Saves to … / Change" strip used by archive and compression tools. */
@Composable
fun CompactDestinationLine(text: String, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onChange,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.heightIn(min = 36.dp),
        ) {
            Text("Change", style = typography.labelMedium, color = scheme.primary)
        }
    }
}

/** Compact single-choice dropdown pill (sort, period grouping, video preset). */
@Composable
fun <T> OptionDropdown(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, scheme.outline),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Text(label, style = typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(2.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = scheme.surface,
            shape = RoundedCornerShape(20.dp),
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, style = typography.bodyMedium, color = scheme.onSurface) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                    trailingIcon = if (value == selected) {
                        {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** A dismissible chip row that keeps only the active filters visible above results. */
@Composable
fun ActiveFilterChips(
    filters: List<Pair<String, () -> Unit>>,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (filters.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach { (label, onRemove) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.secondaryContainer,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "Remove filter $label", onClick = onRemove),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = typography.labelMedium, color = scheme.onSecondaryContainer, maxLines = 1)
                        Spacer(Modifier.width(4.dp))
                        Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        TextButton(
            onClick = onClearAll,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.heightIn(min = 36.dp),
        ) {
            Text("Clear", style = typography.labelLarge, color = scheme.primary)
        }
    }
}

/**
 * Bottom sheet for screen explanations, stat rows and secondary actions. Keeps the top of the
 * screen for the content; opened from the ⓘ button in the header.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrunkInfoSheet(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    stats: List<Pair<String, String>> = emptyList(),
    content: (@Composable ColumnScope.() -> Unit)? = null,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        ) {
            Text(title, style = typography.titleLarge, color = scheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(body, style = typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        stats.forEach { (label, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, style = typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.width(96.dp))
                                Text(value, style = typography.bodyMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (content != null) {
                Spacer(Modifier.height(12.dp))
                content()
            }
            if (actions != null) {
                Spacer(Modifier.height(16.dp))
                actions()
            }
        }
    }
}


/** 48 dp touch target with a 24 dp circle that fills with a check when selected. */
@Composable
fun TrunkCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val fill by animateColorAsState(if (checked) scheme.primary else Color.Transparent, tween(160), label = "checkFill")
    val border by animateColorAsState(if (checked) scheme.primary else scheme.onSurfaceVariant, tween(160), label = "checkBorder")
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "checkScale",
    )
    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { newValue ->
                    SoundFx.play(context, if (newValue) Sfx.SELECT else Sfx.DESELECT)
                    onCheckedChange(newValue)
                },
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** A file row used by every cleanup review: tap the row to preview, tap the checkbox to pick. */
@Composable
fun PickFileRow(
    file: BrowserFile,
    selected: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    meta: String? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val shape = RoundedCornerShape(18.dp)
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer.copy(alpha = 0.8f) else scheme.surface.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "pickBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary.copy(alpha = 0.6f) else scheme.outline.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "pickBorder",
    )
    val locale = LocalConfiguration.current.locales[0]
    val fallbackMeta = remember(file.name, file.category, file.mtime, locale) {
        buildString {
            append(if (file.category == Category.OTHER) "File" else file.name.substringAfterLast('.', "").uppercase().ifEmpty { "File" })
            if (file.mtime > 0) append(" · ").append(SimpleDateFormat("MMM d, yyyy", locale).format(Date(file.mtime)))
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, onClickLabel = "Preview ${file.name}", onClick = onPreview)
            .padding(start = 8.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileThumbnail(file = file, sizeDp = 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                style = typography.bodyLarge.copy(fontWeight = FontWeight.W500),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                meta ?: fallbackMeta,
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingBadge != null) {
                Text(trailingBadge, style = typography.bodySmall, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(ByteFormat.format(file.alloc), style = MonoStyle, color = scheme.onSurface, textAlign = TextAlign.End, maxLines = 1)
        TrunkCheckbox(
            checked = selected,
            onCheckedChange = { onToggle() },
            contentDescription = if (selected) "Remove ${file.name} from selection" else "Select ${file.name}",
            enabled = enabled,
        )
    }
}

/** Bottom action bar: states the selected count and bytes, then one clearly named button. */
@Composable
fun SelectionActionBar(
    summary: String,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    busy: Boolean = false,
    destructive: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).animateContentSize(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(summary, style = typography.titleMedium, color = scheme.onSurface)
            if (!note.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(note, style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onAction,
                enabled = enabled && !busy,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) scheme.error else scheme.primary,
                    contentColor = if (destructive) scheme.onError else scheme.onPrimary,
                    disabledContainerColor = scheme.surfaceVariant,
                    disabledContentColor = scheme.onSurfaceVariant,
                ),
            ) {
                Text(actionLabel, style = typography.labelLarge, maxLines = 1)
            }
        }
    }
}

/** Confirmation used by every Move-to-Trash action. States scope, recovery window and next step. */
@Composable
fun TrashConfirmDialog(
    count: Int,
    retentionDays: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    noun: String = if (count == 1) "item" else "items",
    titleOverride: String? = null,
    bodyExtra: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        title = {
            Text(
                titleOverride ?: "Move $count $noun to Trash?",
                style = typography.titleLarge,
            )
        },
        text = {
            Text(
                buildString {
                    if (!bodyExtra.isNullOrBlank()) {
                        append(bodyExtra)
                        append(" ")
                    }
                    append("They stay restorable in History for $retentionDays days. Space is freed only after you purge Trash.")
                },
                style = typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
            ) {
                Text("Move to Trash", style = typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = typography.labelLarge, color = scheme.primary)
            }
        },
    )
}
