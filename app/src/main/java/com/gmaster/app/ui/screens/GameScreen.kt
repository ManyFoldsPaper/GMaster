package com.gmaster.app.ui.screens

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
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
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.coach.CoachTone
import com.gmaster.app.domain.coach.VoiceStatus
import com.gmaster.app.domain.game.PlayedMove
import com.gmaster.app.ui.components.ChessBoard
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.PieceGlyph
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.theme.LocalGMasterColors
import com.gmaster.app.ui.viewmodel.GameUiState
import com.gmaster.app.ui.viewmodel.GameViewModel

@Composable
fun GameScreen(
    container: AppContainer,
    settings: UserSettings,
    onExit: () -> Unit,
) {
    val viewModel: GameViewModel = viewModel(
        factory = GameViewModel.factory(container, settings),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val voice = container.coachVoice
    val voiceStatus by voice.status.collectAsStateWithLifecycle()
    val currentSettings by rememberUpdatedState(settings)
    val sound = LocalSoundEffects.current
    val view = LocalView.current

    // Board feedback: a move, capture or check gets its own sound. The engine's reply
    // is appended to history, so it is heard too. Undo/rematch shrink history silently.
    var previousMoves by remember { mutableStateOf(state.history.size) }
    LaunchedEffect(state.history.size, state.checkSquare) {
        val size = state.history.size
        if (size > previousMoves) {
            val last = state.history.lastOrNull()
            val check = state.status is GameStatus.Check ||
                state.status is GameStatus.Checkmate
            val capture = last != null && last.capturedType != Pieces.EMPTY
            sound?.play(
                when {
                    check -> SoundCue.CHECK
                    capture -> SoundCue.CAPTURE
                    else -> SoundCue.MOVE
                },
            )
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(
                    if (check || capture) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.KEYBOARD_TAP
                    },
                )
            }
        }
        previousMoves = size
    }

    LaunchedEffect(state.showResult) {
        if (!state.showResult) return@LaunchedEffect
        sound?.play(
            when (state.resultText) {
                "1-0" -> SoundCue.SUCCESS
                "0-1" -> SoundCue.ERROR
                else -> SoundCue.CHECK
            },
        )
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
    }

    // Speak each new coach line once. Settings are read through the updated state so
    // moving a volume slider does not re-speak the current comment. Readiness is a key
    // so a line that arrived while TTS was still starting is spoken once it is ready.
    LaunchedEffect(state.coachLine, settings.voiceEnabled, voiceStatus is VoiceStatus.Ready) {
        if (currentSettings.voiceEnabled && state.coachLine.isNotBlank()) {
            voice.speak(
                coach = state.coachId,
                text = state.coachLine,
                rateMultiplier = currentSettings.voiceRate,
                volume = currentSettings.voiceVolume,
            )
        }
    }
    val speakCurrent = {
        if (state.coachLine.isNotBlank()) {
            voice.speak(
                coach = state.coachId,
                text = state.coachLine,
                rateMultiplier = currentSettings.voiceRate,
                volume = currentSettings.voiceVolume,
            )
        }
    }
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenWidthDp >= 560

    var showResignDialog by remember { mutableStateOf(false) }

    if (wide) {
        WideGame(
            state = state,
            settings = settings,
            onSquareTap = viewModel::onSquareTap,
            onUndo = { sound?.play(SoundCue.TAP); viewModel.undo() },
            onFlip = { sound?.play(SoundCue.TAP); viewModel.flipBoard() },
            onResign = { sound?.play(SoundCue.TAP); showResignDialog = true },
            onRematch = { sound?.play(SoundCue.START); viewModel.rematch() },
            onRetryEngine = { sound?.play(SoundCue.TAP); viewModel.retryEngine() },
            onSpeak = speakCurrent,
        )
    } else {
        PortraitGame(
            state = state,
            settings = settings,
            onSquareTap = viewModel::onSquareTap,
            onUndo = { sound?.play(SoundCue.TAP); viewModel.undo() },
            onFlip = { sound?.play(SoundCue.TAP); viewModel.flipBoard() },
            onResign = { sound?.play(SoundCue.TAP); showResignDialog = true },
            onRematch = { sound?.play(SoundCue.START); viewModel.rematch() },
            onExit = { sound?.play(SoundCue.TAP); onExit() },
            onRetryEngine = { sound?.play(SoundCue.TAP); viewModel.retryEngine() },
            onSpeak = speakCurrent,
        )
    }

    state.pendingPromotion?.let {
        val promotingSide = state.sideToMove
        AlertDialog(
            onDismissRequest = viewModel::cancelPromotion,
            title = { Text("Promote pawn") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Pieces.QUEEN, Pieces.ROOK, Pieces.BISHOP, Pieces.KNIGHT)
                        .forEach { type ->
                            OutlinedCard(
                                onClick = {
                                    sound?.play(SoundCue.TAP)
                                    viewModel.choosePromotion(type)
                                },
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                PieceGlyph(
                                    type = type,
                                    side = promotingSide,
                                    fontSize = 36.sp,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::cancelPromotion) { Text("Cancel") }
            },
        )
    }

    if (state.showResult) {
        AlertDialog(
            onDismissRequest = viewModel::dismissResult,
            title = { Text(state.status.description(state.sideToMove)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Result ${state.resultText} · ${state.history.size} moves",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Termination: ${describeTermination(state)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (state.engineEnabled) {
                            "The PGN is saved on this device. Every opponent move came " +
                                "from the bundled Stockfish engine."
                        } else {
                            "The PGN is saved on this device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::rematch) { Text("Rematch") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissResult) { Text("Review board") }
            },
        )
    }

    if (showResignDialog) {
        AlertDialog(
            onDismissRequest = { showResignDialog = false },
            title = { Text("Resign the game?") },
            text = {
                Text(
                    "${state.sideToMove.displayName} resigns. The result is saved to " +
                        "your local history.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResignDialog = false
                        viewModel.resign()
                    },
                ) { Text("Resign") }
            },
            dismissButton = {
                TextButton(onClick = { showResignDialog = false }) { Text("Keep playing") }
            },
        )
    }
}

