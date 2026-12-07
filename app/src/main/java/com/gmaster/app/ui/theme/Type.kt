package com.gmaster.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val GmShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** More rounded, expressive geometry (Phase 12 style, available now). */
val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

/** Square, classic Holo corners. */
val HoloShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(1.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(3.dp),
)

/** Soft Windows 7 Aero corners. */
val AeroShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(7.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(13.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

val GmTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

/** Expressive: larger, rounder, display-like type. */
val ExpressiveTypography = GmTypography.copy(
    displaySmall = GmTypography.displaySmall.copy(
        fontSize = 40.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineMedium = GmTypography.headlineMedium.copy(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = GmTypography.headlineSmall.copy(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = GmTypography.titleLarge.copy(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = GmTypography.titleMedium.copy(
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = GmTypography.bodyMedium.copy(
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    labelLarge = GmTypography.labelLarge.copy(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = GmTypography.labelMedium.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
)

/** Holo: compact, denser system type. */
val HoloTypography = GmTypography.copy(
    displaySmall = GmTypography.displaySmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = GmTypography.headlineMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
    headlineSmall = GmTypography.headlineSmall.copy(fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = GmTypography.titleLarge.copy(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = GmTypography.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = GmTypography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = GmTypography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = GmTypography.labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = GmTypography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp),
)

/** Aero: slightly tighter desktop-like type. */
val AeroTypography = GmTypography.copy(
    headlineMedium = GmTypography.headlineMedium.copy(fontSize = 27.sp, lineHeight = 33.sp),
    headlineSmall = GmTypography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = GmTypography.titleLarge.copy(fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = GmTypography.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = GmTypography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = GmTypography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = GmTypography.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp),
)
