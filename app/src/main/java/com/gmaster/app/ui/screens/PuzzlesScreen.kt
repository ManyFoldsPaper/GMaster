package com.gmaster.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.puzzle.PuzzleCategory
import com.gmaster.app.ui.components.ChessBoard
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.viewmodel.PuzzleDashboardUi
import com.gmaster.app.ui.viewmodel.PuzzlePlayStatus
import com.gmaster.app.ui.viewmodel.PuzzlePlayUi
import com.gmaster.app.ui.viewmodel.PuzzleViewModel

@Composable
fun PuzzlesScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: PuzzleViewModel = viewModel(factory = PuzzleViewModel.factory(container))
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val play by viewModel.play.collectAsStateWithLifecycle()

    BackHandler(enabled = play != null) { viewModel.exit() }

    if (play != null) {
        PuzzlePlayContent(
            ui = play!!,
            viewModel = viewModel,
            modifier = modifier,
        )
    } else {
        PuzzleDashboardContent(
            dashboard = dashboard,
            onCategory = viewModel::selectCategory,
            onStart = viewModel::startRecommended,
            onPlay = viewModel::startPuzzle,
            modifier = modifier,
        )
    }
}

@Composable
private fun PuzzleDashboardContent(
    dashboard: PuzzleDashboardUi,
    onCategory: (PuzzleCategory?) -> Unit,
    onStart: () -> Unit,
    onPlay: (com.gmaster.app.domain.puzzle.Puzzle) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (dashboard.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LinearProgressIndicator(modifier = Modifier.width(160.dp))
                Spacer(Modifier.height(12.dp))
                Text("Loading verified puzzles…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 8.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GmSectionCard(
                title = "Puzzle trainer",
                subtitle = "Offline. Every line replayed by the rules engine.",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${dashboard.stats.rating}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Puzzle rating",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        StatusBadge(text = "PHASE 7 · VERIFIED")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${dashboard.puzzles.size} puzzles · 16 motifs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Solved",
                        value = dashboard.stats.solved.toString(),
                        note = "total solves",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Streak",
                        value = "${dashboard.stats.currentStreakDays}d",
                        note = "best ${dashboard.stats.bestStreakDays}d",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Due",
                        value = dashboard.stats.dueCount.toString(),
                        note = "reviews",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = dashboard.recommendation != null,
                ) {
                    Text(
                        if (dashboard.stats.attempted == 0) "Start training" else "Continue training",
                    )
                }
            }
        }

        item {
            Text(
                text = "Motif",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = dashboard.selectedCategory == null,
                        onClick = { onCategory(null) },
                        label = { Text("All") },
                    )
                }
                items(PuzzleCategory.entries) { category ->
                    FilterChip(
                        selected = dashboard.selectedCategory == category,
                        onClick = { onCategory(category) },
                        label = { Text(category.title) },
                    )
                }
            }
        }

        dashboard.recommendation?.let { recommendation ->
            item {
                GmSectionCard(
                    title = "Next up",
                    subtitle = "${recommendation.category.title} · rated ${recommendation.rating}",
                ) {
                    Text(
                        text = recommendation.category.objective,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (recommendation.setupSan.isNotBlank()) {
                            "Opponent played ${recommendation.setupSan}. You are " +
                                recommendation.solverSide.displayName.lowercase() + "."
                        } else {
                            "${recommendation.solverSide.displayName} to move."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoachIdRotation(recommendation.coachIndex)
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { onPlay(recommendation) }) { Text("Solve") }
                    }
                }
            }
        }

        item {
            Text(
                text = "Categories",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        items(dashboard.categories) { summary ->
            CategoryRow(
                summary = summary,
                onClick = {
                    onCategory(summary.category)
                    onStart()
                },
            )
        }

        item {
            InfoBanner(
                title = "Verified, not scraped at runtime",
                body = "The bundled set comes from the CC0 Lichess puzzle database. " +
                    "Each line was replayed on import, checked with Stockfish, and is " +
                    "re-validated by this app's own rules engine in the test suite.",
                icon = Icons.Outlined.Extension,
            )
        }
    }
}

