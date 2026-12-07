package com.gmaster.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.db.AssessmentRecordDao
import com.gmaster.app.data.db.AssessmentRecordEntity
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.assessment.AssessmentEstimator
import com.gmaster.app.domain.assessment.AssessmentGameOutcome
import com.gmaster.app.domain.assessment.AssessmentPuzzle
import com.gmaster.app.domain.assessment.AssessmentPuzzles
import com.gmaster.app.domain.assessment.PuzzleAttempt
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.game.ChessGame
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.TimeControl
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AssessmentStage { INTRO, PUZZLE, GAME, SUMMARY }

data class PuzzleBoardState(
    val index: Int,
    val total: Int,
    val motif: String,
    val prompt: String,
    val squares: List<Int>,
    val selected: Int,
    val targets: Set<Int>,
    val movable: Set<Int>,
    val checkSquare: Int,
    val feedback: String? = null,
    val feedbackCorrect: Boolean? = null,
    val solved: Boolean = false,
)

data class AssessmentGameState(
    val index: Int,
    val total: Int,
    val opponentElo: Int,
    val playerSide: Side,
    val squares: List<Int>,
    val selected: Int,
    val targets: Set<Int>,
    val movable: Set<Int>,
    val lastMove: Move?,
    val checkSquare: Int,
    val thinking: Boolean,
    val statusText: String,
    val resultText: String? = null,
    val canMove: Boolean = true,
)

data class AssessmentUiState(
    val stage: AssessmentStage = AssessmentStage.INTRO,
    val playerName: String = "Player",
    val puzzle: PuzzleBoardState? = null,
    val puzzleTotal: Int = 8,
    val correctCount: Int = 0,
    val answeredCount: Int = 0,
    val game: AssessmentGameState? = null,
    val games: List<AssessmentGameOutcome> = emptyList(),
    val estimate: com.gmaster.app.domain.assessment.AssessmentEstimate? = null,
    val elapsedSeconds: Int = 0,
    val engineError: String? = null,
    val persistenceError: String? = null,
    val reassessment: Boolean = false,
)

/**
 * Drives the mandatory strength assessment: eight verified tactics, then two short
 * games against a stepping engine, then a conservative estimate and an auditable record.
 *
 * The UI never mutates the board itself; all rules decisions go through [Board] and
 * [ChessGame]. Engine moves are real searches, validated against the current legal moves.
 */
