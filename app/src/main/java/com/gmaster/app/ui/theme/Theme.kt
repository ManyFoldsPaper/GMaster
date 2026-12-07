package com.gmaster.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.gmaster.app.domain.model.ThemeId

/** Structural identity, not just a palette. Components branch on this. */
enum class ThemeStyle {
    CHESS_COM,
    MATERIAL3,
    HOLO,
    AERO,
}

/** Non-Material colors and chrome that the app needs per theme. */
@Immutable
data class GMasterColors(
    val style: ThemeStyle,
    val boardLight: Color,
    val boardDark: Color,
    val boardLastMove: Color,
    val boardLegal: Color,
    val boardCheck: Color,
    val boardSelected: Color,
    val accent: Color,
    val accentSoft: Color,
    val subtleBorder: Color,
    val mutedText: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val topBarColor: Color,
    val onTopBarColor: Color,
    val topBarSubtitleColor: Color,
    val topBarBrush: Brush?,
    val bottomBarColor: Color,
    val onBottomBarColor: Color,
    val bottomBarBrush: Brush?,
    val navIndicatorColor: Color,
    val navSelectedColor: Color,
    val navUnselectedColor: Color,
    val backgroundBrush: Brush?,
    val cardTintA: Color,
    val cardTintB: Color,
    val cardTintC: Color,
    val cardBorderColor: Color,
)

val LocalGMasterColors = staticCompositionLocalOf {
    ThemeVisuals.ChessCom.gmaster
}

