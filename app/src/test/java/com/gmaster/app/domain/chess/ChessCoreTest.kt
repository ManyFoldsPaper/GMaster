package com.gmaster.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessCoreTest {

    @Test
    fun startPositionPerft() {
        val board = Board.empty()
        assertEquals(20L, board.perft(1))
        assertEquals(400L, board.perft(2))
        assertEquals(8_902L, board.perft(3))
        assertEquals(197_281L, board.perft(4))
    }

    @Test
    fun kiwipetePerft() {
        val board = Board.fromFen(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
        )
        assertEquals(48L, board.perft(1))
        assertEquals(2_039L, board.perft(2))
        assertEquals(97_862L, board.perft(3))
    }

    @Test
    fun enPassantAndPromotionPerft() {
        val position3 = Board.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14L, position3.perft(1))
        assertEquals(191L, position3.perft(2))
        assertEquals(2_812L, position3.perft(3))
        assertEquals(43_238L, position3.perft(4))

        val position4 = Board.fromFen(
            "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
        )
        assertEquals(6L, position4.perft(1))
        assertEquals(264L, position4.perft(2))
        assertEquals(9_467L, position4.perft(3))
    }

    @Test
    fun trickyCastlingAndPinPerft() {
        val position5 = Board.fromFen(
            "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
        )
        assertEquals(44L, position5.perft(1))
        assertEquals(1_486L, position5.perft(2))
        assertEquals(62_379L, position5.perft(3))

        val position6 = Board.fromFen(
            "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10",
        )
        assertEquals(46L, position6.perft(1))
        assertEquals(2_079L, position6.perft(2))
        assertEquals(89_890L, position6.perft(3))
    }

    @Test
    fun fenRoundTrip() {
        val fens = listOf(
            Board.START_FEN,
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
            "4k3/8/8/8/8/8/8/4K2R w K - 0 1",
        )
        for (fen in fens) {
            assertEquals(fen, Board.fromFen(fen).toFen())
        }
    }

    @Test
    fun checkmateAndStalemateAreDetected() {
        val foolsMate = Board.fromFen(
            "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3",
        )
        assertTrue(foolsMate.isInCheck(Side.WHITE))
        assertTrue(foolsMate.generateLegalMoves().isEmpty())

        val stalemate = Board.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertFalse(stalemate.isInCheck(Side.BLACK))
        assertTrue(stalemate.generateLegalMoves().isEmpty())
    }

    @Test
    fun castlingAvailabilityTracksRightsAndAttacks() {
        val open = Board.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val moves = open.generateLegalMoves().map { it.uci() }
        assertTrue(moves.contains("e1g1"))
        assertTrue(moves.contains("e1c1"))

        val attacked = Board.fromFen("r3k2r/8/8/8/8/8/5r2/R3K2R w KQkq - 0 1")
        val attackedMoves = attacked.generateLegalMoves().map { it.uci() }
        assertFalse(attackedMoves.contains("e1g1"))
        assertTrue(attackedMoves.contains("e1c1"))

        val noRights = Board.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w - - 0 1")
        val noRightMoves = noRights.generateLegalMoves().map { it.uci() }
        assertFalse(noRightMoves.contains("e1g1"))
        assertFalse(noRightMoves.contains("e1c1"))
    }

    @Test
    fun makeAndUnmakeRestoresExactPosition() {
        val board = Board.fromFen(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
        )
        val before = board.toFen()
        val moves = board.generateLegalMoves()
        for (move in moves) {
            val undo = board.makeMove(move)
            board.unmakeMove(move, undo)
            assertEquals(before, board.toFen())
        }
    }

    @Test
    fun enPassantCaptureRemovesPawnAndRoundTrips() {
        val board = Board.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val ep = board.generateLegalMoves().firstOrNull { it.enPassant }
        assertNotNull(ep)
        assertEquals("e5d6", ep!!.uci())
        val before = board.toFen()
        val undo = board.makeMove(ep)
        assertEquals(Pieces.EMPTY, board.pieceAt(Sq.parse("d5")))
        board.unmakeMove(ep, undo)
        assertEquals(before, board.toFen())
    }

    @Test
    fun insufficientMaterial() {
        assertTrue(Board.fromFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1").hasInsufficientMaterial())
        assertTrue(Board.fromFen("4k3/8/8/8/8/8/8/4KB2 w - - 0 1").hasInsufficientMaterial())
        assertFalse(Board.fromFen("4k3/8/8/8/8/8/8/4KQ2 w - - 0 1").hasInsufficientMaterial())
        assertFalse(Board.fromFen("4k3/8/8/8/8/8/8/3QK3 w - - 0 1").hasInsufficientMaterial())
    }
}