class AssessmentViewModel(
    private val settingsRepository: SettingsRepository,
    private val assessmentDao: AssessmentRecordDao,
    private val engineRepository: EngineRepository,
    private val reassessment: Boolean,
    playerName: String,
) : ViewModel() {

    private val startedAt = System.currentTimeMillis()
    private val puzzles = AssessmentPuzzles.all
    private val attempts = mutableListOf<PuzzleAttempt>()
    private val outcomes = mutableListOf<AssessmentGameOutcome>()

    private var puzzleIndex = 0
    private var puzzleBoard: Board? = null
    private var puzzleAttemptStarted = 0L
    private var selected = Sq.NONE
    private var puzzleSolved = false

    private var gameIndex = 0
    private var game: ChessGame? = null
    private var playerSide = Side.WHITE
    private var engineThinking = false
    private var gameStartedAt = 0L
    private var gameOutcomeRecorded = false
    private var engineError: String? = null
    private var engineJob: Job? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(
        AssessmentUiState(
            playerName = playerName,
            reassessment = reassessment,
            puzzle = null,
        ),
    )
    val state: StateFlow<AssessmentUiState> = _state.asStateFlow()

    /** Persists the name before the first puzzle so it survives process death. */
    fun setPlayerName(name: String) {
        val trimmed = name.trim().take(24).ifBlank { "Player" }
        _state.value = _state.value.copy(playerName = trimmed)
        viewModelScope.launch { settingsRepository.setPlayerName(trimmed) }
    }

    fun startAssessment() {
        puzzleIndex = 0
        selected = Sq.NONE
        puzzleSolved = false
        _state.value = _state.value.copy(stage = AssessmentStage.PUZZLE)
        showPuzzle()
    }

    // ---------------------------------------------------------------- puzzles

    private fun showPuzzle() {
        val puzzle = puzzles.getOrNull(puzzleIndex) ?: return
        val board = Board.fromFen(puzzle.fen)
        puzzleBoard = board
        puzzleAttemptStarted = System.currentTimeMillis()
        selected = Sq.NONE
        puzzleSolved = false
        refreshPuzzle(puzzle, board, null, null)
    }

    fun onPuzzleSquare(square: Int) {
        val puzzle = puzzles.getOrNull(puzzleIndex) ?: return
        val board = puzzleBoard ?: return
        if (puzzleSolved) return

        if (selected == Sq.NONE) {
            val piece = board.pieceAt(square)
            if (Pieces.side(piece) == board.side) {
                selected = square
                refreshPuzzle(puzzle, board, null, null)
            }
            return
        }

        if (square == selected) {
            selected = Sq.NONE
            refreshPuzzle(puzzle, board, null, null)
            return
        }

        val legal = board.generateLegalMoves()
        val move = legal.firstOrNull { it.from == selected && it.to == square }?.let { candidate ->
            if (candidate.isPromotion) {
                legal.firstOrNull {
                    it.from == candidate.from && it.to == candidate.to &&
                        it.promotion == Pieces.QUEEN
                }
            } else {
                candidate
            }
        }

        if (move == null) {
            val piece = board.pieceAt(square)
            selected = if (Pieces.side(piece) == board.side) square else Sq.NONE
            refreshPuzzle(puzzle, board, null, null)
            return
        }

        val correct = move.uci() == puzzle.solutionUci
        puzzleSolved = true
        selected = Sq.NONE
        val after = board.copy()
        after.makeMove(move)
        attempts.add(
            PuzzleAttempt(
                puzzle = puzzle,
                correct = correct,
                elapsedMillis = System.currentTimeMillis() - puzzleAttemptStarted,
            ),
        )
        val message = if (correct) {
            "Correct — ${puzzle.motif.lowercase()}."
        } else {
            "Not quite. The idea was ${puzzle.motif.lowercase()}."
        }
        refreshPuzzle(puzzle, after, message, correct)
    }

    fun skipPuzzle() {
        val puzzle = puzzles.getOrNull(puzzleIndex) ?: return
        if (puzzleSolved) return
        puzzleSolved = true
        attempts.add(
            PuzzleAttempt(
                puzzle = puzzle,
                correct = false,
                elapsedMillis = System.currentTimeMillis() - puzzleAttemptStarted,
            ),
        )
        val board = puzzleBoard ?: return
        refreshPuzzle(puzzle, board, "Skipped. The idea was ${puzzle.motif.lowercase()}.", false)
    }

    fun nextPuzzle() {
        if (puzzleIndex + 1 < puzzles.size) {
            puzzleIndex++
            showPuzzle()
        } else {
            beginGames()
        }
    }

    private fun refreshPuzzle(
        puzzle: AssessmentPuzzle,
        board: Board,
        feedback: String?,
        correct: Boolean?,
    ) {
        val legal = if (puzzleSolved) emptyList() else board.generateLegalMoves()
        val targets = if (selected != Sq.NONE) {
            legal.filter { it.from == selected }.map { it.to }.toSet()
        } else {
            emptySet()
        }
        val movable = legal.map { it.from }.toSet()
        val checkSquare = if (board.isInCheck(board.side)) board.kingSquare(board.side) else Sq.NONE
        _state.value = _state.value.copy(
            stage = AssessmentStage.PUZZLE,
            correctCount = attempts.count { it.correct },
            answeredCount = attempts.size,
            puzzle = PuzzleBoardState(
                index = puzzleIndex,
                total = puzzles.size,
                motif = puzzle.motif,
                prompt = puzzlePrompt(puzzle),
                squares = (0..127).map { board.pieceAt(it) },
                selected = selected,
                targets = targets,
                movable = movable,
                checkSquare = checkSquare,
                feedback = feedback,
                feedbackCorrect = correct,
                solved = puzzleSolved,
            ),
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
        )
    }

    private fun puzzlePrompt(puzzle: AssessmentPuzzle): String = when {
        puzzle.mates -> "White to move — find mate."
        puzzle.captures -> "White to move — win material."
        else -> "White to move — find the best move."
    }

    // ------------------------------------------------------------------ games

    private val gamePlan = listOf(
        Difficulty.FOUR_HUNDRED to Side.WHITE,
        Difficulty.EIGHT_HUNDRED to Side.BLACK,
    )

    private fun beginGames() {
        gameIndex = 0
        outcomes.clear()
        beginGame()
    }

    private fun beginGame() {
        val (difficulty, side) = gamePlan[gameIndex]
        playerSide = side
        game = ChessGame(TimeControl.UNLIMITED)
        game?.start(System.currentTimeMillis())
        gameStartedAt = System.currentTimeMillis()
        gameOutcomeRecorded = false
        engineThinking = false
        engineError = null
        selected = Sq.NONE
        _state.value = _state.value.copy(stage = AssessmentStage.GAME, engineError = null)
        refreshGame("Preparing the engine…")

        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(500)
                val active = game ?: break
                val elapsed = System.currentTimeMillis() - gameStartedAt
                if (!gameOutcomeRecorded) {
                    refreshGame()
                    if (elapsed >= GAME_TIME_LIMIT_MS) {
                        finishGame()
                        break
                    }
                    if (active.history.size >= MAX_GAME_PLIES) {
                        finishGame()
                        break
                    }
                }
            }
        }

        engineJob?.cancel()
        engineJob = viewModelScope.launch {
            val prepared = engineRepository.prepare()
            if (prepared.isFailure) {
                engineError = prepared.exceptionOrNull()?.message ?: "Engine unavailable"
                refreshGame()
                return@launch
            }
            maybeEngineMove()
        }
    }

    fun onGameSquare(square: Int) {
        val game = game ?: return
        if (gameOutcomeRecorded || engineThinking) return
        if (game.isOver || game.board.side != playerSide) return

        if (selected == Sq.NONE) {
            val piece = game.board.pieceAt(square)
            if (Pieces.side(piece) == playerSide) {
                selected = square
                refreshGame()
            }
            return
        }
        if (square == selected) {
            selected = Sq.NONE
            refreshGame()
            return
        }

        val legal = game.legalMoves()
        val move = legal.firstOrNull { it.from == selected && it.to == square }?.let { candidate ->
            if (candidate.isPromotion) {
                legal.firstOrNull {
                    it.from == candidate.from && it.to == candidate.to &&
                        it.promotion == Pieces.QUEEN
                }
            } else {
                candidate
            }
        }
        if (move == null) {
            val piece = game.board.pieceAt(square)
            selected = if (Pieces.side(piece) == playerSide) square else Sq.NONE
            refreshGame()
            return
        }

        selected = Sq.NONE
        game.play(move, System.currentTimeMillis())
        refreshGame()
        if (game.isOver) {
            finishGame()
        } else {
            maybeEngineMove()
        }
    }

    private fun maybeEngineMove() {
        val game = game ?: return
        if (gameOutcomeRecorded || engineThinking) return
        if (game.isOver || game.board.side == playerSide) return
        val difficulty = gamePlan[gameIndex].first
        val fen = game.board.toFen()
        engineThinking = true
        refreshGame()
        engineJob = viewModelScope.launch {
            val started = System.currentTimeMillis()
            val result = engineRepository.chooseMove(
                fen = fen,
                difficulty = difficulty,
                remainingMillis = 4_000L,
            ).getOrNull()
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < 350L) delay(350L - elapsed)
            engineThinking = false
            val active = game
            if (active == null || active.isOver || active.board.toFen() != fen) {
                refreshGame()
                return@launch
            }
            val move = result?.let { UciProtocol.toMove(it.uci, active.legalMoves()) }
            if (move == null) {
                engineError = "The engine did not return a legal move."
            } else {
                active.play(move, System.currentTimeMillis())
            }
            if (active.isOver) {
                finishGame()
            } else {
                maybeEngineMove()
            }
        }
    }

    fun resignGame() {
        val game = game ?: return
        if (gameOutcomeRecorded || game.isOver) return
        game.resign(playerSide, System.currentTimeMillis())
        finishGame()
    }

    fun nextGame() {
        if (!gameOutcomeRecorded) return
        if (gameIndex + 1 < gamePlan.size) {
            gameIndex++
            beginGame()
        } else {
            completeAssessment()
        }
    }

    /** Used only when the engine cannot start; puzzles still count. */
    fun skipGames() {
        if (engineError == null) return
        game = null
        completeAssessment()
    }

    private fun finishGame() {
        val game = game ?: return
        if (gameOutcomeRecorded) return
        gameOutcomeRecorded = true
        engineThinking = false
        engineJob?.cancel()
        tickerJob?.cancel()

        val (difficulty, _) = gamePlan[gameIndex]
        val score = scoreFor(game)
        outcomes.add(
            AssessmentGameOutcome(
                opponentElo = difficulty.elo,
                score = score,
                playerColor = playerSide,
                finished = game.isOver,
                elapsedMillis = System.currentTimeMillis() - gameStartedAt,
            ),
        )
        val text = when {
            score >= 0.99 -> "You won."
            score <= 0.01 -> "You lost."
            else -> "Draw."
        }
        refreshGame(resultText = text)
    }

    /** Result from the student's point of view. An unfinished capped game is judged on material. */
    private fun scoreFor(game: ChessGame): Double {
        val status = game.status
        return when {
            status is com.gmaster.app.domain.chess.GameStatus.Checkmate ->
                if (status.winner == playerSide) 1.0 else 0.0
            status is com.gmaster.app.domain.chess.GameStatus.Resigned ->
                if (status.winner == playerSide) 1.0 else 0.0
            status.isGameOver -> 0.5
            else -> {
                val balance = materialBalance(game.board, playerSide)
                when {
                    balance >= 2 -> 1.0
                    balance <= -2 -> 0.0
                    else -> 0.5
                }
            }
        }
    }

    private fun materialBalance(board: Board, side: Side): Int {
        var balance = 0
        for (square in 0..127) {
            if (!Sq.isValid(square)) continue
            val piece = board.pieceAt(square)
            val owner = Pieces.side(piece) ?: continue
            val value = when (Pieces.type(piece)) {
                Pieces.PAWN -> 1
                Pieces.KNIGHT, Pieces.BISHOP -> 3
                Pieces.ROOK -> 5
                Pieces.QUEEN -> 9
                else -> 0
            }
            balance += if (owner == side) value else -value
        }
        return balance
    }

    private fun refreshGame(resultText: String? = null) {
        val game = game
        val state = _state.value
        if (game == null) {
            _state.value = state.copy(stage = AssessmentStage.GAME, game = null)
            return
        }
        val board = game.board
        val legal = if (game.isOver || engineThinking) emptyList() else game.legalMoves()
        val targets = if (selected != Sq.NONE) {
            legal.filter { it.from == selected }.map { it.to }.toSet()
        } else {
            emptySet()
        }
        val checkSquare = if (board.isInCheck(board.side)) board.kingSquare(board.side) else Sq.NONE
        val statusText = when {
            engineError != null -> engineError!!
            resultText != null -> resultText
            engineThinking -> "Stockfish is thinking…"
            game.isOver -> game.status.description(board.side)
            board.side == playerSide -> "Your move"
            else -> "Stockfish to move"
        }
        _state.value = state.copy(
            stage = AssessmentStage.GAME,
            game = AssessmentGameState(
                index = gameIndex,
                total = gamePlan.size,
                opponentElo = gamePlan[gameIndex].first.elo,
                playerSide = playerSide,
                squares = (0..127).map { board.pieceAt(it) },
                selected = selected,
                targets = targets,
                movable = (0..127).filter { Pieces.side(board.pieceAt(it)) == playerSide }
                    .toSet(),
                lastMove = game.history.lastOrNull()?.move,
                checkSquare = checkSquare,
                thinking = engineThinking,
                statusText = statusText,
                resultText = if (gameOutcomeRecorded) {
                    resultText ?: _state.value.game?.resultText
                } else {
                    null
                },
                canMove = !game.isOver && !engineThinking && board.side == playerSide &&
                    !gameOutcomeRecorded,
            ),
            games = outcomes.toList(),
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
            engineError = engineError,
        )
    }

    // ------------------------------------------------------------------ result

    private fun completeAssessment() {
        tickerJob?.cancel()
        engineJob?.cancel()
        val estimate = AssessmentEstimator.estimate(attempts, outcomes)
        val duration = System.currentTimeMillis() - startedAt
        val record = AssessmentRecordEntity(
            completedAt = System.currentTimeMillis(),
            estimateElo = estimate.elo,
            lowElo = estimate.low,
            highElo = estimate.high,
            puzzleCorrect = attempts.count { it.correct },
            puzzleTotal = puzzles.size,
            gameScoreTenths = (outcomes.sumOf { it.score } * 10).toInt(),
            durationMs = duration,
            mode = if (reassessment) "REASSESS" else "INITIAL",
        )
        viewModelScope.launch {
            val inserted = runCatching { assessmentDao.insert(record) }
            if (inserted.isFailure) {
                _state.value = _state.value.copy(
                    persistenceError = "Could not save the result. Try again.",
                )
                return@launch
            }
            // Record first, then the completion flag: a crash between the two repeats the
            // assessment instead of silently skipping it without evidence.
            settingsRepository.completeAssessment(estimate.elo, estimate.low, estimate.high)
            _state.value = _state.value.copy(
                stage = AssessmentStage.SUMMARY,
                estimate = estimate,
                game = null,
                elapsedSeconds = (duration / 1000).toInt(),
            )
        }
    }

    companion object {
        private const val GAME_TIME_LIMIT_MS = 60_000L
        private const val MAX_GAME_PLIES = 30

        fun factory(container: AppContainer, reassessment: Boolean, playerName: String) =
            viewModelFactory {
                initializer {
                    AssessmentViewModel(
                        settingsRepository = container.settingsRepository,
                        assessmentDao = container.assessmentRecordDao,
                        engineRepository = container.engineRepository,
                        reassessment = reassessment,
                        playerName = playerName,
                    )
                }
            }
    }
}