/** Everything that changes when the user picks a theme. */
@Immutable
data class ThemeVisuals(
    val scheme: androidx.compose.material3.ColorScheme,
    val gmaster: GMasterColors,
    val shapes: Shapes,
    val typography: Typography,
    val isDark: Boolean,
) {
    companion object {
        /**
         * Chess.com-inspired: a dark charcoal app shell around the green/cream board.
         * No Chess.com branding or assets are used.
         */
        val ChessCom = ThemeVisuals(
            scheme = darkColorScheme(
                primary = Color(0xFF81B64C),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF35502A),
                onPrimaryContainer = Color(0xFFD7EDBE),
                inversePrimary = Color(0xFF4F7A2C),
                secondary = Color(0xFFB8B6AF),
                onSecondary = Color(0xFF24231F),
                secondaryContainer = Color(0xFF3B3936),
                onSecondaryContainer = Color(0xFFEAE8E3),
                tertiary = Color(0xFFE0A94A),
                onTertiary = Color(0xFF2A1D00),
                tertiaryContainer = Color(0xFF4A3814),
                onTertiaryContainer = Color(0xFFFFE2AA),
                background = Color(0xFF302E2B),
                onBackground = Color(0xFFEDEBE6),
                surface = Color(0xFF262421),
                onSurface = Color(0xFFF2F0EC),
                surfaceVariant = Color(0xFF3B3936),
                onSurfaceVariant = Color(0xFFB8B5AE),
                surfaceTint = Color(0xFF81B64C),
                inverseSurface = Color(0xFFEDEBE6),
                inverseOnSurface = Color(0xFF302E2B),
                error = Color(0xFFFF6B5E),
                onError = Color(0xFF3A0905),
                errorContainer = Color(0xFF5C1A13),
                onErrorContainer = Color(0xFFFFD9D4),
                outline = Color(0xFF5C5953),
                outlineVariant = Color(0xFF44413D),
                scrim = Color.Black,
                surfaceBright = Color(0xFF3B3936),
                surfaceDim = Color(0xFF201F1D),
                surfaceContainerLowest = Color(0xFF1C1B19),
                surfaceContainerLow = Color(0xFF232220),
                surfaceContainer = Color(0xFF2A2825),
                surfaceContainerHigh = Color(0xFF33312D),
                surfaceContainerHighest = Color(0xFF3B3935),
            ),
            gmaster = GMasterColors(
                style = ThemeStyle.CHESS_COM,
                boardLight = Color(0xFFEEEED2),
                boardDark = Color(0xFF769656),
                boardLastMove = Color(0x66F7D774),
                boardLegal = Color(0x55FFFFFF),
                boardCheck = Color(0x88E35D5D),
                boardSelected = Color(0x99F7D774),
                accent = Color(0xFF81B64C),
                accentSoft = Color(0xFF35502A),
                subtleBorder = Color(0xFF44413D),
                mutedText = Color(0xFFA8A59F),
                heroStart = Color(0xFF23281D),
                heroEnd = Color(0xFF33461F),
                onHero = Color.White,
                topBarColor = Color(0xFF262421),
                onTopBarColor = Color(0xFFF2F0EC),
                topBarSubtitleColor = Color(0xFFA8A59F),
                topBarBrush = null,
                bottomBarColor = Color(0xFF262421),
                onBottomBarColor = Color(0xFFEDEBE6),
                bottomBarBrush = null,
                navIndicatorColor = Color.Transparent,
                navSelectedColor = Color(0xFF9BD35F),
                navUnselectedColor = Color(0xFF9C9993),
                backgroundBrush = null,
                cardTintA = Color(0xFF262421),
                cardTintB = Color(0xFF262421),
                cardTintC = Color(0xFF262421),
                cardBorderColor = Color(0xFF44413D),
            ),
            shapes = GmShapes,
            typography = GmTypography,
            isDark = true,
        )

        /**
         * Material 3 Expressive: warm cream canvas, mint/coral/sage tonal cards,
         * very round geometry and a colourful hero.
         */
        val MaterialExpressive = ThemeVisuals(
            scheme = lightColorScheme(
                primary = Color(0xFF006B5E),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFA6F2E4),
                onPrimaryContainer = Color(0xFF00201B),
                inversePrimary = Color(0xFF83D5C8),
                secondary = Color(0xFF9C4237),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFDAD3),
                onSecondaryContainer = Color(0xFF410001),
                tertiary = Color(0xFF4A6543),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFCCEBC3),
                onTertiaryContainer = Color(0xFF072106),
                background = Color(0xFFFBF7EE),
                onBackground = Color(0xFF1A1C19),
                surface = Color(0xFFFFFBF4),
                onSurface = Color(0xFF1A1C19),
                surfaceVariant = Color(0xFFDFE5DA),
                onSurfaceVariant = Color(0xFF43483F),
                surfaceTint = Color(0xFF006B5E),
                inverseSurface = Color(0xFF2F312D),
                inverseOnSurface = Color(0xFFF1F1EA),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002),
                outline = Color(0xFF73796E),
                outlineVariant = Color(0xFFC3C9BE),
                scrim = Color.Black,
                surfaceBright = Color(0xFFFFFBF4),
                surfaceDim = Color(0xFFE3E4DB),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFF7F3EA),
                surfaceContainer = Color(0xFFF1EEE5),
                surfaceContainerHigh = Color(0xFFECE8DF),
                surfaceContainerHighest = Color(0xFFE6E3DA),
            ),
            gmaster = GMasterColors(
                style = ThemeStyle.MATERIAL3,
                boardLight = Color(0xFFE8F0E6),
                boardDark = Color(0xFF54776A),
                boardLastMove = Color(0x66F2B8A0),
                boardLegal = Color(0x55303A35),
                boardCheck = Color(0x88D9544D),
                boardSelected = Color(0x99F2B8A0),
                accent = Color(0xFF006B5E),
                accentSoft = Color(0xFFA6F2E4),
                subtleBorder = Color(0xFFC3C9BE),
                mutedText = Color(0xFF4A5047),
                heroStart = Color(0xFF0B4F45),
                heroEnd = Color(0xFF2C8C7C),
                onHero = Color(0xFFFFF8EF),
                topBarColor = Color(0xFFFBF7EE),
                onTopBarColor = Color(0xFF1A1C19),
                topBarSubtitleColor = Color(0xFF43483F),
                topBarBrush = null,
                bottomBarColor = Color(0xFFFFFBF4),
                onBottomBarColor = Color(0xFF1A1C19),
                bottomBarBrush = null,
                navIndicatorColor = Color(0xFFA6F2E4),
                navSelectedColor = Color(0xFF006B5E),
                navUnselectedColor = Color(0xFF43483F),
                backgroundBrush = Brush.linearGradient(
                    listOf(
                        Color(0xFFFBF7EE),
                        Color(0xFFEAF3EC),
                        Color(0xFFFBEEE8),
                        Color(0xFFFBF7EE),
                    ),
                ),
                cardTintA = Color(0xFFCDEDE4),
                cardTintB = Color(0xFFFBDDD3),
                cardTintC = Color(0xFFDCE8D2),
                cardBorderColor = Color.Transparent,
            ),
            shapes = ExpressiveShapes,
            typography = ExpressiveTypography,
            isDark = false,
        )

        /** Android 4 / Holo: black content, blue action bar, square list cards. */
        val Android4 = ThemeVisuals(
            scheme = darkColorScheme(
                primary = Color(0xFF33B5E5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFF004B63),
                onPrimaryContainer = Color(0xFFB8EAFF),
                inversePrimary = Color(0xFF006688),
                secondary = Color(0xFF99CC00),
                onSecondary = Color(0xFF111F00),
                secondaryContainer = Color(0xFF2C3B00),
                onSecondaryContainer = Color(0xFFD7F29A),
                tertiary = Color(0xFFFFBB33),
                onTertiary = Color(0xFF261800),
                tertiaryContainer = Color(0xFF4A3400),
                onTertiaryContainer = Color(0xFFFFE0A6),
                background = Color(0xFF000000),
                onBackground = Color(0xFFEDEDED),
                surface = Color(0xFF1A1A1A),
                onSurface = Color(0xFFF2F2F2),
                surfaceVariant = Color(0xFF2E2E2E),
                onSurfaceVariant = Color(0xFFBDBDBD),
                surfaceTint = Color(0xFF33B5E5),
                inverseSurface = Color(0xFFEDEDED),
                inverseOnSurface = Color(0xFF1A1A1A),
                error = Color(0xFFFF6B6B),
                onError = Color(0xFF2A0000),
                errorContainer = Color(0xFF5C1414),
                onErrorContainer = Color(0xFFFFD6D6),
                outline = Color(0xFF5A5A5A),
                outlineVariant = Color(0xFF383838),
                scrim = Color.Black,
                surfaceBright = Color(0xFF3A3A3A),
                surfaceDim = Color(0xFF0A0A0A),
                surfaceContainerLowest = Color(0xFF050505),
                surfaceContainerLow = Color(0xFF121212),
                surfaceContainer = Color(0xFF1A1A1A),
                surfaceContainerHigh = Color(0xFF242424),
                surfaceContainerHighest = Color(0xFF2E2E2E),
            ),
            gmaster = GMasterColors(
                style = ThemeStyle.HOLO,
                boardLight = Color(0xFFD6DDE3),
                boardDark = Color(0xFF4F6B7A),
                boardLastMove = Color(0x6600A8D8),
                boardLegal = Color(0x66FFFFFF),
                boardCheck = Color(0x88FF5252),
                boardSelected = Color(0x8800A8D8),
                accent = Color(0xFF33B5E5),
                accentSoft = Color(0xFF00394A),
                subtleBorder = Color(0xFF3A3A3A),
                mutedText = Color(0xFFBDBDBD),
                heroStart = Color(0xFF003F52),
                heroEnd = Color(0xFF007A9E),
                onHero = Color.White,
                topBarColor = Color(0xFF33B5E5),
                onTopBarColor = Color.White,
                topBarSubtitleColor = Color(0xFFD6F4FF),
                topBarBrush = null,
                bottomBarColor = Color(0xFF0A0A0A),
                onBottomBarColor = Color(0xFFEDEDED),
                bottomBarBrush = null,
                navIndicatorColor = Color.Transparent,
                navSelectedColor = Color(0xFF33B5E5),
                navUnselectedColor = Color(0xFF9E9E9E),
                backgroundBrush = null,
                cardTintA = Color(0xFF1A1A1A),
                cardTintB = Color(0xFF1A1A1A),
                cardTintC = Color(0xFF1A1A1A),
                cardBorderColor = Color(0xFF3A3A3A),
            ),
            shapes = HoloShapes,
            typography = HoloTypography,
            isDark = true,
        )

        /**
         * Windows 7 Aero: sky-to-white desktop gradient, glossy blue title bar and a
         * taskbar-style navigation bar.
         */
        val Aero = ThemeVisuals(
            scheme = lightColorScheme(
                primary = Color(0xFF0A6FC2),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD6EBFF),
                onPrimaryContainer = Color(0xFF003A66),
                inversePrimary = Color(0xFF8CC9FF),
                secondary = Color(0xFF2E9BD6),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFDDF3FF),
                onSecondaryContainer = Color(0xFF00344A),
                tertiary = Color(0xFF0F7B6C),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFC4F2E9),
                onTertiaryContainer = Color(0xFF00201C),
                background = Color(0xFFE7F4FC),
                onBackground = Color(0xFF17232C),
                surface = Color(0xF2FFFFFF),
                onSurface = Color(0xFF17232C),
                surfaceVariant = Color(0xFFDFEDF7),
                onSurfaceVariant = Color(0xFF4A5A66),
                surfaceTint = Color(0xFF0A6FC2),
                inverseSurface = Color(0xFF2B3944),
                inverseOnSurface = Color(0xFFEDF5FB),
                error = Color(0xFFB3261E),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002),
                outline = Color(0xFF8FAFC4),
                outlineVariant = Color(0xFFB9D8EA),
                scrim = Color.Black,
                surfaceBright = Color.White,
                surfaceDim = Color(0xFFD2E7F4),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xF7F9FDFE),
                surfaceContainer = Color(0xF2EEF7FD),
                surfaceContainerHigh = Color(0xF2E6F2FA),
                surfaceContainerHighest = Color(0xF2DCEBF5),
            ),
            gmaster = GMasterColors(
                style = ThemeStyle.AERO,
                boardLight = Color(0xFFEAF4FB),
                boardDark = Color(0xFF6FA8C9),
                boardLastMove = Color(0x66A8E6FF),
                boardLegal = Color(0x55305060),
                boardCheck = Color(0x88E35D5D),
                boardSelected = Color(0x995BC8E8),
                accent = Color(0xFF0A6FC2),
                accentSoft = Color(0xFFD6EBFF),
                subtleBorder = Color(0xFF9CC4DF),
                mutedText = Color(0xFF4A5A66),
                heroStart = Color(0xFF005A9E),
                heroEnd = Color(0xFF2E9BD6),
                onHero = Color.White,
                topBarColor = Color(0xFF0A5FA8),
                onTopBarColor = Color.White,
                topBarSubtitleColor = Color(0xFFD8EEFF),
                topBarBrush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF0B4F8A),
                        Color(0xFF1E7FC4),
                        Color(0xFF63BDE9),
                    ),
                ),
                bottomBarColor = Color(0xFF0A5FA8),
                onBottomBarColor = Color.White,
                bottomBarBrush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF1568A8),
                        Color(0xFF0D4F86),
                    ),
                ),
                navIndicatorColor = Color(0x44FFFFFF),
                navSelectedColor = Color.White,
                navUnselectedColor = Color(0xFFD8EEFF),
                backgroundBrush = Brush.verticalGradient(
                    listOf(
                        Color(0xFFC7E6F8),
                        Color(0xFFEFF8FF),
                        Color(0xFFD8EDF9),
                    ),
                ),
                cardTintA = Color(0xF2FFFFFF),
                cardTintB = Color(0xF2FFFFFF),
                cardTintC = Color(0xF2FFFFFF),
                cardBorderColor = Color(0xFF9CC4DF),
            ),
            shapes = AeroShapes,
            typography = AeroTypography,
            isDark = false,
        )

        fun forId(themeId: ThemeId): ThemeVisuals = when (themeId) {
            ThemeId.CHESS_COM -> ChessCom
            ThemeId.MATERIAL_EXPRESSIVE -> MaterialExpressive
            ThemeId.ANDROID_4 -> Android4
            ThemeId.AERO -> Aero
        }
    }
}

/**
 * Applies the selected theme to the entire app: Material colors, chess board palette,
 * shapes, typography, chrome and background. Selection is saved by SettingsRepository
 * and applied immediately.
 */
@Composable
fun GMasterTheme(
    themeId: ThemeId = ThemeId.CHESS_COM,
    content: @Composable () -> Unit,
) {
    val visuals = ThemeVisuals.forId(themeId)
    val context = LocalContext.current
    val view = LocalView.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        // Aero is a light Material theme but its chrome is glossy dark blue, so it
        // needs light system-bar icons like the dark themes.
        val lightSystemIcons = visuals.isDark || visuals.gmaster.style == ThemeStyle.AERO
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !lightSystemIcons
            isAppearanceLightNavigationBars = !lightSystemIcons
        }
    }

    val rootBrush = visuals.gmaster.backgroundBrush
        ?: Brush.verticalGradient(listOf(visuals.scheme.background, visuals.scheme.background))

    CompositionLocalProvider(LocalGMasterColors provides visuals.gmaster) {
        MaterialTheme(
            colorScheme = visuals.scheme,
            typography = visuals.typography,
            shapes = visuals.shapes,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(rootBrush),
            ) {
                content()
            }
        }
    }
}
