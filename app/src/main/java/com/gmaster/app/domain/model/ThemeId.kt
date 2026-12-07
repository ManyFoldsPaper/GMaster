package com.gmaster.app.domain.model

/**
 * Visual themes. Every theme now styles the whole app: Material palette, board,
 * shapes and system bars. Theme-specific motion/glass detail remains Phase 12 work.
 */
enum class ThemeId(
    val displayName: String,
    val description: String,
    val implemented: Boolean,
) {
    CHESS_COM(
        displayName = "Chess.com Default",
        description = "Clean, green, chess-first. The default GMaster look.",
        implemented = true,
    ),
    MATERIAL_EXPRESSIVE(
        displayName = "Material 3 Expressive",
        description = "Bold type, dynamic color, springy motion.",
        implemented = true,
    ),
    ANDROID_4(
        displayName = "Android 4 / Holo",
        description = "Square corners, grey palette, classic Holo menus.",
        implemented = true,
    ),
    AERO(
        displayName = "Windows 7 Aero",
        description = "Glass panels, frosted surfaces, window motion.",
        implemented = true,
    ),
}
