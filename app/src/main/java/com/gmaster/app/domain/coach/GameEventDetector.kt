package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.game.PlayedMove

/**
 * Turns the game history into the single most recent [CoachEvent]. Everything here is
 * derived from the board, not from heuristics, so the composer cannot claim a tactic
 * that did not happen.
 */
object GameEventDetector {

    /** The event the coach should talk about right now, or null for a silent position. */
    fun latest(history: List<PlayedMove>, status: GameStatus): CoachEvent? {
        CoachEvent.terminal(status)?.let { return it }
        if (history.isEmpty()) return CoachEvent.GameStart
        return moveEvent(history.last())
    }

    private fun moveEvent(played: PlayedMove): CoachEvent {
        val before = Board.fromFen(played.fenBefore)
        val after = Board.fromFen(played.fenAfter)
        val movedType = Pieces.type(before.pieceAt(played.move.from))
        val givesCheck = after.isInCheck(after.side)
        return CoachEvent.Move(
            by = played.by,
            san = played.san,
            movedType = movedType,
            capturedType = played.capturedType,
            promotionType = played.move.promotion,
            givesCheck = givesCheck,
            missedMate = missedMate(before, played.move),
        )
    }

    /**
     * True when, in the position before [played], a legal move other than [played]
     * would have delivered checkmate. Pure move generation, so it is exact.
     */
    fun missedMate(before: Board, played: Move): Boolean {
        for (candidate in before.generateLegalMoves()) {
            if (sameMove(candidate, played)) continue
            val copy = before.copy()
            copy.makeMove(candidate)
            val defender = copy.side
            if (copy.isInCheck(defender) && copy.generateLegalMoves().isEmpty()) {
                return true
            }
        }
        return false
    }

    private fun sameMove(a: Move, b: Move): Boolean =
        a.from == b.from && a.to == b.to && a.promotion == b.promotion
}
