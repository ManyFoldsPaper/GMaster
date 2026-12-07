package com.gmaster.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.ui.components.ChessBoard
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.viewmodel.AssessmentStage
import com.gmaster.app.ui.viewmodel.AssessmentUiState
import com.gmaster.app.ui.viewmodel.AssessmentViewModel

/**
 * The mandatory first-launch gate. It has no top bar, no bottom navigation and no back
 * action, so the only way out is to finish the assessment. Progress is persisted only at
 * the end: a process death restarts the assessment rather than skipping it.
 */
@Composable
fun AssessmentScreen(
    viewModel: AssessmentViewModel,
    onFinished: () -> Unit,
    onViewProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Swallow the system back gesture for the whole assessment.
    BackHandler(enabled = true) {}

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        when (state.stage) {
            AssessmentStage.INTRO -> Intro(
                state = state,
                onStart = { name ->
                    viewModel.setPlayerName(name)
                    viewModel.startAssessment()
                },
            )
            AssessmentStage.PUZZLE -> PuzzleStage(state = state, viewModel = viewModel)
            AssessmentStage.GAME -> GameStage(state = state, viewModel = viewModel)
            AssessmentStage.SUMMARY -> Summary(
                state = state,
                onFinished = onFinished,
                onViewProfile = onViewProfile,
            )
        }
    }
}

@Composable
private fun Intro(state: AssessmentUiState, onStart: (String) -> Unit) {
    var name by remember { mutableStateOf(state.playerName) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StatusBadge(text = if (state.reassessment) "REASSESSMENT" else "FIRST LAUNCH")
        Text(
            text = if (state.reassessment) "Let's re-measure your level." else "Welcome to GMaster.",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Before your first game, GMaster measures how you think. It is short, " +
                "it runs entirely on this device, and it is required so coaching and " +
                "opponents can start at the right level.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GmSectionCard(title = "What happens", subtitle = "About five minutes") {
            InfoBanner(
                title = "8 tactical positions",
                body = "Mates, forks, pins, skewers, promotion and a smothered mate. " +
                    "Each position has one clear best move.",
            )
            Spacer(Modifier.height(8.dp))
            InfoBanner(
                title = "2 short games",
                body = "One as White, one as Black, against a stepping offline engine. " +
                    "Games are capped at 30 moves or one minute.",
            )
            Spacer(Modifier.height(8.dp))
            InfoBanner(
                title = "A range, not a rating",
                body = "You get an estimated playing strength with a range. It is not a " +
                    "FIDE rating and it is never used to hide mistakes.",
            )
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(24) },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onStart(name.ifBlank { "Player" }) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.reassessment) "Start reassessment" else "Start assessment")
        }
        Text(
            text = "You cannot leave this screen until the assessment is complete. " +
                "If the app closes, it starts again from the beginning.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PuzzleStage(state: AssessmentUiState, viewModel: AssessmentViewModel) {
    val puzzle = state.puzzle ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(text = "PUZZLE ${puzzle.index + 1} / ${puzzle.total}")
            Text(
                text = "${state.correctCount} correct · ${state.elapsedSeconds}s",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { (puzzle.index + 1f) / puzzle.total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = puzzle.prompt,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Theme: ${puzzle.motif}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight)
            ChessBoard(
                squares = puzzle.squares,
                orientation = Side.WHITE,
                selected = puzzle.selected,
                legalTargets = puzzle.targets,
                movableSquares = puzzle.movable,
                lastMove = null,
                checkSquare = puzzle.checkSquare,
                enabled = !puzzle.solved,
                onSquareTap = viewModel::onPuzzleSquare,
                modifier = Modifier.size(side),
            )
        }

        if (puzzle.feedback != null) {
            InfoBanner(
                title = if (puzzle.feedbackCorrect == true) "Correct" else "Here is the idea",
                body = puzzle.feedback,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!puzzle.solved) {
                OutlinedButton(
                    onClick = viewModel::skipPuzzle,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Skip")
                }
            }
            Button(
                onClick = viewModel::nextPuzzle,
                enabled = puzzle.solved,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (puzzle.index + 1 < puzzle.total) "Next puzzle" else "Short games")
            }
        }
    }
}

@Composable
private fun GameStage(state: AssessmentUiState, viewModel: AssessmentViewModel) {
    val game = state.game ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(text = "GAME ${game.index + 1} / ${game.total}")
            Text(
                text = "Opponent ${game.opponentElo} Elo · you are " +
                    game.playerSide.displayName.lowercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = game.statusText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight)
            ChessBoard(
                squares = game.squares,
                orientation = game.playerSide,
                selected = game.selected,
                legalTargets = game.targets,
                movableSquares = game.movable,
                lastMove = game.lastMove,
                checkSquare = game.checkSquare,
                enabled = game.canMove,
                onSquareTap = viewModel::onGameSquare,
                modifier = Modifier.size(side),
            )
        }

        if (state.engineError != null) {
            InfoBanner(
                title = "Engine unavailable",
                body = "Tactics still count towards the estimate. You can skip the short " +
                    "games and continue.",
            )
            Button(
                onClick = viewModel::skipGames,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Continue with puzzles only")
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (game.resultText == null) {
                    OutlinedButton(
                        onClick = viewModel::resignGame,
                        enabled = !game.thinking,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Resign game")
                    }
                }
                Button(
                    onClick = viewModel::nextGame,
                    enabled = game.resultText != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (game.index + 1 < game.total) "Next game" else "See estimate")
                }
            }
        }
    }
}

@Composable
private fun Summary(
    state: AssessmentUiState,
    onFinished: () -> Unit,
    onViewProfile: () -> Unit,
) {
    val estimate = state.estimate ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StatusBadge(text = "ASSESSMENT COMPLETE")
        Text(
            text = "Your estimated playing strength",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "${estimate.elo}",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Likely range ${estimate.rangeLabel}. This is a practice estimate, " +
                "not a FIDE rating.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GmSectionCard(title = "How it was measured", subtitle = "Stored on this device") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Tactics",
                    value = "${state.correctCount}/${state.puzzleTotal}",
                    note = "positions solved",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Short games",
                    value = "%.1f".format(state.games.sumOf { it.score }),
                    note = "points from ${state.games.size}",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Completed in ${state.elapsedSeconds}s. The full breakdown is kept " +
                    "in your profile history, so later estimates can be compared honestly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.persistenceError != null) {
            InfoBanner(title = "Not saved", body = state.persistenceError)
        }
        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) {
            Text("Go to Home")
        }
        OutlinedButton(onClick = onViewProfile, modifier = Modifier.fillMaxWidth()) {
            Text("View player profile")
        }
    }
}
