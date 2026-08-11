package com.aviel.hometasks.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.aviel.hometasks.R

/** Heebo — נבנה במיוחד לעברית ומשתלב עם Roboto בלטינית */
val Heebo = FontFamily(
    Font(R.font.heebo_light, FontWeight.Light),
    Font(R.font.heebo_regular, FontWeight.Normal),
    Font(R.font.heebo_medium, FontWeight.Medium),
    Font(R.font.heebo_semibold, FontWeight.SemiBold),
    Font(R.font.heebo_bold, FontWeight.Bold)
)

private val lineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: Double = 0.0
) = TextStyle(
    fontFamily = Heebo,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = letterSpacing.sp,
    lineHeightStyle = lineHeightStyle
)

/**
 * סקאלה אקספרסיבית: כותרות גדולות ומודגשות, גוף טקסט נשימתי.
 * גדלי הגוף מעט גדולים מברירת המחדל כי עברית קשה יותר לקריאה בקטן.
 */
val AppTypography = Typography(
    displaySmall = style(38, 46, FontWeight.Bold, (-0.5)),
    headlineLarge = style(32, 40, FontWeight.Bold, (-0.4)),
    headlineMedium = style(27, 34, FontWeight.Bold, (-0.3)),
    headlineSmall = style(23, 30, FontWeight.SemiBold),
    titleLarge = style(21, 28, FontWeight.SemiBold),
    titleMedium = style(17, 24, FontWeight.SemiBold),
    titleSmall = style(15, 21, FontWeight.SemiBold),
    bodyLarge = style(16, 25, FontWeight.Normal),
    bodyMedium = style(15, 22, FontWeight.Normal),
    bodySmall = style(13, 19, FontWeight.Normal),
    labelLarge = style(14, 19, FontWeight.Medium, 0.1),
    labelMedium = style(12, 16, FontWeight.Medium, 0.2),
    labelSmall = style(11, 15, FontWeight.Medium, 0.3)
)
