package com.gmaster.app.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.db.AnalysisState
import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.data.engine.label
import com.gmaster.app.data.db.GameRecordEntity
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pgn
import com.gmaster.app.domain.chess.San
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.coach.CoachEvent
import com.gmaster.app.domain.coach.CoachTone
import com.gmaster.app.domain.coach.DialogueComposer
import com.gmaster.app.domain.coach.MoveExplanation
import com.gmaster.app.domain.coach.MoveReview
import com.gmaster.app.domain.engine.EngineEvaluation
import com.gmaster.app.domain.engine.DifficultyLadder
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.game.ChessGame
import com.gmaster.app.domain.game.PlayResult
import com.gmaster.app.domain.game.PlayedMove
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.TimeControl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PendingPromotion(val from: Int, val to: Int)

data class GameUiState(
    val boardKey: String,
    val squares: List<Int>,
    val sideToMove: Side,
    val status: GameStatus,
    val selected: Int,
    val legalTargets: Set<Int>,
    val movableSquares: Set<Int>,
    val lastMove: Move?,
    val checkSquare: Int,
    val history: List<PlayedMove>,
    val flipped: Boolean,
    val pendingPromotion: PendingPromotion?,
    val whiteMillis: Long,
    val blackMillis: Long,
    val clockRunning: Boolean,
    val unlimited: Boolean,
    val canUndo: Boolean,
    val whiteCaptured: List<Int>,
    val blackCaptured: List<Int>,
    val showResult: Boolean,
    val engineEnabled: Boolean = false,
    val playerSide: Side = Side.WHITE,
    val engineThinking: Boolean = false,
    val engineReady: Boolean = false,
    val engineStatus: String = "Engine not started",
    val engineError: String? = null,
    val engineName: String? = null,
    val engineDepth: Int = 0,
    val evaluation: String? = null,
    val coachId: CoachId = CoachId.TABEEN,
    val coachLine: String = "",
    val coachTone: CoachTone = CoachTone.NEUTRAL,
) {
    val orientation: Side get() = if (flipped) Side.BLACK else Side.WHITE
    val isOver: Boolean get() = status.isGameOver
    val resultText: String get() = Pgn.resultString(status)
    val moveNumber: Int get() = history.size / 2 + 1
}

/**
 * Owns one local chess game for the Game screen. All rules live in [ChessGame];
 * this class only adapts it to Compose state and persists the finished record.
 */
