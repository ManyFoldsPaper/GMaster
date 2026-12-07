package com.gmaster.app.domain.game

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.model.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessClockTest {

    @Test
    fun countsDownOnlyTheActiveSide() {
        val clock = ChessClock(initialMillis = 60_000, incrementMillis = 2_000)
        clock.start(Side.WHITE, nowMillis = 0)
        assertEquals(60_000, clock.whiteMillis)
        clock.tick(10_000)
        assertEquals(50_000, clock.whiteMillis)
        assertEquals(60_000, clock.blackMillis)

        clock.switchTo(Side.BLACK, nowMillis = 10_000)
        assertEquals(52_000, clock.whiteMillis) // increment belongs to White
        assertEquals(60_000, clock.blackMillis)

        clock.tick(15_000)
        assertEquals(55_000, clock.blackMillis)
    }

    @Test
    fun flagFallIsReportedOnce() {
        val clock = ChessClock(initialMillis = 5_000)
        clock.start(Side.BLACK, nowMillis = 1_000)
        assertEquals(null, clock.tick(3_000))
        assertEquals(Side.BLACK, clock.tick(10_000))
        assertEquals(0, clock.blackMillis)
        assertEquals(null, clock.tick(20_000))
    }

    @Test
    fun unlimitedNeverTicks() {
        val clock = ChessClock(initialMillis = 0)
        clock.start(Side.WHITE, nowMillis = 0)
        assertEquals(null, clock.tick(999_999))
        assertTrue(clock.isUnlimited)
        assertEquals(0, clock.whiteMillis)
    }
}

class ChessGameTest {

    private fun game(fen: String = Board.START_FEN): ChessGame =
        ChessGame(TimeControl.UNLIMITED, fen)

    private fun move(game: ChessGame, from: String, to: String, promotion: Int = 0): PlayResult =
        game.play(Move(Sq.parse(from), Sq.parse(to), promotion), nowMillis = 0)

    @Test
    fun playsLegalMovesAndBuildsSanHistory() {
        val game = game()
        game.start(0)
        assertTrue(move(game, "e2", "e4") is PlayResult.Ok)
        assertTrue(move(game, "e7", "e5") is PlayResult.Ok)
        assertTrue(move(game, "g1", "f3") is PlayResult.Ok)
        assertEquals(listOf("e4", "e5", "Nf3"), game.history.map { it.san })
        assertEquals(Side.BLACK, game.sideToMove)
        assertEquals(3, game.history.size)
    }

    @Test
    fun rejectsIllegalMoveAndKeepsPosition() {
        val game = game()
        val before = game.board.toFen()
        assertEquals(PlayResult.Illegal, move(game, "e2", "e5"))
        assertEquals(before, game.board.toFen())
        assertTrue(game.history.isEmpty())
    }

    @Test
    fun undoRestoresBoardAndHistory() {
        val game = game()
        move(game, "e2", "e4")
        move(game, "e7", "e5")
        val before = game.board.toFen()
        assertTrue(game.undo(nowMillis = 0))
        assertEquals(Side.BLACK, game.sideToMove)
        assertEquals(listOf("e4"), game.history.map { it.san })
        assertFalse(before == game.board.toFen())
        assertTrue(game.undo(nowMillis = 0))
        assertEquals(Board.START_FEN, game.board.toFen())
        assertFalse(game.undo(nowMillis = 0))
    }

    @Test
    fun foolsMateIsCheckmate() {
        val game = game()
        move(game, "f2", "f3")
        move(game, "e7", "e5")
        move(game, "g2", "g4")
        move(game, "d8", "h4")
        val status = game.status
        assertTrue(status is GameStatus.Checkmate)
        assertEquals(Side.BLACK, (status as GameStatus.Checkmate).winner)
        assertTrue(game.legalMoves().isEmpty())
        assertTrue(game.isOver)
    }

    @Test
    fun promotionAndMateRoundTrip() {
        val game = game("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        val result = move(game, "a7", "a8", Pieces.QUEEN)
        assertTrue(result is PlayResult.Ok)
        assertEquals("a8=Q+", (result as PlayResult.Ok).san)
        assertEquals(Pieces.of(Pieces.QUEEN, Side.WHITE), game.board.pieceAt(Sq.parse("a8")))
    }

    @Test
    fun timeoutEndsGameForOtherSide() {
        val game = ChessGame(TimeControl.ONE_MINUTE, Board.START_FEN)
        game.start(0)
        assertEquals(GameStatus.Ongoing, game.status)
        game.tick(60_001)
        val status = game.status
        assertTrue(status is GameStatus.Timeout)
        assertEquals(Side.BLACK, (status as GameStatus.Timeout).winner)
        assertTrue(game.isOver)
    }

    @Test
    fun resignationEndsGame() {
        val game = game()
        game.resign(Side.WHITE, nowMillis = 0)
        val status = game.status
        assertTrue(status is GameStatus.Resigned)
        assertEquals(Side.BLACK, (status as GameStatus.Resigned).winner)
    }

    @Test
    fun threefoldRepetitionIsDraw() {
        val game = game()
        repeat(2) {
            move(game, "g1", "f3")
            move(game, "g8", "f6")
            move(game, "f3", "g1")
            move(game, "f6", "g8")
        }
        assertEquals(GameStatus.DrawRepetition, game.status)
    }

    @Test
    fun fiftyMoveRuleTriggersAtOneHundredHalfmoves() {
        val game = game("4k3/8/8/8/8/8/8/R3K3 w - - 99 60")
        move(game, "a1", "a2")
        assertEquals(GameStatus.DrawFiftyMove, game.status)
    }

    @Test
    fun insufficientMaterialAndStalemate() {
        assertEquals(GameStatus.DrawInsufficientMaterial, game("4k3/8/8/8/8/8/8/4K3 w - - 0 1").status)
        assertEquals(GameStatus.Stalemate, game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").status)
    }

    @Test
    fun pgnContainsMovesAndResult() {
        val game = game()
        move(game, "f2", "f3")
        move(game, "e7", "e5")
        move(game, "g2", "g4")
        move(game, "d8", "h4")
        val pgn = game.pgn()
        assertTrue(pgn.contains("[Result \"0-1\"]"))
        assertTrue(pgn.contains("1. f3 e5 2. g4 Qh4#"))
        assertTrue(pgn.contains("[Termination \"checkmate\"]"))
    }

    @Test
    fun capturedPiecesAreTracked() {
        val game = game("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1")
        move(game, "e4", "d5")
        assertEquals(listOf(Pieces.PAWN), game.capturedBy(Side.WHITE))
        assertTrue(game.capturedBy(Side.BLACK).isEmpty())
    }
}
