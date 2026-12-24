package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

/** Brand heritage typeface preserved from the existing Restoran Wawasan identity. It has one weight. */
val UncialAntiquaFontFamily = FontFamily(
    Font(R.font.uncial_antiqua, FontWeight.Normal),
)

/** The typeface of the app. Each weight is a file of its own, because Android 7 cannot read a variable font. */
val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
)

/** Monospace typeface reserved for RW and QT numbers and other codes. It has one weight. */
val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
)

private fun sans(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.em,
)

private fun brand(size: Int, line: Int) = TextStyle(
    fontFamily = UncialAntiquaFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = line.sp,
)

/** The four sizes of a number: in a row, in a card, at the top of a sheet, and the one number of a page. */
enum class FigureSize(val sp: TextUnit) {
    SMALL(16.sp),
    MEDIUM(24.sp),
    LARGE(32.sp),
    HERO(52.sp),
}

/** Every number that counts: a time, a day, a sum. The digits have one width, so nothing jumps when it changes. */
fun figure(size: FigureSize): TextStyle = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = size.sp,
    lineHeight = size.sp * 1.15f,
    letterSpacing = (-0.03).em,
    fontFeatureSettings = "tnum",
)

/** A code inside a sentence or a row: an RW or QT number, a company code. */
fun TextStyle.asCode(): TextStyle = copy(fontFamily = JetBrainsMonoFontFamily)

/** Titles have three steps: the page (headlineLarge, or headlineMedium below another page), the section (titleLarge) and the row (titleMedium). */
val WawasanTypography = Typography(
    displayLarge = brand(36, 44),
    displayMedium = brand(28, 36),
    displaySmall = brand(24, 32),
    headlineLarge = sans(28, 36, FontWeight.Bold, -0.02),
    headlineMedium = sans(24, 32, FontWeight.Bold, -0.015),
    headlineSmall = sans(20, 28, FontWeight.Bold, -0.01),
    titleLarge = sans(20, 28, FontWeight.Bold, -0.01),
    titleMedium = sans(16, 24, FontWeight.SemiBold),
    titleSmall = sans(14, 20, FontWeight.SemiBold),
    bodyLarge = sans(16, 24, FontWeight.Medium),
    bodyMedium = sans(14, 20, FontWeight.Medium),
    bodySmall = sans(13, 18, FontWeight.Medium),
    labelLarge = sans(15, 20, FontWeight.Bold),
    labelMedium = sans(12, 16, FontWeight.SemiBold),
    labelSmall = sans(11, 14, FontWeight.SemiBold),
)