class GameViewModel(
    private val settings: UserSettings,
    private val gameRecordDao: GameRecordDao,
    private val engineRepository: EngineRepository? = null,
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
    tickerEnabled: Boolean = true,
) : ViewModel() {

    private val engineEnabled = settings.engineOpponent && engineRepository != null
    private val humanSide = settings.playerSide
    private val engineSide = humanSide.opposite()

    private var game = ChessGame(settings.defaultTimeControl)
    private var engineJob: Job? = null
    private var engineReady = false
    private var engineThinking = false
    private var engineError: String? = null
    private var engineStatus = if (engineEnabled) "Preparing Stockfish…" else "Local two-player"
    private var engineName: String? = null
    private var evaluation: EngineEvaluation? = null

    private var selected: Int = Sq.NONE
    private var flipped: Boolean = settings.playerSide == Side.BLACK
    private var pendingPromotion: PendingPromotion? = null
    private var resultDismissed: Boolean = false
    private var persisted: Boolean = false

    private var cachedLegalKey: String? = null
    private var cachedLegal: List<Move> = emptyList()

    private var cachedCoachKey: String? = null
    private var cachedCoachLine: String = ""
    private var cachedCoachTone: CoachTone = CoachTone.NEUTRAL

    private var coachJob: Job? = null
    private var coachReview: MoveReview? = null

    /** Every completed review this game, for the post-game accuracy summary. */
    private val coachReviews = mutableListOf<MoveReview>()

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    init {
        if (engineEnabled) prepareEngine()
        if (tickerEnabled) {
            viewModelScope.launch {
                while (isActive) {
                    delay(120)
                    if (!game.clock.isUnlimited && game.clock.isRunning && !game.isOver) {
                        game.tick(now())
                        refresh()
                        persistIfNeeded()
                    }
                }
            }
        }
    }

    fun onSquareTap(square: Int) {
        if (game.isOver || pendingPromotion != null) return
        if (engineEnabled && (engineThinking || game.board.side != humanSide)) return
        val legal = game.legalMoves()

        if (selected == Sq.NONE) {
            if (legal.any { it.from == square }) selected = square
            refresh()
            return
        }

        if (square == selected) {
            selected = Sq.NONE
            refresh()
            return
        }

        val candidates = legal.filter { it.from == selected && it.to == square }
        if (candidates.isEmpty()) {
            selected = if (legal.any { it.from == square }) square else Sq.NONE
            refresh()
            return
        }

        if (candidates.any { it.promotion != 0 }) {
            pendingPromotion = PendingPromotion(selected, square)
            refresh()
            return
        }

        perform(candidates.first())
    }

    fun choosePromotion(promotionType: Int) {
        val pending = pendingPromotion ?: return
        val move = game.legalMoves().firstOrNull {
            it.from == pending.from && it.to == pending.to && it.promotion == promotionType
        }
        pendingPromotion = null
        if (move != null) perform(move) else refresh()
    }

    fun cancelPromotion() {
        pendingPromotion = null
        refresh()
    }

    fun undo() {
        if (pendingPromotion != null) {
            cancelPromotion()
            return
        }
        engineJob?.cancel()
        engineJob = null
        engineThinking = false
        engineError = null
        coachJob?.cancel()
        coachJob = null
        coachReview = null
        coachReviews.clear()
        val first = game.undo(now())
        if (first && engineEnabled && game.history.isNotEmpty() && game.board.side != humanSide) {
            // Undo the engine's reply too, so the player returns to their own turn.
            game.undo(now())
        }
        if (first) {
            selected = Sq.NONE
            persisted = false
            resultDismissed = false
        }
        refresh()
    }

    fun resign() {
        if (game.isOver) return
        engineJob?.cancel()
        engineJob = null
        engineThinking = false
        coachJob?.cancel()
        coachJob = null
        val resigning = if (engineEnabled) humanSide else game.sideToMove
        game.resign(resigning, now())
        refresh()
        persistIfNeeded()
    }

    fun rematch() {
        engineJob?.cancel()
        engineJob = null
        engineThinking = false
        engineError = null
        coachJob?.cancel()
        coachJob = null
        coachReview = null
        coachReviews.clear()
        evaluation = null
        game = ChessGame(settings.defaultTimeControl)
        selected = Sq.NONE
        pendingPromotion = null
        resultDismissed = false
        persisted = false
        if (engineEnabled) {
            viewModelScope.launch { engineRepository?.newGame() }
            startEngineMoveIfNeeded()
        }
        refresh()
    }

    /** Retries a failed install/handshake or a failed engine move. */
    fun retryEngine() {
        if (!engineEnabled) return
        if (!engineReady) {
            prepareEngine()
        } else {
            engineError = null
            startEngineMoveIfNeeded()
        }
        refresh()
    }

    fun flipBoard() {
        flipped = !flipped
        refresh()
    }

    fun dismissResult() {
        resultDismissed = true
        refresh()
    }

    private fun perform(move: Move) {
        val result = game.play(move, now())
        selected = Sq.NONE
        pendingPromotion = null
        if (result is PlayResult.Ok && game.isOver) {
            resultDismissed = false
        }
        refresh()
        persistIfNeeded()
        startEngineMoveIfNeeded()
        if (result is PlayResult.Ok && !game.isOver) {
            // The human just moved. Explain it at once, then let the engine review it
            // while the opponent is thinking.
            startCoachReview(game.history.lastIndex)
        }
    }

    /**
     * Asks the real engine to judge the student's move: the evaluation of the position
     * before it (with the engine's best move) and after it. The difference is the
     * centipawn loss that drives "inaccuracy / mistake / blunder" commentary.
     *
     * The review runs on the shared engine, so it queues behind the opponent's search
     * and normally completes during the opponent's thinking pause. It is cancelled as
     * soon as the game moves on.
     */
    private fun startCoachReview(plyIndex: Int) {
        val repository = engineRepository ?: return
        if (!engineEnabled || !engineReady) return
        val played = game.history.getOrNull(plyIndex) ?: return
        if (played.by != humanSide) return

        coachJob?.cancel()
        val before = Board.fromFen(played.fenBefore)
        val legal = before.generateLegalMoves()
        coachJob = viewModelScope.launch {
            val beforeEval = repository.evaluate(
                fen = played.fenBefore,
                multiPv = 1,
                depth = COACH_DEPTH,
                moveTimeMillis = COACH_MOVE_TIME,
            ).getOrNull() ?: return@launch
            if (game.history.getOrNull(plyIndex) != played) return@launch

            val afterEval = repository.evaluate(
                fen = played.fenAfter,
                multiPv = 1,
                depth = COACH_DEPTH,
                moveTimeMillis = COACH_MOVE_TIME,
            ).getOrNull() ?: return@launch
            if (game.history.getOrNull(plyIndex) != played) return@launch

            val bestMove = beforeEval.bestMove?.let { UciProtocol.toMove(it, legal) }
            val review = MoveReview.classify(
                plyIndex = plyIndex,
                by = played.by,
                playedUci = played.move.uci(),
                bestMoveUci = beforeEval.bestMove,
                before = beforeEval.score,
                after = afterEval.score,
                bestMoveSan = bestMove?.let { San.of(before, it) },
                onlyLegalMove = legal.size <= 1,
                isSacrifice = MoveExplanation.isSacrifice(played),
            ) ?: return@launch

            coachReview = review
            coachReviews.add(review)
            refresh()
        }
    }

    private fun prepareEngine() {
        val repository = engineRepository ?: return
        engineReady = false
        engineStatus = "Preparing Stockfish…"
        engineError = null
        viewModelScope.launch {
            val result = repository.prepare()
            result.onSuccess {
                engineReady = true
                engineStatus = repository.status.value
                engineName = repository.status.value
                refresh()
                startEngineMoveIfNeeded()
            }.onFailure { error ->
                engineReady = false
                engineError = error.message ?: "Stockfish failed to start"
                engineStatus = "Engine unavailable"
                refresh()
            }
        }
    }

    /**
     * Requests one opponent move on a background coroutine. The position is re-checked
     * before applying the answer so cancellation, undo or a game-over cannot let a
     * stale engine line mutate the board.
     */
    private fun startEngineMoveIfNeeded() {
        if (!engineEnabled || !engineReady || game.isOver) return
        if (game.board.side != engineSide) return
        if (engineThinking) return
        val repository = engineRepository ?: return

        engineThinking = true
        engineError = null
        val expectedFen = game.board.toFen()
        val remaining = game.clock.remaining(engineSide)
        val requestStartedAt = now()
        refresh()
        engineJob = viewModelScope.launch {
            try {
                val outcome = repository.chooseMove(
                    fen = expectedFen,
                    difficulty = settings.defaultDifficulty,
                    remainingMillis = remaining,
                    coach = settings.defaultCoach,
                )
                val engineMove = outcome.getOrNull()
                if (engineMove == null) {
                    val error = outcome.exceptionOrNull()
                    if (error is CancellationException) throw error
                    engineError = error?.message ?: "Engine search failed"
                    return@launch
                }

                // The move is real search output. This pause only stops low levels (whose
                // node cap finishes in a few milliseconds) from replying instantly and
                // leaving the opponent's clock untouched; the clock runs during it.
                val minThink = DifficultyLadder.minimumThinkMillis(
                    settings.defaultDifficulty,
                    remaining,
                )
                val elapsed = now() - requestStartedAt
                if (elapsed < minThink) delay(minThink - elapsed)

                if (game.isOver || game.board.toFen() != expectedFen) return@launch
                val legal = game.legalMoves()
                val move = UciProtocol.toMove(engineMove.uci, legal)
                if (move == null) {
                    engineError = "Engine suggested an illegal move: ${engineMove.uci}"
                } else {
                    evaluation = engineMove.evaluation
                    game.play(move, now())
                    selected = Sq.NONE
                    refresh()
                    persistIfNeeded()
                }
            } finally {
                engineThinking = false
                refresh()
            }
        }
    }

    private fun refresh() {
        _state.value = snapshot()
    }

    /** Legal moves depend only on the position, so cache them across clock ticks. */
    private fun legalMoves(key: String): List<Move> {
        if (key != cachedLegalKey) {
            cachedLegalKey = key
            cachedLegal = game.board.generateLegalMoves()
        }
        return cachedLegal
    }

    private fun snapshot(): GameUiState {
        val board = game.board
        val boardKey = board.positionKey()
        val legal = if (game.isOver) emptyList() else legalMoves(boardKey)
        val humanCanMove = !engineEnabled ||
            (game.board.side == humanSide && !engineThinking)
        val targets = if (selected == Sq.NONE || !humanCanMove) {
            emptySet()
        } else {
            legal.filter { it.from == selected }.map { it.to }.toSet()
        }
        val checkSquare = if (board.isInCheck(board.side)) {
            board.kingSquare(board.side)
        } else {
            Sq.NONE
        }
        return GameUiState(
            boardKey = boardKey,
            squares = (0..127).map { board.pieceAt(it) },
            sideToMove = board.side,
            status = game.status,
            selected = selected,
            legalTargets = targets,
            movableSquares = if (humanCanMove) legal.map { it.from }.toSet() else emptySet(),
            lastMove = game.history.lastOrNull()?.move,
            checkSquare = checkSquare,
            history = game.history.toList(),
            flipped = flipped,
            pendingPromotion = pendingPromotion,
            whiteMillis = game.clock.whiteMillis,
            blackMillis = game.clock.blackMillis,
            clockRunning = game.clock.isRunning,
            unlimited = game.clock.isUnlimited,
            canUndo = game.history.isNotEmpty(),
            whiteCaptured = game.capturedBy(Side.WHITE),
            blackCaptured = game.capturedBy(Side.BLACK),
            showResult = game.isOver && !resultDismissed,
            engineEnabled = engineEnabled,
            playerSide = humanSide,
            engineThinking = engineThinking,
            engineReady = engineReady,
            engineStatus = engineStatus,
            engineError = engineError,
            engineName = engineName,
            engineDepth = evaluation?.depth ?: 0,
            evaluation = evaluation?.label(),
            coachId = settings.defaultCoach,
            coachLine = coachLine(),
            coachTone = cachedCoachTone,
        )
    }

    /**
     * The ply the coach is talking about. With an engine opponent the coach follows the
     * student's moves, so the opponent's replies never steal the commentary. In local
     * two-player mode it follows whichever side just moved.
     */
    private fun coachedPlyIndex(): Int {
        if (game.history.isEmpty()) return -1
        if (!engineEnabled) return game.history.lastIndex
        for (index in game.history.indices.reversed()) {
            if (game.history[index].by == humanSide) return index
        }
        return -1
    }

    /**
     * The latest coach line. Cached against history, status and review so it stays
     * stable while only the clock is ticking, and so the exact missed-mate search and
     * move explanation are not recomputed every frame.
     */
    private fun coachLine(): String {
        val reviewKey = coachReview?.let { "${it.plyIndex}:${it.quality}" } ?: "-"
        val key = "${game.history.size}|${game.status}|$reviewKey"
        if (key != cachedCoachKey) {
            cachedCoachKey = key
            computeCoachLine()
        }
        return cachedCoachLine
    }

    private fun computeCoachLine() {
        val coach = settings.defaultCoach
        CoachEvent.terminal(game.status)?.let { terminal ->
            cachedCoachLine = if (coachReviews.isEmpty()) {
                DialogueComposer.line(coach, terminal, game.history.size)
            } else {
                DialogueComposer.summary(coach, coachReviews, game.history.size)
            }
            cachedCoachTone = CoachTone.NEUTRAL
            return
        }
        if (game.history.isEmpty()) {
            cachedCoachLine = DialogueComposer.line(coach, CoachEvent.GameStart, 0)
            cachedCoachTone = CoachTone.NEUTRAL
            return
        }
        val index = coachedPlyIndex()
        if (index < 0) {
            cachedCoachLine = ""
            cachedCoachTone = CoachTone.NEUTRAL
            return
        }
        val played = game.history[index]
        val explanation = MoveExplanation.of(played, index)
        val review = coachReview?.takeIf { it.plyIndex == index }
        if (review == null) {
            cachedCoachLine = DialogueComposer.explanation(coach, explanation, index)
            cachedCoachTone = CoachTone.NEUTRAL
        } else {
            cachedCoachLine = DialogueComposer.review(coach, explanation, review, index)
            cachedCoachTone = review.tone
        }
    }

    private fun persistIfNeeded() {
        if (!game.isOver || persisted) return
        persisted = true
        val status = game.status
        val pgn = game.pgn()
        val entity = GameRecordEntity(
            playedAt = System.currentTimeMillis(),
            mode = if (engineEnabled) "ENGINE" else "LOCAL",
            coachId = settings.defaultCoach.name,
            coachElo = settings.defaultDifficulty.elo,
            playerColor = if (engineEnabled) humanSide.name else "LOCAL",
            result = Pgn.resultString(status),
            termination = game.termination(),
            pgn = pgn,
            timeControl = settings.defaultTimeControl.name,
            durationMs = game.durationMillis,
            analysisState = AnalysisState.NOT_ANALYZED.name,
        )
        viewModelScope.launch {
            gameRecordDao.insert(entity)
        }
    }

    companion object {
        /** Shallow enough to stay responsive, deep enough to judge a move honestly. */
        private const val COACH_DEPTH = 11
        private const val COACH_MOVE_TIME = 700L

        fun factory(container: AppContainer, settings: UserSettings) = viewModelFactory {
            initializer {
                GameViewModel(
                    settings = settings,
                    gameRecordDao = container.gameRecordDao,
                    engineRepository = if (settings.engineOpponent) {
                        container.engineRepository
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** Time control label helper kept beside the state for convenience. */
val TimeControl.description: String
    get() = when (this) {
        TimeControl.UNLIMITED -> "No clock"
        else -> "$label · no increment"
    }
