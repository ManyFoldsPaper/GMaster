package com.gmaster.app.domain.assessment

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.engine.UciProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentPuzzlesTest {

    @Test
    fun everyPuzzleHasALegalVerifiedSolution() {
        assertEquals(AssessmentPuzzles.PUZZLE_COUNT, AssessmentPuzzles.all.size)
        for (puzzle in AssessmentPuzzles.all) {
            val board = Board.fromFen(puzzle.fen)
            val legal = board.generateLegalMoves()
            val move = UciProtocol.toMove(puzzle.solutionUci, legal)
            assertNotNull("${puzzle.id}: solution is not legal", move)
            move!!

            if (puzzle.captures) {
                val captured = board.pieceAt(move.to)
                assertTrue(
                    "${puzzle.id}: expected a capture",
                    captured != Pieces.EMPTY || move.enPassant,
                )
            }
            if (puzzle.promotes) {
                assertEquals("${puzzle.id}: expected promotion", true, move.isPromotion)
            }

            val after = board.copy()
            after.makeMove(move)
            if (puzzle.givesCheck) {
                assertTrue("${puzzle.id}: expected check", after.isInCheck(after.side))
            }
            if (puzzle.mates) {
                assertTrue(
                    "${puzzle.id}: expected checkmate",
                    after.isInCheck(after.side) && after.generateLegalMoves().isEmpty(),
                )
            }
        }
    }

    @Test
    fun puzzleIdsAndMotifsAreUnique() {
        assertEquals(
            AssessmentPuzzles.all.size,
            AssessmentPuzzles.all.map { it.id }.toSet().size,
        )
        assertTrue(AssessmentPuzzles.all.all { it.motif.isNotBlank() })
        assertTrue(AssessmentPuzzles.all.all { it.weight in 100..2600 })
    }
}
