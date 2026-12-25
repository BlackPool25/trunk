package dev.shreyas.storageauditor.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Parchment & Ember" — Trunk's keepsake palette.
// Light: warm oat paper, pine ink, marigold amber and berry coral.
// Dark: warm charcoal (never green-black), honey primary, mint and coral accents.

object GroveLight {
    val background = Color(0xFFF6EFE1)
    val surface = Color(0xFFFFFCF5)
    val surfaceRaised = Color(0xFFEFE4D0)
    val outline = Color(0xFFD9CCB4)
    val outlineStrong = Color(0xFF7B6F5C)
    val ink = Color(0xFF1D2A20)
    val inkMuted = Color(0xFF595F4F)
    val primary = Color(0xFF1F6B4F)
    val onPrimary = Color(0xFFFFFFFF)
    val primaryContainer = Color(0xFFCDE8D2)
    val onPrimaryContainer = Color(0xFF052B18)
    val secondary = Color(0xFFA55A16)
    val onSecondary = Color(0xFFFFFFFF)
    val secondaryContainer = Color(0xFFFFE2BE)
    val onSecondaryContainer = Color(0xFF3A1E00)
    val tertiary = Color(0xFFB23E4B)
    val onTertiary = Color(0xFFFFFFFF)
    val tertiaryContainer = Color(0xFFFFDADC)
    val onTertiaryContainer = Color(0xFF3F0010)
    val error = Color(0xFFB3261E)
    val onError = Color(0xFFFFFFFF)
    val errorContainer = Color(0xFFF9DEDC)
    val onErrorContainer = Color(0xFF410E0B)
    val scrim = Color(0xFF000000)
}

// Warm ember charcoal: honey primary, mint secondary, coral tertiary.
object GroveDark {
    val background = Color(0xFF141210)
    val surface = Color(0xFF1E1B17)
    val surfaceRaised = Color(0xFF2A251F)
    val outline = Color(0xFF453D34)
    val outlineStrong = Color(0xFF8B7F70)
    val ink = Color(0xFFF4ECDF)
    val inkMuted = Color(0xFFB6A997)
    val primary = Color(0xFFFFC15E)
    val onPrimary = Color(0xFF3D2A00)
    val primaryContainer = Color(0xFF5A3E12)
    val onPrimaryContainer = Color(0xFFFFE3B0)
    val secondary = Color(0xFF8FE0BD)
    val onSecondary = Color(0xFF003824)
    val secondaryContainer = Color(0xFF1F4A3A)
    val onSecondaryContainer = Color(0xFFC2F2DC)
    val tertiary = Color(0xFFFF9D7E)
    val onTertiary = Color(0xFF551F09)
    val tertiaryContainer = Color(0xFF6B2C14)
    val onTertiaryContainer = Color(0xFFFFDCCF)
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
    outline = GroveLight.outline, outlineVariant = Color(0xFFE4D9C5),
    surfaceTint = GroveLight.primary, scrim = GroveLight.scrim,
    inverseSurface = Color(0xFF2C352D), inverseOnSurface = Color(0xFFF5EFE2), inversePrimary = Color(0xFF8FD8B0),
    surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE3D8C4),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBF6EC),
    surfaceContainer = Color(0xFFF4ECDC), surfaceContainerHigh = Color(0xFFEFE5D2),
    surfaceContainerHighest = Color(0xFFE9DDC8),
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
    outline = GroveDark.outline, outlineVariant = Color(0xFF342E27),
    surfaceTint = GroveDark.primary, scrim = GroveDark.scrim,
    inverseSurface = GroveDark.ink, inverseOnSurface = Color(0xFF332D27), inversePrimary = Color(0xFF7D5A1E),
    surfaceBright = Color(0xFF3A332C), surfaceDim = Color(0xFF0E0C0A),
    surfaceContainerLowest = Color(0xFF0E0C0A), surfaceContainerLow = Color(0xFF191613),
    surfaceContainer = Color(0xFF1E1B17), surfaceContainerHigh = Color(0xFF28231E),
    surfaceContainerHighest = Color(0xFF332D27),
)

/** Category tone: fill for bars and bold marks, container for tinted tiles and treemap cells. */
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
    images = CategoryTone(Color(0xFFC2552A), Color(0xFFFCE2D3), Color(0xFF3D1706)),
    videos = CategoryTone(Color(0xFFA33B68), Color(0xFFFADBE8), Color(0xFF3F0C22)),
    audio = CategoryTone(Color(0xFF6A57B5), Color(0xFFE8E1FA), Color(0xFF211547)),
    docs = CategoryTone(Color(0xFF2F6E92), Color(0xFFD6EAF4), Color(0xFF0C2838)),
    whatsapp = CategoryTone(Color(0xFF2C8355), Color(0xFFD2EFDD), Color(0xFF0A2D1B)),
    apps = CategoryTone(Color(0xFF4E657C), Color(0xFFDCE7F1), Color(0xFF16242F)),
    archives = CategoryTone(Color(0xFF92701F), Color(0xFFF6E7C5), Color(0xFF352507)),
    other = CategoryTone(Color(0xFF7A6F60), Color(0xFFEDE5D8), Color(0xFF2B241A)),
)

val GroveDarkTones = GroveTones(
    images = CategoryTone(Color(0xFFFFAE87), Color(0xFF5A2E1A), Color(0xFFFFDCC9)),
    videos = CategoryTone(Color(0xFFFF9CC4), Color(0xFF5B2340), Color(0xFFFFD9E7)),
    audio = CategoryTone(Color(0xFFC9B6FF), Color(0xFF3B2D70), Color(0xFFE9E1FF)),
    docs = CategoryTone(Color(0xFF9FD0F0), Color(0xFF1C4359), Color(0xFFD6EEFB)),
    whatsapp = CategoryTone(Color(0xFF86E3AE), Color(0xFF1D4E36), Color(0xFFD2F5E0)),
    apps = CategoryTone(Color(0xFFB4C9DE), Color(0xFF2E4256), Color(0xFFE2EDF8)),
    archives = CategoryTone(Color(0xFFF2C777), Color(0xFF503D15), Color(0xFFFBEAC6)),
    other = CategoryTone(Color(0xFFCDBFAE), Color(0xFF3A332B), Color(0xFFEFE6DA)),
)

val LocalGroveTones = staticCompositionLocalOf { GroveLightTones }
val LocalGroveOutlineStrong = staticCompositionLocalOf { GroveLight.outlineStrong }

/** Warm accent (marigold in light, honey in dark) for overlines, ticks and protected markers. */
val LocalGroveAccent = staticCompositionLocalOf { GroveLight.secondary }
