package com.gmaster.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.StatusBadge

private val puzzleCategories = listOf(
    "Mate in 1",
    "Mate in 2",
    "Mate in 3",
    "Forks",
    "Pins",
    "Skewers",
    "Discovered attacks",
    "Deflections",
    "Remove the defender",
    "Sacrifices",
    "Defensive tactics",
    "Endgame technique",
    "Positional puzzles",
    "Opening traps",
    "Advanced calculation",
    "Grandmaster positions",
)

@Composable
fun PuzzlesScreen(modifier: Modifier = Modifier) {
    PlannedPhaseScreen(
        phase = "PHASE 7",
        headline = "Verified tactics, not random positions",
        description = "Every puzzle will be replayed and validated by the in-app rules " +
            "engine and Stockfish before it ships. Solutions, hints and explanations are " +
            "checked; unsolvable positions are rejected.",
        planned = listOf(
            "A substantial offline database with 16 motif categories",
            "Move validation, hints, explanations and retry",
            "Coach rotation across all five personalities",
            "Progress, streaks and spaced repetition",
            "Adaptive difficulty based on your results",
            "Validated optional puzzle packs without requiring a network",
        ),
        icon = Icons.Outlined.Extension,
        modifier = modifier,
    ) {
        GmSectionCard(
            title = "Planned categories",
            subtitle = "The full breadth requested, organized for training.",
        ) {
            puzzleCategories.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { category ->
                        StatusBadge(text = category, modifier = Modifier.weight(1f))
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        GmSectionCard(
            title = "Coach rotation",
            subtitle = "Five voices, one verified solution.",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoachId.entries.forEach { coach ->
                    CoachAvatar(coach = coach, size = 34)
                    Spacer(Modifier.width(6.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Phase 7",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
