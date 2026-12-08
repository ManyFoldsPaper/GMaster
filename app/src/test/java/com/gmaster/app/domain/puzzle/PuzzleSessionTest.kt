package com.gmaster.app.domain.puzzle

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.engine.UciProtocol
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleSessionTest {

    private fun puzzle(
        id: String = "test",
        fen: String,
        moves: List<String>,
        san: List<String>,
        category: PuzzleCategory,
        solver: Side,
        rating: Int = 1200,
    ) = Puzzle(
        id = id,
        fen = fen,
        moves = moves,
        rating = rating,
        category = category,
        themes = emptyList(),
        san = san,
        setupSan = "",
        solverSide = solver,
    )

    private val mateInOne = puzzle(
        fen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
        moves = listOf("e1e8"),
        san = listOf("Re8#"),
        category = PuzzleCategory.MATE_1,
        solver = Side.WHITE,
    )

    @Test
    fun `correct mate in one solves the puzzle`() {
        val session = PuzzleSession(mateInOne)
        val result = session.playPlayerMove(Move(Sq.of(4, 0), Sq.of(4, 7)))
        assertTrue(result is PuzzleMoveResult.Correct)
        assertTrue((result as PuzzleMoveResult.Correct).solved)
        assertTrue(session.solved)
        assertEquals(1, session.appliedSteps.size)
    }

    @Test
    fun `legal but wrong move is rejected without changing the board`() {
        val session = PuzzleSession(mateInOne)
        val before = session.board.toFen()
        // g2-g3 is legal but not mate.
        val result = session.playPlayerMove(Move(Sq.of(6, 1), Sq.of(6, 2)))
        assertTrue(result is PuzzleMoveResult.Wrong)
        assertEquals(before, session.board.toFen())
        assertEquals(1, session.wrongAttempts)
    }

    @Test
    fun `an alternative checkmate is accepted for a mate puzzle`() {
        // Queen f7 with king g6: both Qg7# and Qh7# are mate.
        val alt = puzzle(
            fen = "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1",
            moves = listOf("f7g7"),
            san = listOf("Qg7#"),
            category = PuzzleCategory.MATE_1,
            solver = Side.WHITE,
        )
        val session = PuzzleSession(alt)
        val result = session.playPlayerMove(Move(Sq.of(5, 6), Sq.of(7, 6))) // Qh7#
        assertTrue(result is PuzzleMoveResult.Correct)
        assertTrue(session.solved)
    }

    @Test
    fun `multi move line applies the stored opponent reply`() {
        val seedFile = sequenceOf(
            File("src/main/assets/puzzles/gmaster_puzzles.dat"),
            File("../app/src/main/assets/puzzles/gmaster_puzzles.dat"),
        ).first { it.exists() }
        val seed = seedFile.inputStream().use { PuzzleSeed.load(it) }
        val multi = seed.puzzles.first { it.category == PuzzleCategory.MATE_2 }
        val session = PuzzleSession(multi)
        val first = session.playPlayerMove(UciProtocol.toMove(multi.moves[0], session.legalMoves())!!)
        assertTrue(first is PuzzleMoveResult.Correct)
        assertFalse((first as PuzzleMoveResult.Correct).solved)
        assertTrue(session.awaitingReply)
        val reply = session.applyOpponentReply()
        assertNotNull(reply)
        assertFalse(session.awaitingReply)
    }

    @Test
    fun `hints escalate and never block the solution`() {
        val session = PuzzleSession(mateInOne)
        val first = session.hint()
        assertEquals(mateInOne.category.hint, first)
        assertTrue(session.hint().contains("starts on"))
        assertEquals(2, session.hintLevel)
        val result = session.playPlayerMove(Move(Sq.of(4, 0), Sq.of(4, 7)))
        assertTrue(result is PuzzleMoveResult.Correct)
        assertTrue(session.solved)
    }

    @Test
    fun `reveal stops further moves and reports the line`() {
        val session = PuzzleSession(mateInOne)
        session.reveal()
        assertTrue(session.revealed)
        val result = session.playPlayerMove(Move(Sq.of(4, 0), Sq.of(4, 7)))
        assertTrue(result is PuzzleMoveResult.Illegal)
        assertEquals("Re8#", session.solutionText())
    }

    @Test
    fun `reset restores the initial position`() {
        val session = PuzzleSession(mateInOne)
        session.playPlayerMove(Move(Sq.of(6, 1), Sq.of(6, 2)))
        session.reveal()
        session.reset()
        assertEquals(mateInOne.fen, session.board.toFen())
        assertFalse(session.revealed)
        assertEquals(0, session.wrongAttempts)
        assertEquals(0, session.hintLevel)
    }
}
