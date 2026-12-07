package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.engine.EngineBudget
import com.gmaster.app.domain.engine.EngineResult
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.model.CoachId
import kotlin.random.Random

/**
 * How a coach turns the engine's candidate moves into its own move.
 *
 * Personality never overrides legality or soundness: every candidate is a real engine
 * line inside a centipawn-loss budget, and the style weights only reorder moves the
 * engine already considers playable. Precision-first coaches ignore the style weights
 * entirely and always play the best line.
 */
data class CoachStyle(
    /** Preference for captures, checks and pressure near the king. */
    val aggression: Double,
    /** Preference for development, the centre and king safety. */
    val positional: Double,
    /** Preference for forcing, tactical moves. */
    val tactical: Double,
    /** Maximum centipawn loss the style may spend at full-strength levels. */
    val cpBudget: Int,
    /** 0 = always best; higher values let style outweigh a small evaluation gap. */
    val bias: Double,
    /** Ira and ManyFolds play the objectively best move. */
    val alwaysBest: Boolean = false,
)

object CoachStyles {
    fun of(id: CoachId): CoachStyle = when (id) {
        CoachId.TABEEN -> CoachStyle(
            aggression = 0.80,
            positional = 0.15,
            tactical = 0.55,
            cpBudget = 90,
            bias = 0.60,
        )
        CoachId.MATTHEW -> CoachStyle(
            aggression = 0.10,
            positional = 0.85,
            tactical = 0.15,
            cpBudget = 50,
            bias = 0.55,
        )
        CoachId.MANYFOLDS -> CoachStyle(
            aggression = 0.0,
            positional = 0.0,
            tactical = 0.0,
            cpBudget = 0,
            bias = 0.0,
            alwaysBest = true,
        )
        CoachId.RADIT -> CoachStyle(
            aggression = 0.45,
            positional = 0.10,
            tactical = 0.90,
            cpBudget = 80,
            bias = 0.60,
        )
        CoachId.IRA -> CoachStyle(
            aggression = 0.0,
            positional = 0.0,
            tactical = 0.0,
            cpBudget = 0,
            bias = 0.0,
            alwaysBest = true,
        )
    }
}

/**
 * Chooses among engine-approved lines using a bounded style score.
 *
 * At weak levels the difficulty ladder's own candidate window and randomness still
 * decide how wide the choice is, so a coach cannot secretly play far above its rating.
 * At limited-strength levels (UCI_Elo) the style may only spend [CoachStyle.cpBudget].
 */
object StyleSelector {

    fun choose(
        result: EngineResult,
        budget: EngineBudget,
        style: CoachStyle,
        board: Board,
        ply: Int,
        random: Random,
    ): String? {
        val lines = result.lines.sortedBy { it.multipv }
        if (lines.isEmpty()) return result.bestMove
        if (style.alwaysBest) return result.bestMove ?: lines.first().bestMove

        val legal = board.generateLegalMoves()
        val best = lines.maxOf { UciProtocol.centipawns(it.score) }
        val window = if (budget.useLimitStrength) style.cpBudget else budget.cpWindow
        val pool = lines.mapNotNull { line ->
            val loss = best - UciProtocol.centipawns(line.score)
            if (loss > window) return@mapNotNull null
            val uci = line.bestMove ?: return@mapNotNull null
            val move = UciProtocol.toMove(uci, legal) ?: return@mapNotNull null
            Candidate(uci, loss, move)
        }
        if (pool.isEmpty()) return result.bestMove ?: lines.first().bestMove
        if (pool.size == 1) return pool.first().uci

        val weights = pool.map { candidate ->
            val quality = if (budget.useLimitStrength) {
                (1.0 - candidate.loss.toDouble() / (window + 1.0)).coerceAtLeast(0.12)
            } else if (candidate.loss == 0) {
                (1.0 - budget.randomness.toDouble()) +
                    budget.randomness.toDouble() / pool.size
            } else {
                budget.randomness.toDouble() / pool.size
            }
            val styleFit = fit(style, board, candidate.move, ply)
            val styleFactor = (1.0 - style.bias) + 2.0 * style.bias * styleFit
            (quality * styleFactor).coerceAtLeast(0.0001)
        }

        var roll = random.nextDouble() * weights.sum()
        for (index in pool.indices) {
            roll -= weights[index]
            if (roll <= 0.0) return pool[index].uci
        }
        return pool.last().uci
    }

