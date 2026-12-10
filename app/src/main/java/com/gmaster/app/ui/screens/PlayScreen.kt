package com.gmaster.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.TimeControl
import com.gmaster.app.ui.components.CoachChoiceCard
import com.gmaster.app.ui.components.CoachProfileDialog
import com.gmaster.app.ui.components.GmDropdown
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.StatusBadge

@Composable
fun PlayScreen(
    settings: UserSettings,
    onCoachSelected: (CoachId) -> Unit,
    onDifficultySelected: (Difficulty) -> Unit,
    onTimeControlSelected: (TimeControl) -> Unit,
    onEngineOpponentChanged: (Boolean) -> Unit,
    onPlayerSideChanged: (Side) -> Unit,
    onStartGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var profileCoach by remember { mutableStateOf<CoachId?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Button(
            onClick = onStartGame,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (settings.engineOpponent) {
                    "Play vs Stockfish · ${settings.defaultDifficulty.label} · " +
                        if (settings.playerSide == Side.WHITE) "White" else "Black"
                } else {
                    "Start a local game"
                },
            )
        }

        Text(
            text = "Choose your opponent and game settings. Your choices are saved as defaults.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        GmSectionCard(
            title = "Game mode",
            subtitle = "Stockfish runs offline on this device. No internet permission.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.engineOpponent,
                    onClick = { onEngineOpponentChanged(true) },
                    label = { Text("Play Stockfish") },
                )
                FilterChip(
                    selected = !settings.engineOpponent,
                    onClick = { onEngineOpponentChanged(false) },
                    label = { Text("Two players") },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (settings.engineOpponent) {
                    "The bundled engine answers at the chosen strength, and the small " +
                        "evaluation readout is its real search."
                } else {
                    "Both sides are yours. Legal moves, clocks, undo and PGN export work " +
                        "without starting the engine."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (settings.engineOpponent) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Your side",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.playerSide == Side.WHITE,
                        onClick = { onPlayerSideChanged(Side.WHITE) },
                        label = { Text("White") },
                    )
                    FilterChip(
                        selected = settings.playerSide == Side.BLACK,
                        onClick = { onPlayerSideChanged(Side.BLACK) },
                        label = { Text("Black") },
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (settings.playerSide == Side.BLACK) {
                        "Stockfish opens as White. The board starts from Black's view."
                    } else {
                        "You move first. The board starts from White's view."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        GmSectionCard(
            title = "Coach",
            subtitle = "Personality changes the voice, never the chess truth.",
        ) {
            CoachId.entries.forEachIndexed { index, coach ->
                CoachChoiceCard(
                    coach = coach,
                    selected = settings.defaultCoach == coach,
                    onClick = { onCoachSelected(coach) },
                    onShowProfile = { profileCoach = coach },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (index != CoachId.entries.lastIndex) {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        GmSectionCard(
            title = "Opponent strength",
            subtitle = "16 levels. Sub-1320 uses bounded weakening, not random blunders.",
        ) {
            GmDropdown(
                label = "Difficulty",
                selectedText = settings.defaultDifficulty.label,
                options = Difficulty.entries,
                optionText = { it.label },
                onSelected = onDifficultySelected,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        GmSectionCard(
            title = "Time control",
            subtitle = "The clock starts on the first move. This build uses no increment.",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeControl.entries.forEach { timeControl ->
                    FilterChip(
                        selected = settings.defaultTimeControl == timeControl,
                        onClick = { onTimeControlSelected(timeControl) },
                        label = { Text(timeControl.label) },
                    )
                }
            }
        }

        GmSectionCard(
            title = "Current setup",
            subtitle = "Saved automatically.",
            trailing = { StatusBadge(text = "Defaults") },
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = settings.defaultCoach.displayName,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = settings.defaultDifficulty.label,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = settings.defaultTimeControl.label,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = settings.defaultCoach.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        InfoBanner(
            title = "Bundled Stockfish",
            body = "The app ships a real Stockfish build plus its neural network. The first " +
                "engine game copies the 94 MB network into app storage, which can take a " +
                "few seconds. Difficulty 100 uses a bounded weakening ladder; 2700 plays " +
                "at full strength. Ratings are provisional and not yet self-play calibrated.",
        )
    }

    profileCoach?.let { coach ->
        CoachProfileDialog(coach = coach, onDismiss = { profileCoach = null })
    }
}
