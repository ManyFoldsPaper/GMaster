package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Side

/**
 * A single chess fact the coach is allowed to talk about. The dialogue composer only
 * ever sees these values, so it can never invent a tactic the board does not support.
 *
 * Phase 4.5 covers the exact, board-verifiable subset: game start, ordinary moves,
 * captures, promotions, checks, missed mate-in-one, and terminal results. Engine-eval
 * events (blunder/brilliant via centipawn loss), forks, pins, opening deviation and
 * endgame errors are the other half of Phase 4.
 */
sealed interface CoachEvent {

    /** Before the first move. */
    data object GameStart : CoachEvent

    /**
     * The most recent move, with the facts we could verify about it.
     *
     * @param by side that moved
     * @param san standard algebraic notation of the move
     * @param movedType [com.gmaster.app.domain.chess.Pieces] type that moved (KING, etc.)
     * @param capturedType piece type captured, or 0 if nothing was taken
     * @param promotionType piece type promoted to, or 0 if not a promotion
     * @param givesCheck whether the move gives check (but not mate)
     * @param missedMate whether a different move would have been mate in one
     */
    data class Move(
        val by: Side,
        val san: String,
        val movedType: Int,
        val capturedType: Int,
        val promotionType: Int,
        val givesCheck: Boolean,
        val missedMate: Boolean,
    ) : CoachEvent

    data class Mate(val winner: Side) : CoachEvent
    data object Stalemate : CoachEvent
    data class Draw(val reason: String) : CoachEvent
    data class Resigned(val winner: Side) : CoachEvent
    data class Timeout(val winner: Side) : CoachEvent

    companion object {
        /** Maps a terminal [GameStatus] to its coach event, or null if still running. */
        fun terminal(status: GameStatus): CoachEvent? = when (status) {
            is GameStatus.Checkmate -> Mate(status.winner)
            GameStatus.Stalemate -> Stalemate
            GameStatus.DrawFiftyMove -> Draw("fifty-move rule")
            GameStatus.DrawRepetition -> Draw("repetition")
            GameStatus.DrawInsufficientMaterial -> Draw("insufficient material")
            is GameStatus.Resigned -> Resigned(status.winner)
            is GameStatus.Timeout -> Timeout(status.winner)
            GameStatus.Ongoing, GameStatus.Check -> null
        }
    }
}
