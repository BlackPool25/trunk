package dev.shreyas.storageauditor.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val TrunkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun StorageAuditorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = if (darkTheme) GroveDarkColorScheme else GroveLightColorScheme
    // "Use wallpaper colors" (opt-in): Material You roles, while category tones stay fixed.
    val scheme = if (dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        baseScheme
    }
    val tones = if (darkTheme) GroveDarkTones else GroveLightTones
    CompositionLocalProvider(
        LocalGroveTones provides tones,
        LocalGroveOutlineStrong provides if (darkTheme) GroveDark.outlineStrong else GroveLight.outlineStrong,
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