private fun describeTermination(state: GameUiState): String = when {
    state.status is com.gmaster.app.domain.chess.GameStatus.Checkmate -> "checkmate"
    state.status is com.gmaster.app.domain.chess.GameStatus.Resigned -> "resignation"
    state.status is com.gmaster.app.domain.chess.GameStatus.Timeout -> "timeout"
    state.status is com.gmaster.app.domain.chess.GameStatus.Stalemate -> "stalemate"
    else -> "draw"
}

@Composable
private fun PortraitGame(
    state: GameUiState,
    settings: UserSettings,
    onSquareTap: (Int) -> Unit,
    onUndo: () -> Unit,
    onFlip: () -> Unit,
    onResign: () -> Unit,
    onRematch: () -> Unit,
    onExit: () -> Unit,
    onRetryEngine: () -> Unit,
    onSpeak: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PlayerBar(
            state = state,
            side = state.orientation.opposite(),
            captured = if (state.orientation == Side.WHITE) state.blackCaptured else state.whiteCaptured,
        )
        BoardArea(
            state = state,
            onSquareTap = onSquareTap,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        PlayerBar(
            state = state,
            side = state.orientation,
            captured = if (state.orientation == Side.WHITE) state.whiteCaptured else state.blackCaptured,
        )
        StatusRow(state = state, timeControl = settings.defaultTimeControl.label)
        CoachStrip(state = state, onSpeak = onSpeak)
        if (state.engineEnabled && (state.engineError != null || !state.engineReady)) {
            EngineStrip(state = state, settings = settings, onRetry = onRetryEngine)
        }
        ControlRow(
            state = state,
            onUndo = onUndo,
            onFlip = onFlip,
            onResign = onResign,
            onRematch = onRematch,
            onExit = onExit,
        )
        MoveStrip(history = state.history)
    }
}

