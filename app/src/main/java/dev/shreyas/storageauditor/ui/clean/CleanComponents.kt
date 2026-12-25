package dev.shreyas.storageauditor.ui.clean

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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

fun BrowseFileRow.toBrowserFile(): BrowserFile =
    BrowserFile(id = id, name = name, path = path, size = size, alloc = alloc, mtime = mtime, category = category)

@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(enabled = enabled, onClickLabel = "Preview ${file.name}", onClick = onPreview)
            .padding(start = 4.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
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
                meta ?: buildString {
                    append(if (file.category == Category.OTHER) "File" else file.name.substringAfterLast('.', "").uppercase().ifEmpty { "File" })
                    if (file.mtime > 0) append(" · ${java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault()).format(java.util.Date(file.mtime))}")
                },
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
