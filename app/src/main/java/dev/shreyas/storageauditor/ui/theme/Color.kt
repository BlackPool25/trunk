package dev.shreyas.storageauditor.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

// Calm Grove palette — light
object GroveLight {
    val background = Color(0xFFF3F6F0)
    val surface = Color(0xFFFCFEFB)
    val surfaceRaised = Color(0xFFE6EDE3)
    val outline = Color(0xFFC9D5C5)
    val outlineStrong = Color(0xFF75857B)
    val ink = Color(0xFF14201A)
    val inkMuted = Color(0xFF56655B)
    val primary = Color(0xFF1D6B4C)
    val onPrimary = Color(0xFFFFFFFF)
    val primaryContainer = Color(0xFFC6E9D4)
    val onPrimaryContainer = Color(0xFF052F1C)
    val secondary = Color(0xFF53685C)
    val onSecondary = Color(0xFFFFFFFF)
    val secondaryContainer = Color(0xFFD7E7DB)
    val onSecondaryContainer = Color(0xFF111F18)
    val tertiary = Color(0xFFB4501F)
    val onTertiary = Color(0xFFFFFFFF)
    val tertiaryContainer = Color(0xFFFFDBCA)
    val onTertiaryContainer = Color(0xFF3A1200)
    val error = Color(0xFFB3261E)
    val onError = Color(0xFFFFFFFF)
    val errorContainer = Color(0xFFF9DEDC)
    val onErrorContainer = Color(0xFF410E0B)
    val scrim = Color(0xFF000000)
}

// Calm Grove palette — dark
object GroveDark {
    val background = Color(0xFF0F1512)
    val surface = Color(0xFF16201A)
    val surfaceRaised = Color(0xFF1E2B23)
    val outline = Color(0xFF3A4A40)
    val outlineStrong = Color(0xFF6B7C71)
    val ink = Color(0xFFE8F0E8)
    val inkMuted = Color(0xFFA2B3A7)
    val primary = Color(0xFF8BD8B1)
    val onPrimary = Color(0xFF003822)
    val primaryContainer = Color(0xFF1E4D36)
    val onPrimaryContainer = Color(0xFFC6E9D4)
    val secondary = Color(0xFFB8CFC0)
    val onSecondary = Color(0xFF24342B)
    val secondaryContainer = Color(0xFF3A4D41)
    val onSecondaryContainer = Color(0xFFD4E8DA)
    val tertiary = Color(0xFFFFB18F)
    val onTertiary = Color(0xFF561F00)
    val tertiaryContainer = Color(0xFF5A2A12)
    val onTertiaryContainer = Color(0xFFFFDBCA)
    val error = Color(0xFFFFB4AB)
    val onError = Color(0xFF690005)
    val errorContainer = Color(0xFF93000A)
    val onErrorContainer = Color(0xFFFFDAD6)
    val scrim = Color(0xFF000000)
}

val GroveLightColorScheme = lightColorScheme(
    primary = GroveLight.primary, onPrimary = GroveLight.onPrimary,
    primaryContainer = GroveLight.primaryContainer, onPrimaryContainer = GroveLight.onPrimaryContainer,
    secondary = GroveLight.secondary, onSecondary = GroveLight.onSecondary,
    secondaryContainer = GroveLight.secondaryContainer, onSecondaryContainer = GroveLight.onSecondaryContainer,
    tertiary = GroveLight.tertiary, onTertiary = GroveLight.onTertiary,
    tertiaryContainer = GroveLight.tertiaryContainer, onTertiaryContainer = GroveLight.onTertiaryContainer,
    error = GroveLight.error, onError = GroveLight.onError,
    errorContainer = GroveLight.errorContainer, onErrorContainer = GroveLight.onErrorContainer,
    background = GroveLight.background, onBackground = GroveLight.ink,
    surface = GroveLight.surface, onSurface = GroveLight.ink,
    surfaceVariant = GroveLight.surfaceRaised, onSurfaceVariant = GroveLight.inkMuted,
    outline = GroveLight.outline, outlineVariant = Color(0xFFDCE5D9),
    surfaceTint = GroveLight.primary, scrim = GroveLight.scrim,
    inverseSurface = Color(0xFF2A352F), inverseOnSurface = Color(0xFFEFF5EF), inversePrimary = Color(0xFF8BD8B1),
    surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFDDE5DB),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7FAF5),
    surfaceContainer = Color(0xFFF1F5EE), surfaceContainerHigh = Color(0xFFEAF0E8),
    surfaceContainerHighest = Color(0xFFE3EBE2),
)

