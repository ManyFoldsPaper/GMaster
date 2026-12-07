package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.San
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.game.ChessGame
import com.gmaster.app.domain.game.PlayedMove
import com.gmaster.app.domain.model.TimeControl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveExplanationTest {

    private fun play(vararg sans: String): List<PlayedMove> {
        val game = ChessGame(TimeControl.UNLIMITED)
        for (san in sans) {
            val move = game.legalMoves().first { San.of(game.board, it, game.legalMoves()) == san }
            game.play(move, 0L)
        }
        return game.history
    }

    @Test
    fun centralPawnMoveClaimsTheCentre() {
        val played = play("e4").single()
        val explanation = MoveExplanation.of(played, 0)
        assertTrue(explanation.occupiesCentre)
        assertTrue(explanation.controlsCentre)
        assertFalse(explanation.develops)
        assertTrue(explanation.toSquare == "e4")
    }

    @Test
    fun knightMoveIsDescribedAsDevelopmentThatControlsTheCentre() {
        val played = play("Nf3").single()
        val explanation = MoveExplanation.of(played, 0)
        assertTrue(explanation.develops)
        assertTrue(explanation.controlsCentre)
        assertFalse(explanation.givesCheck)
        assertFalse(explanation.missedMate)
    }

    @Test
    fun bishopMoveNamesThePieceItAttacks() {
        val played = play("e4", "e5", "Nf3", "Nc6", "Bb5").last()
        val explanation = MoveExplanation.of(played, 4)
        assertTrue(
            "Bb5 should attack the knight: ${explanation.attackedTypes}",
            explanation.attackedTypes.contains(Pieces.KNIGHT),
        )
    }

    @Test
    fun captureCarriesTheCapturedType() {
        val played = play("e4", "d5", "exd5").last()
        val explanation = MoveExplanation.of(played, 2)
        assertTrue(explanation.isCapture)
        assertTrue(explanation.capturedType == Pieces.PAWN)
    }

    @Test
    fun castlingIsRecognisedAndDoesNotClaimAnAttackOnTheKing() {
        val played = play("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "O-O").last()
        val explanation = MoveExplanation.of(played, 6)
        assertTrue(explanation.castles)
        assertFalse(explanation.givesCheck)
        assertFalse(explanation.attackedTypes.contains(Pieces.KING))
    }

    @Test
    fun pieceAttacksIsSpecificAndRespectsBlockers() {
        val board = Board.fromFen(Board.START_FEN)
        val g1 = Sq.of(6, 0)
        val f3 = Sq.of(5, 2)
        val e2 = Sq.of(4, 1)
        val d3 = Sq.of(3, 2)
        val e3 = Sq.of(4, 2)
        val a1 = Sq.of(0, 0)
        val a3 = Sq.of(0, 2)
        val h5 = Sq.of(7, 4)

        // Knight g1 attacks f3 and can see e2 even though a friendly pawn stands there.
        assertTrue(board.pieceAttacks(g1, f3))
        assertTrue(board.pieceAttacks(g1, e2))
        // The a1 rook is blocked by the a2 pawn.
        assertFalse(board.pieceAttacks(a1, a3))
        // Pawns attack diagonally, never straight ahead.
        assertTrue(board.pieceAttacks(e2, d3))
        assertFalse(board.pieceAttacks(e2, e3))
        // The queen is blocked by the e2 pawn.
        assertFalse(board.pieceAttacks(Sq.of(3, 0), h5))
    }
}
