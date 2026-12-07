package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.game.ChessGame
import com.gmaster.app.domain.model.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEventDetectorTest {

    /** Black king boxed on g8; White rook can deliver Re8#. */
    private val backRankMate = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1"

    @Test
    fun detectsMissedMateInOne() {
        val board = Board.fromFen(backRankMate)
        // Re2 is legal but ignores the mate on e8.
        val quiet = Move(from = Sq.of(4, 0), to = Sq.of(4, 1))
        assertTrue(GameEventDetector.missedMate(board, quiet))
    }

    @Test
    fun playingTheMatingMoveIsNotAMissedMate() {
        val board = Board.fromFen(backRankMate)
        val mate = Move(from = Sq.of(4, 0), to = Sq.of(4, 7))
        assertFalse(GameEventDetector.missedMate(board, mate))
    }

    @Test
    fun noMissedMateFromTheStartingPosition() {
        val board = Board.fromFen(Board.START_FEN)
        val e4 = Move(from = Sq.of(4, 1), to = Sq.of(4, 3), doublePush = true)
        assertFalse(GameEventDetector.missedMate(board, e4))
    }

    @Test
    fun detectsCaptureFromRealHistory() {
        val game = ChessGame(TimeControl.TEN_MINUTES)
        game.start(0)
        game.play(Move(from = Sq.of(4, 1), to = Sq.of(4, 3), doublePush = true), 0) // e4
        game.play(Move(from = Sq.of(3, 6), to = Sq.of(3, 4), doublePush = true), 0) // d5
        game.play(Move(from = Sq.of(4, 3), to = Sq.of(3, 4)), 0) // exd5

        val event = GameEventDetector.latest(game.history, game.status)
        assertTrue(event is CoachEvent.Move)
        val move = event as CoachEvent.Move
        assertEquals(Pieces.PAWN, move.capturedType)
        assertFalse(move.givesCheck)
    }

    @Test
    fun detectsCheckFromRealHistory() {
        val game = ChessGame(
            timeControl = TimeControl.TEN_MINUTES,
            startFen = "4k3/8/8/8/8/8/8/K6R w - - 0 1",
        )
        game.start(0)
        game.play(Move(from = Sq.of(7, 0), to = Sq.of(4, 0)), 0) // Rh1-e1+

        val event = GameEventDetector.latest(game.history, game.status)
        assertTrue(event is CoachEvent.Move)
        assertTrue((event as CoachEvent.Move).givesCheck)
    }

    @Test
    fun emptyHistoryIsGameStartAndMateIsTerminal() {
        assertEquals(
            CoachEvent.GameStart,
            GameEventDetector.latest(emptyList(), gameStatus()),
        )
        val mate = CoachEvent.Mate(com.gmaster.app.domain.chess.Side.WHITE)
        assertEquals(
            mate,
            GameEventDetector.latest(
                emptyList(),
                com.gmaster.app.domain.chess.GameStatus.Checkmate(
                    com.gmaster.app.domain.chess.Side.WHITE,
                ),
            ),
        )
    }

    private fun gameStatus() = com.gmaster.app.domain.chess.GameStatus.Ongoing
}