@Composable
private fun CoachIdRotation(index: Int) {
    val coach = com.gmaster.app.domain.model.CoachId.entries[
        index % com.gmaster.app.domain.model.CoachId.entries.size
    ]
    Row(verticalAlignment = Alignment.CenterVertically) {
        CoachAvatar(coach = coach, size = 30)
        Spacer(Modifier.width(6.dp))
        Text(
            text = coach.displayName,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun CategoryRow(
    summary: com.gmaster.app.ui.viewmodel.CategorySummary,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = summary.category.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (summary.due > 0) {
                    StatusBadge(text = "${summary.due} due")
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "${summary.solved}/${summary.total}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = {
                    if (summary.total == 0) 0f else summary.solved.toFloat() / summary.total
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun PuzzlePlayContent(
    ui: PuzzlePlayUi,
    viewModel: PuzzleViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoachAvatar(coach = ui.coach, size = 36)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ui.puzzle.category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${ui.orientation.displayName} to move · ${ui.puzzle.category.objective}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(
                text = when (ui.status) {
                    PuzzlePlayStatus.PLAYING -> "RATED ${ui.puzzle.rating}"
                    PuzzlePlayStatus.SOLVED -> "SOLVED"
                    PuzzlePlayStatus.REVEALED -> "SOLUTION"
                },
            )
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = viewModel::exit) { Text("Exit") }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight)
            val squares = androidx.compose.runtime.remember(ui.squares) { ui.squares }
            ChessBoard(
                squares = squares,
                orientation = ui.orientation,
                selected = ui.selected,
                legalTargets = ui.legalTargets,
                movableSquares = ui.movableSquares,
                lastMove = ui.lastMove,
                checkSquare = ui.checkSquare,
                enabled = ui.enabled,
                onSquareTap = viewModel::onSquareTap,
                modifier = Modifier.size(side),
            )
        }

        FeedbackStrip(ui = ui)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = viewModel::hint,
                enabled = ui.status == PuzzlePlayStatus.PLAYING &&
                    !ui.awaitingReply &&
                    ui.hintsUsed < 2,
                modifier = Modifier.weight(1f),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (ui.hintsUsed >= 2) "Hinted" else "Hint")
            }
            OutlinedButton(
                onClick = viewModel::retry,
                modifier = Modifier.weight(1f),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Retry")
            }
            OutlinedButton(
                onClick = viewModel::showSolution,
                enabled = ui.status == PuzzlePlayStatus.PLAYING,
                modifier = Modifier.weight(1f),
            ) {
                Text("Solution")
            }
        }
    }

    if (ui.showResult) {
        PuzzleResultSheet(ui = ui, viewModel = viewModel)
    }
    if (ui.pendingPromotion != null) {
        PromotionDialog(
            onChoose = viewModel::choosePromotion,
            onCancel = viewModel::cancelPromotion,
        )
    }
}

@Composable
private fun FeedbackStrip(ui: PuzzlePlayUi) {
    val error = ui.feedbackIsError
    val accent = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp, max = 86.dp),
        shape = MaterialTheme.shapes.medium,
        color = if (error) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoachAvatar(coach = ui.coach, size = 30)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        ui.hint != null -> "Hint ${ui.hintsUsed} of 2"
                        ui.awaitingReply -> "Opponent replies…"
                        ui.status == PuzzlePlayStatus.SOLVED -> "Verified"
                        ui.status == PuzzlePlayStatus.REVEALED -> "Solution shown"
                        error -> "Not the move"
                        else -> ui.coach.displayName
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
                Text(
                    text = ui.feedback ?: ui.hint ?: ui.coachLine,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PuzzleResultSheet(ui: PuzzlePlayUi, viewModel: PuzzleViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = viewModel::dismissResult,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoachAvatar(coach = ui.coach, size = 40)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ui.status == PuzzlePlayStatus.SOLVED) "Solved" else "Solution",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = ui.puzzle.category.title + " · rated ${ui.puzzle.rating}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ui.ratingDelta?.let { delta ->
                    Text(
                        text = if (delta >= 0) "+$delta" else "$delta",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (delta >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(
                text = ui.coachLine,
                style = MaterialTheme.typography.bodyMedium,
            )
            HorizontalDivider()
            Text(
                text = ui.explanation.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Verified line: ${ui.solutionLine}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = viewModel::retry,
                    modifier = Modifier.weight(1f),
                ) { Text("Retry") }
                Button(
                    onClick = viewModel::nextPuzzle,
                    modifier = Modifier.weight(1f),
                ) { Text("Next puzzle") }
            }
        }
    }
}

@Composable
private fun PromotionDialog(
    onChoose: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Promote to") },
        text = {
            Column {
                listOf(
                    5 to "Queen",
                    4 to "Rook",
                    3 to "Bishop",
                    2 to "Knight",
                ).forEach { (type, label) ->
                    TextButton(
                        onClick = { onChoose(type) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        },
    )
}