val GroveDarkColorScheme = darkColorScheme(
    primary = GroveDark.primary, onPrimary = GroveDark.onPrimary,
    primaryContainer = GroveDark.primaryContainer, onPrimaryContainer = GroveDark.onPrimaryContainer,
    secondary = GroveDark.secondary, onSecondary = GroveDark.onSecondary,
    secondaryContainer = GroveDark.secondaryContainer, onSecondaryContainer = GroveDark.onSecondaryContainer,
    tertiary = GroveDark.tertiary, onTertiary = GroveDark.onTertiary,
    tertiaryContainer = GroveDark.tertiaryContainer, onTertiaryContainer = GroveDark.onTertiaryContainer,
    error = GroveDark.error, onError = GroveDark.onError,
    errorContainer = GroveDark.errorContainer, onErrorContainer = GroveDark.onErrorContainer,
    background = GroveDark.background, onBackground = GroveDark.ink,
    surface = GroveDark.surface, onSurface = GroveDark.ink,
    surfaceVariant = GroveDark.surfaceRaised, onSurfaceVariant = GroveDark.inkMuted,
    outline = GroveDark.outline, outlineVariant = Color(0xFF2A372F),
    surfaceTint = GroveDark.primary, scrim = GroveDark.scrim,
    inverseSurface = GroveDark.ink, inverseOnSurface = GroveDark.surface, inversePrimary = GroveLight.primary,
    surfaceBright = Color(0xFF2E3A33), surfaceDim = Color(0xFF0C120E),
    surfaceContainerLowest = Color(0xFF0B100D), surfaceContainerLow = Color(0xFF121914),
    surfaceContainer = Color(0xFF16201A), surfaceContainerHigh = Color(0xFF1E2B23),
    surfaceContainerHighest = Color(0xFF26362C),
)

/** Category tone: fill for icon tiles/bars, container for tinted areas and treemap cells. */
@Immutable
data class CategoryTone(val fill: Color, val container: Color, val onContainer: Color)

@Immutable
data class GroveTones(
    val images: CategoryTone,
    val videos: CategoryTone,
    val audio: CategoryTone,
    val docs: CategoryTone,
    val whatsapp: CategoryTone,
    val apps: CategoryTone,
    val archives: CategoryTone,
    val other: CategoryTone,
)

val GroveLightTones = GroveTones(
    images = CategoryTone(Color(0xFFC05F32), Color(0xFFFBE4D8), Color(0xFF3A1606)),
    videos = CategoryTone(Color(0xFF9C3D64), Color(0xFFF7DCE6), Color(0xFF3A0D1F)),
    audio = CategoryTone(Color(0xFF6F5BB0), Color(0xFFE8E1F7), Color(0xFF201541)),
    docs = CategoryTone(Color(0xFF3E6F8E), Color(0xFFD9EAF2), Color(0xFF0E2A3A)),
    whatsapp = CategoryTone(Color(0xFF2E8B57), Color(0xFFD5EFDF), Color(0xFF0B2E1B)),
    apps = CategoryTone(Color(0xFF5A6B7C), Color(0xFFDFE7EE), Color(0xFF1B2833)),
    archives = CategoryTone(Color(0xFF8A6A2F), Color(0xFFF3E7CF), Color(0xFF33240A)),
    other = CategoryTone(Color(0xFF7B857C), Color(0xFFE5EAE5), Color(0xFF232A24)),
)

val GroveDarkTones = GroveTones(
    images = CategoryTone(Color(0xFFFFB18F), Color(0xFF4A2A1B), Color(0xFFFFDBCA)),
    videos = CategoryTone(Color(0xFFF2A0C0), Color(0xFF45202E), Color(0xFFFFD9E6)),
    audio = CategoryTone(Color(0xFFC7B6FF), Color(0xFF2E2750), Color(0xFFE8E0FF)),
    docs = CategoryTone(Color(0xFF9CC6E8), Color(0xFF16303F), Color(0xFFD9ECF7)),
    whatsapp = CategoryTone(Color(0xFF7FD9A6), Color(0xFF143A25), Color(0xFFD5F5E2)),
    apps = CategoryTone(Color(0xFFA9BCCB), Color(0xFF22313D), Color(0xFFE1EAF1)),
    archives = CategoryTone(Color(0xFFE6C07A), Color(0xFF3B2D11), Color(0xFFF7E7C7)),
    other = CategoryTone(Color(0xFFB9C4BA), Color(0xFF26302A), Color(0xFFE4EBE5)),
)

val LocalGroveTones = staticCompositionLocalOf { GroveLightTones }
val LocalGroveOutlineStrong = staticCompositionLocalOf { GroveLight.outlineStrong }
