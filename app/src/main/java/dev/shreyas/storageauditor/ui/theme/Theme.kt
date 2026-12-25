package dev.shreyas.storageauditor.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) GroveDarkColorScheme else GroveLightColorScheme
    val tones = if (darkTheme) GroveDarkTones else GroveLightTones
    CompositionLocalProvider(LocalGroveTones provides tones) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = TrunkTypography,
            shapes = TrunkShapes,
            // Calm Grove: standard motion for routine UI; hero moments use expressive specs explicitly.
            motionScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MotionScheme.standard() else MotionScheme.standard(),
            content = content,
        )
    }
}

@Composable
fun TrunkThemePreview(content: @Composable () -> Unit) = MaterialTheme(content = content)
