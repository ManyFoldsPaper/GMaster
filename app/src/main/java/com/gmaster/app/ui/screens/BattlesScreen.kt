package com.gmaster.app.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.PlannedBullet

@Composable
fun BattlesScreen(modifier: Modifier = Modifier) {
    PlannedPhaseScreen(
        phase = "PHASE 11",
        headline = "Tabeen vs Ira. Matthew vs ManyFolds.",
        description = "Pick any matchup and watch two coaches play with their own style, " +
            "strength and live commentary. Every move and every comment is tied to the " +
            "actual board. Battles run entirely offline.",
        planned = listOf(
            "Any pairing of the five coaches",
            "Independent difficulty and color selection",
            "Style-aware move selection at the chosen strength",
            "Context-aware commentary from both coaches",
            "Pause, step-through and speed controls",
            "Local battle history and resume after lifecycle events",
        ),
        icon = Icons.Outlined.Groups,
        modifier = modifier,
    ) {
        GmSectionCard(
            title = "The five styles",
            subtitle = "Distinct preferences, all bounded by engine accuracy.",
        ) {
            CoachId.entries.forEachIndexed { index, coach ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoachAvatar(coach = coach, size = 36)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = coach.displayName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = coach.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (index != CoachId.entries.lastIndex) {
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        GmSectionCard(
            title = "Example matchups",
            subtitle = "Requested in the project brief.",
        ) {
            PlannedBullet("Tabeen vs Ira")
            PlannedBullet("Matthew vs ManyFolds")
            PlannedBullet("Radit vs Tabeen")
            PlannedBullet("Ira vs ManyFolds")
        }
    }
}
