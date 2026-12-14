package com.bandingjalan.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bandingjalan.app.R

/**
 * E3 "Travel Journal" brand tokens (refined editorial palette).
 * Warm journal paper background (#FAF6EE), crisp ivory card stock (#FFFDF9)
 * framed by delicate hairlines (#E2D7C3), rich terracotta CTA (#B85630) with
 * crisp paper-white ink, and botanical olive status accents.
 */
val E3Paper = Color(0xFFFAF6EE)
val E3CardSurface = Color(0xFFFFFDF9)
val E3Surface = Color(0xFFFFFCF6)
val E3Ink = Color(0xFF231F1A)
val E3Muted = Color(0xFF6B6358)
val E3Terracotta = Color(0xFFB85630)
val E3TerracottaAccent = Color(0xFFC96F4A)
val E3Olive = Color(0xFF5D663E)
val E3Line = Color(0xFFE2D7C3)
val E3LineStrong = Color(0xFFC9BA9E)
val E3SurfaceVariant = Color(0xFFEEE5D4)
val E3SurfaceContainer = Color(0xFFF4EDE0)
val E3SurfaceContainerHighest = E3CardSurface
val E3PrimaryContainer = Color(0xFFFBEDE5)
val E3PrimaryBorder = Color(0xFFEBC3B0)
val E3SecondaryContainer = Color(0xFFECF0DF)
val E3SecondaryBorder = Color(0xFFCFD6BC)
val E3Error = Color(0xFFB3261E)
val E3ErrorContainer = Color(0xFFFCEBE9)
val E3TerracottaText = Color(0xFF964222)
val E3OliveText = Color(0xFF434C2A)

val E3ColorScheme = lightColorScheme(
    primary = E3Terracotta,
    onPrimary = Color(0xFFFFFDF9),
    primaryContainer = E3PrimaryContainer,
    onPrimaryContainer = E3Ink,
    secondary = E3Olive,
    onSecondary = Color(0xFFFFFDF9),
    secondaryContainer = E3SecondaryContainer,
    onSecondaryContainer = E3OliveText,
    tertiary = E3Olive,
    onTertiary = Color(0xFFFFFDF9),
    background = E3Paper,
    onBackground = E3Ink,
    surface = E3Surface,
    onSurface = E3Ink,
    surfaceVariant = E3SurfaceVariant,
    onSurfaceVariant = E3Muted,
    outline = E3LineStrong,
    outlineVariant = E3Line,
    error = E3Error,
    onError = Color(0xFFFFFDF9),
    surfaceDim = E3SurfaceVariant,
    surfaceBright = E3CardSurface,
    surfaceContainerLowest = E3CardSurface,
    surfaceContainerLow = E3CardSurface,
    surfaceContainer = E3SurfaceContainer,
    surfaceContainerHigh = E3SurfaceVariant,
    surfaceContainerHighest = E3CardSurface,
    tertiaryContainer = E3SecondaryContainer,
    onTertiaryContainer = E3OliveText,
    errorContainer = E3ErrorContainer,
    onErrorContainer = E3Error,
    inverseSurface = E3Ink,
    inverseOnSurface = E3Paper,
    inversePrimary = E3TerracottaAccent,
    scrim = E3Ink,
)

/** Fraunces 600/700 — editorial display, headlines, card titles, hero amounts. */
val FrauncesFamily = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces_bold, FontWeight.Bold),
)

/** Newsreader 400/500/600 + italic — available for editorial notes/pull quotes. */
val NewsreaderFamily = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold),
)

/** Crisp system sans-serif for controls, labels, dates, metrics, and dense copy. */
val UiSansFamily = FontFamily.SansSerif

val E3Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FrauncesFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = UiSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

/** Crisp 16dp card base, 12dp input fields, pill buttons. */
val E3Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Motion tokens (FullApp spec §7.2): fade + 24dp lateral slide, 300 ms. */
object BrandMotion {
    const val NAV_DURATION_MS = 280
    const val COUNT_DURATION_MS = 550
    val NAV_SLIDE = 24.dp

    const val SPATIAL_DAMPING = 0.78f
    const val SPATIAL_STIFFNESS = 400f
    const val EFFECT_DAMPING = 1f
    const val EFFECT_STIFFNESS = 500f
}
