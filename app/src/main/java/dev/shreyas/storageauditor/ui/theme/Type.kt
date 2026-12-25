package dev.shreyas.storageauditor.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.shreyas.storageauditor.R

private fun variableFont(resId: Int, weight: FontWeight): Font = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val DisplayFamily = FontFamily(
    variableFont(R.font.bricolage_grotesque, FontWeight.W500),
    variableFont(R.font.bricolage_grotesque, FontWeight.W600),
    variableFont(R.font.bricolage_grotesque, FontWeight.W700),
)

val UiFamily = FontFamily(
    variableFont(R.font.instrument_sans, FontWeight.W400),
    variableFont(R.font.instrument_sans, FontWeight.W500),
    variableFont(R.font.instrument_sans, FontWeight.W600),
    variableFont(R.font.instrument_sans, FontWeight.W700),
)

val MonoFamily = FontFamily(
    variableFont(R.font.geist_mono, FontWeight.W400),
    variableFont(R.font.geist_mono, FontWeight.W500),
    variableFont(R.font.geist_mono, FontWeight.W600),
)

private val trim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

// Type roles: Display (hero) / Headline (screen) / Title (card) / Body / Label / Mono data.
val TrunkTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = MonoFamily, fontWeight = FontWeight.W500, fontSize = 46.sp,
        lineHeight = 50.sp, letterSpacing = (-0.02).em, lineHeightStyle = trim,
    ),
    displaySmall = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight.W600, fontSize = 34.sp,
        lineHeight = 40.sp, letterSpacing = (-0.01).em, lineHeightStyle = trim,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight.W700, fontSize = 36.sp,
        lineHeight = 42.sp, letterSpacing = (-0.02).em, lineHeightStyle = trim,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight.W700, fontSize = 29.sp,
        lineHeight = 34.sp, letterSpacing = (-0.02).em, lineHeightStyle = trim,
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight.W600, fontSize = 21.sp,
        lineHeight = 26.sp, letterSpacing = (-0.01).em, lineHeightStyle = trim,
    ),
    titleMedium = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W600, fontSize = 17.sp,
        lineHeight = 23.sp, lineHeightStyle = trim,
    ),
    bodyLarge = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W400, fontSize = 15.sp, lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W400, fontSize = 13.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W600, fontSize = 15.sp,
        lineHeight = 20.sp, letterSpacing = 0.01.em,
    ),
    labelMedium = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W500, fontSize = 13.sp, lineHeight = 17.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = UiFamily, fontWeight = FontWeight.W500, fontSize = 12.sp,
        lineHeight = 16.sp, letterSpacing = 0.02.em,
    ),
)

/** Mono style for sizes, paths and data chips. */
val MonoStyle = TextStyle(
    fontFamily = MonoFamily, fontWeight = FontWeight.W500, fontSize = 13.sp, lineHeight = 18.sp,
)
