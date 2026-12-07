package com.gmaster.app.engine

import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.game.ChessGame
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.TimeControl
import kotlin.random.Random

/**
 * Provisional self-play calibration harness.
 *
 * It plays real games between two difficulty settings of the bundled engine and reports
 * the score. Results are indicative only: the final ladder calibration is Phase 14 work
 * and must use many more games, opening diversity and proper rating statistics. The
 * harness never invents an engine result; every move comes from Stockfish and every
 * move is validated by the 0x88 rules engine.
 */
data class SelfPlayGame(
    val whiteElo: Int,
    val blackElo: Int,
    val plies: Int,
    val result: String,
    val adjudicated: Boolean,
)

data class SelfPlayReport(val games: List<SelfPlayGame>) {
    fun scoreFor(elo: Int): Double = games.sumOf { game ->
        val white = game.whiteElo == elo
        val black = game.blackElo == elo
        when {
            !white && !black -> 0.0
            game.result == "1-0" && white -> 1.0
            game.result == "0-1" && black -> 1.0
            game.result == "1/2-1/2" -> 0.5
            else -> 0.0
        }
    }

    fun summary(): String = buildString {
        games.forEachIndexed { index, game ->
            appendLine(
                "game ${index + 1}: ${game.whiteElo} (W) vs ${game.blackElo} (B) " +
                    "-> ${game.result} after ${game.plies} plies" +
                    if (game.adjudicated) " [material adjudication]" else "",
            )
        }
        val elos = games.flatMap { listOf(it.whiteElo, it.blackElo) }.distinct()
        elos.forEach { elo ->
            appendLine("Elo $elo score: ${"%.2f".format(scoreFor(elo))} / ${games.size}")
        }
    }
}

object SelfPlayHarness {

    /**
     * Plays [games] games alternating colours. A game stops at checkmate/draw or after
     * [maxPlies], where it is adjudicated by material. [remainingMillis] controls the
     * engine's per-move time budget through the same ladder used in the app.
     */
    suspend fun play(
        repository: EngineRepository,
        weaker: Difficulty,
        stronger: Difficulty,
        games: Int = 4,
        maxPlies: Int = 40,
        remainingMillis: Long = 2_000L,
        onGame: (SelfPlayGame) -> Unit = {},
    ): SelfPlayReport {
        val results = mutableListOf<SelfPlayGame>()
        repeat(games) { index ->
            val weakerIsWhite = index % 2 == 0
            val white = if (weakerIsWhite) weaker else stronger
            val black = if (weakerIsWhite) stronger else weaker
            val game = ChessGame(TimeControl.UNLIMITED)
            repository.newGame()
            var now = 1_000L
            var ply = 0
            while (!game.isOver && ply < maxPlies) {
                val side = game.board.side
                val difficulty = if (side == Side.WHITE) white else black
                val answer = repository.chooseMove(
                    fen = game.board.toFen(),
                    difficulty = difficulty,
                    remainingMillis = remainingMillis,
                    seed = Random.nextLong(),
                ).getOrElse { error ->
                    throw IllegalStateException(
                        "engine failed on ply $ply (${difficulty.label}): ${error.message}",
                        error,
                    )
                }
                val legal = game.legalMoves()
                val move = UciProtocol.toMove(answer.uci, legal)
                    ?: throw IllegalStateException(
                        "engine returned illegal move ${answer.uci} on ply $ply",
                    )
                game.play(move, now)
                now += 10
                ply++
            }
            val result = when (val status = game.status) {
                is GameStatus.Checkmate -> if (status.winner == Side.WHITE) "1-0" else "0-1"
                is GameStatus.Resigned -> if (status.winner == Side.WHITE) "1-0" else "0-1"
                is GameStatus.Timeout -> if (status.winner == Side.WHITE) "1-0" else "0-1"
                GameStatus.Ongoing, GameStatus.Check -> materialResult(game)
                else -> "1/2-1/2"
            }
            val record = SelfPlayGame(
                whiteElo = white.elo,
                blackElo = black.elo,
                plies = ply,
                result = result,
                adjudicated = game.status is GameStatus.Ongoing || game.status is GameStatus.Check,
            )
            results += record
            onGame(record)
        }
        return SelfPlayReport(results)
    }

    private fun materialResult(game: ChessGame): String {
        var white = 0
        var black = 0
        for (square in 0..127) {
            val piece = game.board.pieceAt(square)
            val value = when (Pieces.type(piece)) {
                Pieces.PAWN -> 1
                Pieces.KNIGHT, Pieces.BISHOP -> 3
                Pieces.ROOK -> 5
                Pieces.QUEEN -> 9
                else -> 0
            }
            when (Pieces.side(piece)) {
                Side.WHITE -> white += value
                Side.BLACK -> black += value
                null -> Unit
            }
        }
        return when {
            white - black >= 3 -> "1-0"
            black - white >= 3 -> "0-1"
            else -> "1/2-1/2"
        }
    }
}
