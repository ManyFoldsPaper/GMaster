package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.game.PlayedMove

/** Which stage of the game a position is in, from material and move number. */
enum class GamePhase {
    OPENING,
    MIDDLEGAME,
    ENDGAME,
}

/**
 * What a played move actually accomplishes, derived only from the two positions.
 *
 * Everything here is a board fact: which piece moved, where it landed, what it now
 * attacks, whether it forks or pins, whether it develops, and so on. The dialogue
 * composer uses these fields to explain a move instead of merely echoing its notation.
 * No engine evaluation is involved, so an explanation is always instant and can never
 * invent a tactic.
 */
data class MoveExplanation(
    val san: String,
    val by: Side,
    val movedType: Int,
    val fromSquare: String,
    val toSquare: String,
    val capturedType: Int,
    val promotionType: Int,
    val givesCheck: Boolean,
    val castles: Boolean,
    /** A knight/bishop left its home rank early in the game. */
    val develops: Boolean,
    /** The piece landed on d4/e4/d5/e5. */
    val occupiesCentre: Boolean,
    /** The moved piece now attacks a central square it does not stand on. */
    val controlsCentre: Boolean,
    /** Enemy piece types the moved piece now attacks (never the king; see [givesCheck]). */
    val attackedTypes: List<Int>,
    /** Enemy piece types the moved piece attacks with value >= a minor piece. */
    val forkTargets: List<Int> = emptyList(),
    /** Enemy piece types newly pinned by this move. */
    val pinnedTargets: List<Int> = emptyList(),
    /** The moved piece is attacked and undefended where it landed. */
    val movedPieceHanging: Boolean = false,
    /** A genuine sacrifice: a minor piece or better is left hanging. */
    val isSacrifice: Boolean = false,
    /** This move left the curated opening book after following it. */
    val openingDeviation: Boolean = false,
    /** A different legal move in the previous position was mate in one. */
    val missedMate: Boolean,
    /** The move was forced, so the player had no choice. */
    val onlyLegalMove: Boolean,
    val phase: GamePhase = GamePhase.OPENING,
) {
    val isCapture: Boolean get() = capturedType != 0
    val isPromotion: Boolean get() = promotionType != 0
    val isFork: Boolean get() = forkTargets.size >= 2
    val createsPin: Boolean get() = pinnedTargets.isNotEmpty()

    companion object {
        private val CENTRE = intArrayOf(
            Sq.of(3, 3), // d4
            Sq.of(4, 3), // e4
            Sq.of(3, 4), // d5
            Sq.of(4, 4), // e5
        )

        /**
         * @param plyIndex index of the move in the game history; used to decide whether
         *   the move still counts as early development.
         * @param history the game so far (including [played]); used by [OpeningBook].
         * @param missedMate pass a known result to avoid recomputing the exact search.
         */
        fun of(
            played: PlayedMove,
            plyIndex: Int,
            history: List<PlayedMove> = emptyList(),
            missedMate: Boolean? = null,
        ): MoveExplanation {
            val before = Board.fromFen(played.fenBefore)
            val after = Board.fromFen(played.fenAfter)
            val move = played.move
            val side = played.by
            val piece = after.pieceAt(move.to)
            val type = Pieces.type(piece)
            val homeRank = if (side == Side.WHITE) 0 else 7

            val develops = (type == Pieces.KNIGHT || type == Pieces.BISHOP) &&
                Sq.rank(move.from) == homeRank &&
                plyIndex < 24

            val occupiesCentre = move.to in CENTRE
            val controlsCentre = CENTRE.any {
                it != move.to && after.pieceAttacks(move.to, it)
            }

            val attacked = ArrayList<Int>(2)
            val forks = ArrayList<Int>(2)
            for (square in 0..127) {
                if (!Sq.isValid(square)) continue
                val target = after.pieceAt(square)
                if (target == Pieces.EMPTY) continue
                val targetSide = Pieces.side(target) ?: continue
                if (targetSide == side) continue
                val targetType = Pieces.type(target)
                if (targetType == Pieces.KING) continue
                if (!after.pieceAttacks(move.to, square)) continue
                if (targetType !in attacked) attacked.add(targetType)
                if (worth(targetType) >= 3) forks.add(targetType)
            }

            val newPins = after.pinnedSquares(side)
                .filter { it !in before.pinnedSquares(side) }
                .map { Pieces.type(after.pieceAt(it)) }
                .filter { it != Pieces.KING }
                .distinct()

            val prefix = if (history.isNotEmpty()) {
                history.take(plyIndex + 1).map { it.move.uci() }
            } else {
                emptyList()
            }

            return MoveExplanation(
                san = played.san,
                by = side,
                movedType = type,
                fromSquare = Sq.name(move.from),
                toSquare = Sq.name(move.to),
                capturedType = played.capturedType,
                promotionType = move.promotion,
                givesCheck = after.isInCheck(after.side),
                castles = move.castle,
                develops = develops,
                occupiesCentre = occupiesCentre,
                controlsCentre = controlsCentre,
                attackedTypes = attacked,
                forkTargets = forks,
                pinnedTargets = newPins,
                movedPieceHanging = isSacrifice(played),
                isSacrifice = isSacrifice(played),
                openingDeviation = OpeningBook.isDeviation(prefix),
                missedMate = missedMate ?: GameEventDetector.missedMate(before, move),
                onlyLegalMove = before.generateLegalMoves().size <= 1,
                phase = phaseOf(before),
            )
        }

        /**
         * A minor piece or better left attacked and undefended where it landed. This is
         * a board fact (not a judgement), so the composer may safely call it a sacrifice.
         */
        fun isSacrifice(played: PlayedMove): Boolean {
            val after = Board.fromFen(played.fenAfter)
            val to = played.move.to
            val type = Pieces.type(after.pieceAt(to))
            if (worth(type) < 3) return false
            val opponent = played.by.opposite()
            return after.isSquareAttacked(to, opponent) &&
                !after.isSquareAttacked(to, played.by)
        }

        /** Opening by move number, endgame by remaining non-pawn material. */
        fun phaseOf(board: Board): GamePhase {
            var material = 0
            for (square in 0..127) {
                if (!Sq.isValid(square)) continue
                material += when (Pieces.type(board.pieceAt(square))) {
                    Pieces.KNIGHT, Pieces.BISHOP -> 3
                    Pieces.ROOK -> 5
                    Pieces.QUEEN -> 9
                    else -> 0
                }
            }
            return when {
                material <= 16 -> GamePhase.ENDGAME
                board.fullmoveNumber <= 10 -> GamePhase.OPENING
                else -> GamePhase.MIDDLEGAME
            }
        }

        private fun worth(type: Int): Int = when (type) {
            Pieces.PAWN -> 1
            Pieces.KNIGHT, Pieces.BISHOP -> 3
            Pieces.ROOK -> 5
            Pieces.QUEEN -> 9
            else -> 0
        }
    }
}
