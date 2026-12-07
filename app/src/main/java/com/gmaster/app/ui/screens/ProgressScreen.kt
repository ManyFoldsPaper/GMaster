package com.gmaster.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.PlannedBullet
import com.gmaster.app.ui.components.StatusBadge

@Composable
fun ProgressScreen(
    gameCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Measured improvement, stored locally. No invented ratings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StatusBadge(text = "PHASES 6, 9 & 10")

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile(
                label = "Estimated strength",
                value = "—",
                note = "Assessment in Phase 6",
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Games played",
                value = gameCount.toString(),
                note = "Real database count",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile(
                label = "Puzzle accuracy",
                value = "—",
                note = "Puzzles in Phase 7",
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Lessons complete",
                value = "—",
                note = "Learn in Phase 8",
                modifier = Modifier.weight(1f),
            )
        }

        InfoBanner(
            title = if (gameCount == 0) "No games analyzed yet" else "$gameCount games saved locally",
            body = if (gameCount == 0) {
                "Game history is empty. Play a local game and its PGN will be stored here. " +
                    "Real accuracy and improvement trends arrive with the engine in Phase 3."
            } else {
                "Finished games are stored on this device with full PGN. Engine review, " +
                    "accuracy and weakness trends arrive in Phase 3 and later."
            },
            icon = Icons.Outlined.Insights,
        )

        GmSectionCard(
            title = "What will be tracked",
            subtitle = "Across games, puzzles and lessons.",
        ) {
            PlannedBullet("Estimated playing strength and its history")
            PlannedBullet("Tactical weaknesses such as forks, pins and missed mates")
            PlannedBullet("Opening and endgame problem areas")
            PlannedBullet("Blunder frequency and missed opportunities")
            PlannedBullet("Puzzle performance and lesson completion")
            PlannedBullet("A personalized, adaptive training plan")
        }

        GmSectionCard(
            title = "Privacy by default",
            subtitle = "No account, no cloud, no analytics.",
        ) {
            Text(
                text = "Your profile, games and training data live in a local Room database. " +
                    "Export/import will use Android's file picker so you remain in control.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
