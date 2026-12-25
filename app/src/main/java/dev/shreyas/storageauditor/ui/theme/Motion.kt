package dev.shreyas.storageauditor.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Smoothly animates a list of 0..1 fractions (storage bar segments, progress) toward new values. */
@Composable
fun rememberAnimatedFractions(target: List<Float>, durationMs: Int = 550): List<Float> {
    val targets = target.map { it.coerceIn(0f, 1f) }
    val displayed = remember { mutableStateListOf<Float>() }
    LaunchedEffect(targets) {
        while (displayed.size < targets.size) displayed.add(targets[displayed.size])
        while (displayed.size > targets.size) displayed.removeAt(displayed.lastIndex)
        val starts = displayed.toList()
        coroutineScope {
            for (index in targets.indices) {
                launch {
                    animate(
                        initialValue = starts[index],
                        targetValue = targets[index],
                        animationSpec = tween(durationMs, easing = FastOutSlowInEasing),
                    ) { value, _ ->
                        if (index < displayed.size) displayed[index] = value
                    }
                }
            }
        }
    }
    return if (displayed.size == targets.size) displayed.toList() else targets
}

/** Gentle fade + rise used when a screen's first cards appear. */
@Composable
fun Modifier.enterFade(index: Int = 0, distanceDp: Int = 12): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (index > 0) delay(index * 55L)
        shown = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(260, easing = LinearOutSlowInEasing),
        label = "enterAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (shown) 0f else distanceDp.toFloat(),
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "enterOffset",
    )
    val density = LocalDensity.current
    return this.graphicsLayer {
        this.alpha = alpha
        translationY = with(density) { offset.dp.toPx() }
    }
}
