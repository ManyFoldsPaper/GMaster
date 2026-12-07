package com.gmaster.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.gmaster.app.R

enum class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val inBottomBar: Boolean,
) {
    HOME("home", R.string.nav_home, Icons.Outlined.Home, inBottomBar = true),
    PLAY("play", R.string.nav_play, Icons.Outlined.PlayArrow, inBottomBar = true),
    PUZZLES("puzzles", R.string.nav_puzzles, Icons.Outlined.Extension, inBottomBar = true),
    LEARN("learn", R.string.nav_learn, Icons.Outlined.School, inBottomBar = true),
    BATTLES("battles", R.string.nav_battles, Icons.Outlined.Groups, inBottomBar = false),
    PROGRESS("progress", R.string.nav_progress, Icons.Outlined.Insights, inBottomBar = true),
    SETTINGS("settings", R.string.nav_settings, Icons.Outlined.Settings, inBottomBar = false),
    ;

    companion object {
        fun fromRoute(route: String?): Destination =
            entries.firstOrNull { it.route == route } ?: HOME
    }
}

/** Routes that are not bottom-bar destinations. */
object Routes {
    const val GAME = "game"
    const val PROFILE = "profile"
}
