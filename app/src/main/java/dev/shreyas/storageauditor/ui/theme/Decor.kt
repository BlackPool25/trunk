package dev.shreyas.storageauditor.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Signature canvas: warm paper with a soft amber wash top-right and a mint wash bottom-left.
 * Gives every screen the same atmosphere instead of a flat fill.
 */
@Composable
fun Modifier.groveBackground(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val base = scheme.background
    val mid = scheme.surfaceContainerLow
    val glowTop = scheme.secondaryContainer
    val glowBottom = scheme.primaryContainer
    return drawBehind {
        drawRect(brush = Brush.verticalGradient(listOf(base, mid, base)))
        val topRadius = size.width * 0.9f
        val topCenter = Offset(size.width * 0.98f, size.height * 0.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowTop.copy(alpha = 0.6f), Color.Transparent),
                center = topCenter,
                radius = topRadius,
            ),
            radius = topRadius,
            center = topCenter,
        )
        val bottomRadius = size.width * 0.95f
        val bottomCenter = Offset(size.width * 0.02f, size.height * 0.8f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowBottom.copy(alpha = 0.5f), Color.Transparent),
                center = bottomCenter,
                radius = bottomRadius,
            ),
            radius = bottomRadius,
            center = bottomCenter,
        )
    }
}

/** Section heading with a short editorial tick of color — Trunk's recurring margin mark. */
@Composable
fun GroveSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalGroveAccent.current,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 5.dp, height = 18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}
