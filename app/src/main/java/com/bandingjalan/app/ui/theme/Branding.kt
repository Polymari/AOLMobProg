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
 * E3 "Travel Journal" brand tokens (FullApp spec §9, locked 2026-12-09).
 * Palette: paper/surface cream, warm ink, terracotta CTA, olive status,
 * hairline "line" color for ruled journal surfaces.
 */
val E3Paper = Color(0xFFFFFDF6)
val E3Surface = Color(0xFFFFF9EC)
val E3Ink = Color(0xFF2E2A23)
val E3Muted = Color(0xFF635E55)
val E3Terracotta = Color(0xFFC96F4A)
val E3Olive = Color(0xFF7A7B52)
val E3Line = Color(0xFFC4AF86)
val E3SurfaceVariant = Color(0xFFF3EAD3)
val E3SurfaceContainer = Color(0xFFFBF3DE)
val E3SurfaceContainerHighest = Color(0xFFEFE3C6)
val E3PrimaryContainer = Color(0xFFF6E0D2)
val E3SecondaryContainer = Color(0xFFE6E7D5)
val E3Error = Color(0xFF8A1C11)
/** Round 7 (Stitch prototypes): darker text variants on soft accent fills. */
val E3TerracottaText = Color(0xFF964826)
val E3OliveText = Color(0xFF484925)

val E3ColorScheme = lightColorScheme(
    primary = E3Terracotta,
    onPrimary = Color(0xFF1F1B15),
    primaryContainer = E3PrimaryContainer,
    onPrimaryContainer = E3Ink,
    secondary = E3Olive,
    onSecondary = E3Paper,
    secondaryContainer = E3SecondaryContainer,
    onSecondaryContainer = E3Ink,
    tertiary = E3Olive,
    onTertiary = E3Paper,
    background = E3Paper,
    onBackground = E3Ink,
    surface = E3Surface,
    onSurface = E3Ink,
    surfaceVariant = E3SurfaceVariant,
    onSurfaceVariant = E3Muted,
    outline = E3Line,
    outlineVariant = Color(0xFFDFCFAC),
    error = E3Error,
    onError = E3Paper,
    // M3 container roles — every surface a card/chip/dialog can resolve to,
    // so no Material baseline default (lavender-grey) ever leaks through.
    surfaceDim = E3SurfaceVariant,
    surfaceBright = E3Paper,
    surfaceContainerLowest = E3Paper,
    surfaceContainerLow = E3Surface,
    surfaceContainer = E3SurfaceContainer,
    surfaceContainerHigh = E3SurfaceVariant,
    surfaceContainerHighest = E3SurfaceContainerHighest,
    tertiaryContainer = E3SecondaryContainer,
    onTertiaryContainer = E3Ink,
    errorContainer = Color(0xFFFFEDEA),
    onErrorContainer = E3Error,
    inverseSurface = E3Ink,
    inverseOnSurface = E3Paper,
    inversePrimary = E3Terracotta,
    scrim = E3Ink,
)

/** Fraunces 600/700 — display, headlines, amounts (journal voice). */
val FrauncesFamily = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces_bold, FontWeight.Bold),
)

/** Newsreader 400/500/600 + italic 400 — body/UI serif per the E3 board. */
val NewsreaderFamily = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold),
)

val E3Typography = Typography(
    displayLarge = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 48.sp),
    displayMedium = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 42.sp),
    displaySmall = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineLarge = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = NewsreaderFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
)

/** 14dp card base; small = pill (×2 of base) for buttons/chips. */
val E3Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(28.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Motion tokens (FullApp spec §7.2): fade + 24dp lateral slide, 300 ms. */
object BrandMotion {
    const val NAV_DURATION_MS = 300
    const val COUNT_DURATION_MS = 600
    val NAV_SLIDE = 24.dp

    // Round 6 (M3 Expressive motion physics, research note 04): spatial
    // springs may overshoot slightly; effect springs (fade/opacity) stay
    // critically damped. Emulated on stable Compose springs rather than
    // taking a material3 1.4.0-alpha dependency.
    const val SPATIAL_DAMPING = 0.75f
    const val SPATIAL_STIFFNESS = 380f
    const val EFFECT_DAMPING = 1f
    const val EFFECT_STIFFNESS = 500f
}
