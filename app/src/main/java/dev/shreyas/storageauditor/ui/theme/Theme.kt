package dev.shreyas.storageauditor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

val TrunkShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/**
 * Trunk's fixed "Parchment & Ember" identity. No wallpaper-derived (Material You) colors:
 * the keepsake palette is curated and the category tones always stay legible together.
 */
@Composable
fun StorageAuditorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) GroveDarkColorScheme else GroveLightColorScheme
    val tones = if (darkTheme) GroveDarkTones else GroveLightTones
    CompositionLocalProvider(
        LocalGroveTones provides tones,
        LocalGroveOutlineStrong provides if (darkTheme) GroveDark.outlineStrong else GroveLight.outlineStrong,
        LocalGroveAccent provides if (darkTheme) GroveDark.primary else GroveLight.secondary,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = TrunkTypography,
            shapes = TrunkShapes,
            // Calm Grove: standard motion for routine UI; hero moments use expressive specs explicitly.
            motionScheme = MotionScheme.standard(),
            content = content,
        )
    }
}