    private data class Candidate(val uci: String, val loss: Int, val move: Move)

    /** Style score in 0..1 for one candidate, all from board facts. */
    private fun fit(style: CoachStyle, board: Board, move: Move, ply: Int): Double {
        val after = board.copy()
        after.makeMove(move)
        val mover = board.side
        val opponent = mover.opposite()

        val capturedType = if (move.enPassant) Pieces.PAWN else Pieces.type(board.pieceAt(move.to))
        val capture = worth(capturedType) / 5.0
        val check = after.isInCheck(opponent)
        val castle = move.castle
        val type = Pieces.type(after.pieceAt(move.to))
        val homeRank = if (mover == Side.WHITE) 0 else 7
        val develops = (type == Pieces.KNIGHT || type == Pieces.BISHOP) &&
            Sq.rank(move.from) == homeRank && ply < 24
        val central = isCentral(move.to) || centreSquares.any { after.pieceAttacks(move.to, it) }
        val fork = forkCount(after, move.to, mover) >= 2
        val kingPressure = kingPressure(after, move.to, opponent)
        val earlyQueen = type == Pieces.QUEEN && ply < 12

        val aggression = (
            0.45 * capture +
                0.35 * if (check) 1.0 else 0.0 +
                0.20 * kingPressure
            ).coerceIn(0.0, 1.0)
        val positional = (
            0.40 * if (develops) 1.0 else 0.0 +
                0.40 * if (central) 1.0 else 0.0 +
                0.20 * if (castle) 1.0 else 0.0 -
                0.20 * if (earlyQueen) 1.0 else 0.0
            ).coerceIn(0.0, 1.0)
        val tactical = (
            0.35 * if (check) 1.0 else 0.0 +
                0.30 * capture +
                0.35 * if (fork) 1.0 else 0.0
            ).coerceIn(0.0, 1.0)

        val total = style.aggression + style.positional + style.tactical
        if (total <= 0.0) return 0.0
        return (
            style.aggression * aggression +
                style.positional * positional +
                style.tactical * tactical
            ) / total
    }

    private fun forkCount(after: Board, from: Int, by: Side): Int {
        var count = 0
        for (square in 0..127) {
            if (!Sq.isValid(square)) continue
            val piece = after.pieceAt(square)
            val side = Pieces.side(piece) ?: continue
            if (side == by) continue
            if (worth(Pieces.type(piece)) < 3) continue
            if (after.pieceAttacks(from, square)) count++
        }
        return count
    }

    private fun kingPressure(after: Board, from: Int, kingSide: Side): Double {
        val king = after.kingSquare(kingSide)
        if (king < 0) return 0.0
        var squares = 0
        var attacked = 0
        for (delta in KING_DELTAS) {
            val square = king + delta
            if (!Sq.isValid(square)) continue
            squares++
            if (after.pieceAttacks(from, square)) attacked++
        }
        return if (squares == 0) 0.0 else attacked.toDouble() / squares
    }

    private fun isCentral(square: Int): Boolean =
        Sq.file(square) in 3..4 && Sq.rank(square) in 3..4

    private fun worth(type: Int): Int = when (type) {
        Pieces.PAWN -> 1
        Pieces.KNIGHT, Pieces.BISHOP -> 3
        Pieces.ROOK -> 5
        Pieces.QUEEN -> 9
        else -> 0
    }

    private val centreSquares = intArrayOf(
        Sq.of(3, 3),
        Sq.of(4, 3),
        Sq.of(3, 4),
        Sq.of(4, 4),
    )

    private val KING_DELTAS = intArrayOf(16, -16, 1, -1, 17, 15, -15, -17)
}
