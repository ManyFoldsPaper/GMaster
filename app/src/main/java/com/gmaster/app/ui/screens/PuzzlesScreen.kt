package com.gmaster.app.ui.screens

import androidx.activity.compose.BackHandler
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gmaster.app.data.audio.LocalSoundEffects
import com.gmaster.app.data.audio.SoundCue
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.puzzle.PuzzleCategory
import com.gmaster.app.ui.components.ChessBoard
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.theme.LocalGMasterColors
import com.gmaster.app.ui.viewmodel.PuzzleDashboardUi
import com.gmaster.app.ui.viewmodel.PuzzlePlayStatus
import com.gmaster.app.ui.viewmodel.PuzzlePlayUi
import com.gmaster.app.ui.viewmodel.PuzzleViewModel

@Composable
fun PuzzlesScreen(
    container: AppContainer,
    settings: UserSettings,
    modifier: Modifier = Modifier,
) {
    val viewModel: PuzzleViewModel = viewModel(factory = PuzzleViewModel.factory(container))
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val play by viewModel.play.collectAsStateWithLifecycle()
    val sound = LocalSoundEffects.current
    val view = LocalView.current
    var previousPuzzle by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var previousSteps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
    var previousWrong by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
    var previousStatus by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<PuzzlePlayStatus?>(null) }

    androidx.compose.runtime.LaunchedEffect(
        play?.puzzle?.id,
        play?.appliedSteps,
        play?.wrongAttempts,
        play?.status,
    ) {
        val ui = play ?: run {
            previousPuzzle = null
            previousSteps = 0
            previousWrong = 0
            previousStatus = null
            return@LaunchedEffect
        }
        if (previousPuzzle != ui.puzzle.id) {
            previousPuzzle = ui.puzzle.id
            previousSteps = ui.appliedSteps
            previousWrong = ui.wrongAttempts
            previousStatus = ui.status
            return@LaunchedEffect
        }
        if (ui.wrongAttempts > previousWrong) {
            sound?.play(SoundCue.ERROR)
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            }
        }
        if (ui.appliedSteps > previousSteps) {
            sound?.play(
                if (ui.checkSquare != Sq.NONE) SoundCue.CHECK else SoundCue.MOVE,
            )
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        if (ui.status == PuzzlePlayStatus.SOLVED && previousStatus != PuzzlePlayStatus.SOLVED) {
            sound?.play(SoundCue.SUCCESS)
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        }
        previousSteps = ui.appliedSteps
        previousWrong = ui.wrongAttempts
        previousStatus = ui.status
    }

    BackHandler(enabled = play != null) {
        sound?.play(SoundCue.TAP)
        viewModel.exit()
    }

    if (play != null) {
        PuzzlePlayContent(
            ui = play!!,
            viewModel = viewModel,
            modifier = modifier,
        )
    } else {
        PuzzleDashboardContent(
            dashboard = dashboard,
            onCategory = {
                sound?.play(SoundCue.TAP)
                viewModel.selectCategory(it)
            },
            onStart = {
                sound?.play(SoundCue.START)
                viewModel.startRecommended()
            },
            onPlay = {
                sound?.play(SoundCue.START)
                viewModel.startPuzzle(it)
            },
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
            val gm = LocalGMasterColors.current
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(listOf(gm.heroStart, gm.heroEnd)),
                    )
                    .padding(18.dp),
            ) {
                Text(
                    text = "♞",
                    fontSize = 150.sp,
                    color = gm.onHero.copy(alpha = 0.07f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 26.dp, y = (-34).dp),
                )
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = gm.onHero.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "OFFLINE TACTICS",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = gm.onHero,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${dashboard.puzzles.size} puzzles · 16 motifs",
                            style = MaterialTheme.typography.labelSmall,
                            color = gm.onHero.copy(alpha = 0.72f),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${dashboard.stats.rating}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = gm.onHero,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "puzzle rating",
                            style = MaterialTheme.typography.bodyMedium,
                            color = gm.onHero.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        PuzzleHeroStat("${dashboard.stats.solved}", "Solved")
                        PuzzleHeroStat("${dashboard.stats.currentStreakDays}d", "Streak")
                        PuzzleHeroStat("${dashboard.stats.dueCount}", "Due")
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onStart,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = dashboard.recommendation != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gm.accent,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            if (dashboard.stats.attempted == 0) "Start training" else "Continue training",
                        )
                    }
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
                    subtitle = "Recommended for your rating · ${recommendation.category.title}",
                ) {
                    StatusBadge(text = "RATED ${recommendation.rating}")
                    Spacer(Modifier.height(8.dp))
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
private fun PuzzleHeroStat(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = LocalGMasterColors.current.onHero,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalGMasterColors.current.onHero.copy(alpha = 0.68f),
        )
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
    val sound = LocalSoundEffects.current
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
            TextButton(
                onClick = {
                    sound?.play(SoundCue.TAP)
                    viewModel.exit()
                },
            ) { Text("Exit") }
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
                modifier = Modifier
                    .size(side)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
            )
        }

        FeedbackStrip(ui = ui)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    sound?.play(SoundCue.TAP)
                    viewModel.hint()
                },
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
                onClick = {
                    sound?.play(SoundCue.TAP)
                    viewModel.retry()
                },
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
                onClick = {
                    sound?.play(SoundCue.TAP)
                    viewModel.showSolution()
                },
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
    val sound = LocalSoundEffects.current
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
                    onClick = {
                    sound?.play(SoundCue.TAP)
                    viewModel.retry()
                },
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