@Composable
private fun WideGame(
    state: GameUiState,
    settings: UserSettings,
    onSquareTap: (Int) -> Unit,
    onUndo: () -> Unit,
    onFlip: () -> Unit,
    onResign: () -> Unit,
    onRematch: () -> Unit,
    onRetryEngine: () -> Unit,
    onSpeak: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoardArea(
            state = state,
            onSquareTap = onSquareTap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusRow(state = state, timeControl = settings.defaultTimeControl.label)
            CoachStrip(state = state, onSpeak = onSpeak)
            if (state.engineEnabled && (state.engineError != null || !state.engineReady)) {
                EngineStrip(state = state, settings = settings, onRetry = onRetryEngine)
            }
            PlayerBar(
                state = state,
                side = state.orientation.opposite(),
                captured = if (state.orientation == Side.WHITE) state.blackCaptured else state.whiteCaptured,
            )
            PlayerBar(
                state = state,
                side = state.orientation,
                captured = if (state.orientation == Side.WHITE) state.whiteCaptured else state.blackCaptured,
            )
            ControlRow(
                state = state,
                onUndo = onUndo,
                onFlip = onFlip,
                onResign = onResign,
                onRematch = onRematch,
                onExit = {},
                compact = true,
            )
            MoveList(
                history = state.history,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BoardArea(
    state: GameUiState,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        // Clock ticks rebuild the UI state, but the board only changes when a
        // move does. Reusing these collections keeps ChessBoard from redrawing
        // several times a second while the clock runs.
        val squares = remember(state.boardKey) { state.squares }
        val movableSquares = remember(state.boardKey) { state.movableSquares }
        val lastMove = remember(state.boardKey) { state.lastMove }
        val checkSquare = remember(state.boardKey) { state.checkSquare }
        val legalTargets = remember(state.boardKey, state.selected) { state.legalTargets }
        ChessBoard(
            squares = squares,
            orientation = state.orientation,
            selected = state.selected,
            legalTargets = legalTargets,
            movableSquares = movableSquares,
            lastMove = lastMove,
            checkSquare = checkSquare,
            enabled = !state.isOver && !state.engineThinking &&
                (!state.engineEnabled || state.sideToMove == state.playerSide),
            onSquareTap = onSquareTap,
            modifier = Modifier
                .size(side)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
        )
    }
}

@Composable
private fun PlayerBar(
    state: GameUiState,
    side: Side,
    captured: List<Int>,
    compact: Boolean = false,
) {
    val active = !state.isOver && state.sideToMove == side
    val millis = if (side == Side.WHITE) state.whiteMillis else state.blackMillis
    val surfaceColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val name = "${side.displayName} · " + when {
        state.engineEnabled && side == state.playerSide -> "you"
        state.engineEnabled -> "Stockfish"
        else -> "local"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, LocalGMasterColors.current.subtleBorder),
    ) {
        // Single line with a fixed height: adding captured pieces must never make the
        // bar taller, otherwise the board (which takes the leftover space) would shrink
        // move by move.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 36.dp else 42.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (side == Side.WHITE) Color(0xFFF3F3EF) else Color(0xFF2B2A27),
                border = BorderStroke(1.dp, Color(0xFF8A877E)),
                modifier = Modifier.size(16.dp),
            ) {}
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (captured.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    captured.sortedBy { captureValue(it) }.forEach { type ->
                        PieceGlyph(
                            type = type,
                            side = side.opposite(),
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (!state.unlimited) {
                Text(
                    text = formatClock(millis),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                    color = when {
                        millis <= 20_000 && active -> MaterialTheme.colorScheme.error
                        active -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun CoachStrip(state: GameUiState, onSpeak: () -> Unit) {
    if (state.coachLine.isBlank()) return
    var expanded by remember { mutableStateOf(false) }
    val accent = when (state.coachTone) {
        CoachTone.BAD -> MaterialTheme.colorScheme.error
        CoachTone.WARN -> MaterialTheme.colorScheme.tertiary
        CoachTone.NEUTRAL, CoachTone.PRAISE -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        // Fixed single line so a longer coach sentence cannot resize the board. Tap to
        // read the full explanation, which is where mistakes and alternatives live.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoachAvatar(coach = state.coachId, size = 20)
            Spacer(Modifier.width(6.dp))
            Text(
                text = state.coachId.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = state.coachLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.coachTone == CoachTone.BAD) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onSpeak,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = "Repeat coach line aloud",
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            confirmButton = {
                Row {
                    TextButton(onClick = onSpeak) { Text("Repeat") }
                    TextButton(onClick = { expanded = false }) { Text("Close") }
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoachAvatar(coach = state.coachId, size = 28)
                    Spacer(Modifier.width(10.dp))
                    Text(state.coachId.displayName)
                }
            },
            text = { Text(state.coachLine) },
        )
    }
}

@Composable
private fun StatusRow(state: GameUiState, timeControl: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text = when {
            state.engineError != null -> "Engine error"
            state.engineThinking -> "Stockfish is thinking…"
            state.isOver -> state.status.description(state.sideToMove)
            state.engineEnabled && state.sideToMove != state.playerSide -> "Stockfish to move"
            state.status is com.gmaster.app.domain.chess.GameStatus.Check ->
                "${state.sideToMove.displayName} is in check"
            else -> "${state.sideToMove.displayName} to move"
        }
        StatusBadge(text = text)
        Spacer(Modifier.weight(1f))
        Text(
            text = buildString {
                append(timeControl)
                append(" · move ")
                append(state.moveNumber)
                if (state.evaluation != null && state.engineDepth > 0) {
                    append(" · ")
                    append(state.evaluation)
                    append(" d")
                    append(state.engineDepth)
                }
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EngineStrip(
    state: GameUiState,
    settings: UserSettings,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, LocalGMasterColors.current.subtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Stockfish · ${settings.defaultDifficulty.label}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when {
                        state.engineError != null -> state.engineError
                        state.engineThinking -> "Searching on this device…"
                        !state.engineReady -> state.engineStatus
                        state.evaluation != null && state.engineDepth > 0 ->
                            "Eval ${state.evaluation} (White POV) at depth ${state.engineDepth}"
                        else -> state.engineStatus
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.engineError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (state.engineError != null || (!state.engineReady && !state.engineThinking)) {
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

@Composable
private fun ControlRow(
    state: GameUiState,
    onUndo: () -> Unit,
    onFlip: () -> Unit,
    onResign: () -> Unit,
    onRematch: () -> Unit,
    onExit: () -> Unit,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ControlButton(
            label = "Undo",
            icon = { Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo move") },
            enabled = state.canUndo,
            onClick = onUndo,
        )
        ControlButton(
            label = "Flip",
            icon = { Icon(Icons.Outlined.Flip, contentDescription = "Flip board") },
            onClick = onFlip,
        )
        ControlButton(
            label = "Resign",
            icon = { Icon(Icons.Outlined.Flag, contentDescription = "Resign game") },
            enabled = !state.isOver,
            onClick = onResign,
        )
        ControlButton(
            label = if (state.isOver) "New" else "Restart",
            icon = { Icon(Icons.Outlined.Replay, contentDescription = "New game") },
            onClick = onRematch,
        )
        if (!compact) {
            ControlButton(
                label = "Leave",
                icon = { Text("×", style = MaterialTheme.typography.titleLarge) },
                onClick = onExit,
            )
        }
    }
}

@Composable
private fun ControlButton(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Text(text = label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MoveStrip(history: List<PlayedMove>) {
    val listState = rememberLazyListState()
    val pairs = history.chunked(2)
    LaunchedEffect(pairs.size) {
        if (pairs.isNotEmpty()) listState.animateScrollToItem(pairs.lastIndex)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (pairs.isEmpty()) {
                item {
                    Text(
                        text = "No moves yet — White to start.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(pairs) { index, pair ->
                Row {
                    Text(
                        text = "${index + 1}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    pair.forEachIndexed { moveIndex, played ->
                        if (moveIndex > 0) Spacer(Modifier.width(4.dp))
                        Text(
                            text = played.san,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveList(history: List<PlayedMove>, modifier: Modifier = Modifier) {
    val pairs = history.chunked(2)
    val listState = rememberLazyListState()
    LaunchedEffect(pairs.size) {
        if (pairs.isNotEmpty()) listState.animateScrollToItem(pairs.lastIndex)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        if (pairs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Move list",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(pairs) { index, pair ->
                    Row {
                        Text(
                            text = "${index + 1}.",
                            modifier = Modifier.width(28.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        pair.forEach { played ->
                            Text(
                                text = played.san,
                                modifier = Modifier.width(64.dp),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun captureValue(type: Int): Int = when (type) {
    Pieces.PAWN -> 1
    Pieces.KNIGHT, Pieces.BISHOP -> 3
    Pieces.ROOK -> 5
    Pieces.QUEEN -> 9
    else -> 0
}

internal fun formatClock(millis: Long): String {
    if (millis <= 0L) return "0.0"
    if (millis < 20_000L) {
        return "${millis / 1000}.${(millis % 1000) / 100}"
    }
    val totalSeconds = (millis + 999) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
