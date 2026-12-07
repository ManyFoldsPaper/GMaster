package com.gmaster.app.domain.game

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pgn
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.San
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.model.TimeControl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One move plus everything needed to undo or display it. */
data class PlayedMove(
    val move: Move,
    val san: String,
    val by: Side,
    val capturedType: Int,
    val fenBefore: String,
    val fenAfter: String,
    val clockWhiteBefore: Long,
    val clockBlackBefore: Long,
)

sealed interface PlayResult {
    data class Ok(val move: Move, val san: String) : PlayResult
    data object Illegal : PlayResult
    data object GameOver : PlayResult
    data class TimedOut(val side: Side) : PlayResult
}

/**
 * A complete local chess game: rules, history, clocks, draw detection and PGN.
 *
 * The class owns a mutable [Board] but exposes immutable snapshots for the UI.
 * Every method that consumes wall-clock time takes `nowMillis` explicitly so the
 * engine stays deterministic and unit-testable.
 */
class ChessGame(
    val timeControl: TimeControl,
    val startFen: String = Board.START_FEN,
) {
    var board: Board = Board.fromFen(startFen)
        private set

    val clock = ChessClock(timeControl.initialMillis)

    private val historyList = mutableListOf<PlayedMove>()
    val history: List<PlayedMove> get() = historyList

    var status: GameStatus = GameStatus.Ongoing
        private set

    var startedAtMillis: Long? = null
        private set
    var finishedAtMillis: Long? = null
        private set

    private val repetition = mutableMapOf<String, Int>()
    private val repetitionKeys = mutableListOf<String>()

    init {
        repetitionKeys.add(board.positionKey())
        repetition[repetitionKeys.first()] = 1
        status = computeStatus()
    }

    val isOver: Boolean get() = status.isGameOver

    /** Side that the board is oriented for. White is the default. */
    val sideToMove: Side get() = board.side

    fun start(nowMillis: Long) {
        if (startedAtMillis != null) return
        startedAtMillis = nowMillis
        clock.start(board.side, nowMillis)
    }

    fun legalMoves(): List<Move> = if (isOver) emptyList() else board.generateLegalMoves()

    fun legalMovesFrom(square: Int): List<Move> =
        legalMoves().filter { it.from == square }

    fun squareAt(square: Int): Int = board.pieceAt(square)

    fun play(move: Move, nowMillis: Long): PlayResult {
        if (isOver) return PlayResult.GameOver

        val legal = board.generateLegalMoves()
        val exact = legal.firstOrNull {
            it.from == move.from &&
                it.to == move.to &&
                it.promotion == move.promotion
        } ?: return PlayResult.Illegal

        val flagged = clock.tick(nowMillis)
        if (flagged != null) {
            finish(GameStatus.Timeout(flagged.opposite()), nowMillis)
            return PlayResult.TimedOut(flagged)
        }

        if (startedAtMillis == null) start(nowMillis)

        val fenBefore = board.toFen()
        val whiteBefore = clock.whiteMillis
        val blackBefore = clock.blackMillis
        val san = San.of(board, exact, legal)
        val mover = board.side
        val capturedType = if (exact.enPassant) {
            Pieces.PAWN
        } else {
            Pieces.type(board.pieceAt(exact.to))
        }

        board.makeMove(exact)
        historyList.add(
            PlayedMove(
                move = exact,
                san = san,
                by = mover,
                capturedType = capturedType,
                fenBefore = fenBefore,
                fenAfter = board.toFen(),
                clockWhiteBefore = whiteBefore,
                clockBlackBefore = blackBefore,
            ),
        )
        repetitionKeys.add(board.positionKey())
        repetitionKeys.last().let { key ->
            repetition[key] = (repetition[key] ?: 0) + 1
        }

        status = computeStatus()
        if (status.isGameOver) {
            finish(status, nowMillis)
        } else {
            clock.switchTo(board.side, nowMillis)
        }
        return PlayResult.Ok(exact, san)
    }

    /** Charges elapsed time and ends the game if a flag fell. */
    fun tick(nowMillis: Long): GameStatus {
        if (isOver) return status
        val flagged = clock.tick(nowMillis) ?: return status
        finish(GameStatus.Timeout(flagged.opposite()), nowMillis)
        return status
    }

    fun resign(side: Side, nowMillis: Long) {
        if (isOver) return
        finish(GameStatus.Resigned(side.opposite()), nowMillis)
    }

    fun undo(nowMillis: Long): Boolean {
        val last = historyList.removeLastOrNull() ?: return false
        board = Board.fromFen(last.fenBefore)
        clock.restore(
            white = last.clockWhiteBefore,
            black = last.clockBlackBefore,
            active = board.side,
            nowMillis = nowMillis,
        )
        finishedAtMillis = null

        repetitionKeys.removeLastOrNull()
        rebuildRepetition()
        status = computeStatus()
        return true
    }

    private fun rebuildRepetition() {
        repetition.clear()
        for (key in repetitionKeys) repetition[key] = (repetition[key] ?: 0) + 1
    }

    private fun finish(result: GameStatus, nowMillis: Long) {
        status = result
        finishedAtMillis = nowMillis
        clock.stop(nowMillis)
    }

    private fun computeStatus(): GameStatus {
        val legal = board.generateLegalMoves()
        if (legal.isEmpty()) {
            return if (board.isInCheck(board.side)) {
                GameStatus.Checkmate(board.side.opposite())
            } else {
                GameStatus.Stalemate
            }
        }
        if (board.hasInsufficientMaterial()) return GameStatus.DrawInsufficientMaterial
        if (board.halfmoveClock >= 100) return GameStatus.DrawFiftyMove
        if ((repetition[board.positionKey()] ?: 0) >= 3) return GameStatus.DrawRepetition
        return if (board.isInCheck(board.side)) GameStatus.Check else GameStatus.Ongoing
    }

    val durationMillis: Long
        get() {
            val start = startedAtMillis ?: return 0L
            val end = finishedAtMillis ?: start
            return (end - start).coerceAtLeast(0L)
        }

    fun pgn(whiteName: String = "Player", blackName: String = "Player"): String {
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val result = Pgn.resultString(status)
        return buildString {
            appendLine("[Event \"GMaster local game\"]")
            appendLine("[Site \"Offline\"]")
            appendLine("[Date \"$date\"]")
            appendLine("[Round \"-\"]")
            appendLine("[White \"$whiteName\"]")
            appendLine("[Black \"$blackName\"]")
            appendLine("[Result \"$result\"]")
            appendLine("[TimeControl \"${timeControl.label}\"]")
            appendLine("[Termination \"${termination()}\"]")
            if (startFen != Board.START_FEN) {
                appendLine("[SetUp \"1\"]")
                appendLine("[FEN \"$startFen\"]")
            }
            appendLine()
            append(Pgn.movesText(historyList.map { it.san }, result))
        }
    }

    fun termination(): String = when (val current = status) {
        is GameStatus.Checkmate -> "checkmate"
        GameStatus.Stalemate -> "stalemate"
        GameStatus.DrawFiftyMove -> "fifty-move rule"
        GameStatus.DrawRepetition -> "threefold repetition"
        GameStatus.DrawInsufficientMaterial -> "insufficient material"
        is GameStatus.Resigned -> "resignation"
        is GameStatus.Timeout -> "timeout"
        GameStatus.Ongoing, GameStatus.Check -> "unterminated"
    }

    /** Material captured by [side], as a list of [Pieces] types. */
    fun capturedBy(side: Side): List<Int> = historyList
        .filter { it.by == side && it.capturedType != Pieces.EMPTY }
        .map { it.capturedType }
}
