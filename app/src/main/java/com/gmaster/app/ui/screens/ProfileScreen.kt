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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gmaster.app.data.db.AssessmentRecordEntity
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.viewmodel.ProfileViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GmSectionCard(
            title = state.playerName,
            subtitle = "Local player profile",
            trailing = { StatusBadge(text = "OFFLINE") },
        ) {
            if (state.estimateElo > 0) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${state.estimateElo}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "  estimated",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Text(
                    text = "Likely range ${state.estimateLow}–${state.estimateHigh}. " +
                        "A practice estimate, never presented as a FIDE rating.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                InfoBanner(
                    title = "No assessment yet",
                    body = "Complete the first-launch assessment to set a starting level.",
                )
            }
        }

        GmSectionCard(
            title = "Assessment history",
            subtitle = "Every estimate is kept so progress is auditable.",
        ) {
            if (state.history.isEmpty()) {
                Text(
                    text = "Nothing recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.history.forEachIndexed { index, record ->
                    HistoryRow(record = record, isLatest = index == 0)
                    if (index != state.history.lastIndex) {
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        Text(
            text = "All assessments are stored in the local database. Uninstalling the " +
                "app deletes them.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryRow(record: AssessmentRecordEntity, isLatest: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${record.estimateElo}  (${record.lowElo}–${record.highElo})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                text = formatDate(record.completedAt) + " · " +
                    "${record.puzzleCorrect}/${record.puzzleTotal} tactics · " +
                    "%.1f game points".format(record.gameScoreTenths / 10.0),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusBadge(text = if (record.mode == "REASSESS") "Reassessment" else "Initial")
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(millis))
