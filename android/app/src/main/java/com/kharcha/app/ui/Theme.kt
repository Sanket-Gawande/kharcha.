package com.kharcha.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kharcha.app.R

val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

/** Colours from the kharcha design (light and dark artboards). */
data class KColors(
    val ground: Color,
    val card: Color,
    val ink: Color,
    val sub: Color,
    val sub2: Color,
    val line: Color,
    val field: Color,
    val pill: Color,
    val violetText: Color,
    val violetChart: Color,
    val pastColumn: Color,
    val grid: Color,
    val track: Color,
    val paceLine: Color,
    val budgetTick: Color,
    val okBg: Color,
    val okInk: Color,
    val warnBg: Color,
    val warnInk: Color,
    val selectedBg: Color,
    val handle: Color,
    val dashed: Color,
    val categories: List<Color>,
    val otherCategory: Color,
    val dark: Boolean,
) {
    val violet = Color(0xFF6B2EF5)
    val onViolet = Color.White
    val onVioletMuted = Color(0xFFE4DAFF)
    val circleA = Color(0xFF7F49FF)
    val circleB = Color(0xFF5A20E0)
    val critical = Color(0xFFDC3C3D)

    fun categoryColor(index: Int): Color = when {
        index < 0 -> otherCategory
        index < categories.size -> categories[index]
        else -> {
            // Golden-angle steps keep each extra category's hue far from its neighbours.
            val hue = (17f + (index - categories.size) * 137.508f) % 360f
            if (dark) Color.hsl(hue, 0.72f, 0.62f) else Color.hsl(hue, 0.68f, 0.47f)
        }
    }
}

val LightColors = KColors(
    ground = Color(0xFFF5F3FA), card = Color(0xFFFFFFFF), ink = Color(0xFF15121D),
    sub = Color(0xFF6E6880), sub2 = Color(0xFF5E586E), line = Color(0xFFE7E3F0),
    field = Color(0xFFF5F3FA), pill = Color(0xFFECE8F5), violetText = Color(0xFF6B2EF5),
    violetChart = Color(0xFF6B2EF5), pastColumn = Color(0xFFC7B3FF), grid = Color(0xFFECE8F3),
    track = Color(0xFFF1EEF7), paceLine = Color(0xFFA9A3B8), budgetTick = Color(0xFF3B3548),
    okBg = Color(0xFFDDF5E3), okInk = Color(0xFF0B5D1E), warnBg = Color(0xFFFDE3E3), warnInk = Color(0xFFB42318),
    selectedBg = Color(0xFFF0EAFF), handle = Color(0xFFDAD5E6), dashed = Color(0xFFC9C2DA),
    categories = listOf(
        Color(0xFF257DE0), Color(0xFFF47230), Color(0xFF00B894), Color(0xFFF2A600),
        Color(0xFFEE7FAC), Color(0xFF008A17), Color(0xFF6A4CE2), Color(0xFFEC4647),
    ),
    otherCategory = Color(0xFF9A94A8), dark = false,
)

val DarkColors = KColors(
    ground = Color(0xFF0E0B15), card = Color(0xFF1A1624), ink = Color(0xFFF2EFF8),
    sub = Color(0xFFA49DB5), sub2 = Color(0xFFB3ACC3), line = Color(0xFF2C2639),
    field = Color(0xFF252033), pill = Color(0xFF221D2E), violetText = Color(0xFFA586FF),
    violetChart = Color(0xFF8A5CFF), pastColumn = Color(0xFF4E3A94), grid = Color(0xFF2A2436),
    track = Color(0xFF262031), paceLine = Color(0xFF6F6880), budgetTick = Color(0xFFE4E0EC),
    okBg = Color(0xFF14321D), okInk = Color(0xFF6BD58A), warnBg = Color(0xFF3A1718), warnInk = Color(0xFFFF8A80),
    selectedBg = Color(0xFF2A2145), handle = Color(0xFF3A3448), dashed = Color(0xFF4A4358),
    categories = listOf(
        Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05),
        Color(0xFFE24D8B), Color(0xFF0AAC23), Color(0xFF9887EF), Color(0xFFEB6263),
    ),
    otherCategory = Color(0xFF7D768E), dark = true,
)

val LocalK = staticCompositionLocalOf { LightColors }

/** Shorthand for the current palette. */
val K: KColors @Composable get() = LocalK.current

fun jakarta(size: TextUnit, weight: FontWeight = FontWeight.SemiBold, color: Color = Color.Unspecified, tracking: Float = 0f) =
    TextStyle(fontFamily = Jakarta, fontSize = size, fontWeight = weight, color = color, letterSpacing = tracking.em)

private fun Typography.withJakarta(): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = Jakarta), displayMedium = displayMedium.copy(fontFamily = Jakarta),
    displaySmall = displaySmall.copy(fontFamily = Jakarta), headlineLarge = headlineLarge.copy(fontFamily = Jakarta),
    headlineMedium = headlineMedium.copy(fontFamily = Jakarta), headlineSmall = headlineSmall.copy(fontFamily = Jakarta),
    titleLarge = titleLarge.copy(fontFamily = Jakarta), titleMedium = titleMedium.copy(fontFamily = Jakarta),
    titleSmall = titleSmall.copy(fontFamily = Jakarta), bodyLarge = bodyLarge.copy(fontFamily = Jakarta),
    bodyMedium = bodyMedium.copy(fontFamily = Jakarta), bodySmall = bodySmall.copy(fontFamily = Jakarta),
    labelLarge = labelLarge.copy(fontFamily = Jakarta), labelMedium = labelMedium.copy(fontFamily = Jakarta),
    labelSmall = labelSmall.copy(fontFamily = Jakarta),
)

@Composable
fun KharchaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val k = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = k.violetText, onPrimary = Color.White, background = k.ground, surface = k.card,
            onSurface = k.ink, onBackground = k.ink, surfaceContainerHigh = k.card, surfaceContainer = k.card,
            surfaceContainerLow = k.card, surfaceContainerHighest = k.field, onSurfaceVariant = k.sub,
            outline = k.line, secondaryContainer = k.selectedBg, primaryContainer = k.selectedBg,
        )
    } else {
        lightColorScheme(
            primary = k.violet, onPrimary = Color.White, background = k.ground, surface = k.card,
            onSurface = k.ink, onBackground = k.ink, surfaceContainerHigh = k.card, surfaceContainer = k.card,
            surfaceContainerLow = k.card, surfaceContainerHighest = k.field, onSurfaceVariant = k.sub,
            outline = k.line, secondaryContainer = k.selectedBg, primaryContainer = k.selectedBg,
        )
    }
    CompositionLocalProvider(LocalK provides k) {
        MaterialTheme(colorScheme = scheme, typography = Typography().withJakarta(), content = content)
    }
}

val Big = 34.sp
