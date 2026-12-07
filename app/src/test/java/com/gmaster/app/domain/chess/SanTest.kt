package com.gmaster.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SanTest {

    private fun san(fen: String, from: String, to: String, promotion: Int = 0): String {
        val board = Board.fromFen(fen)
        val moves = board.generateLegalMoves()
        val move = moves.first {
            it.from == Sq.parse(from) && it.to == Sq.parse(to) &&
                it.promotion == promotion
        }
        return San.of(board, move, moves)
    }

    @Test
    fun simpleMoves() {
        assertEquals("e4", san(Board.START_FEN, "e2", "e4"))
        assertEquals("Nf3", san(Board.START_FEN, "g1", "f3"))
        assertEquals("exd5", san("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1", "e4", "d5"))
        assertEquals("exd6", san("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", "e5", "d6"))
    }

    @Test
    fun castling() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        assertEquals("O-O", san(fen, "e1", "g1"))
        assertEquals("O-O-O", san(fen, "e1", "c1"))
    }

    @Test
    fun fileRankAndFullDisambiguation() {
        assertEquals("Rad1", san("4k3/8/8/8/8/8/4K3/R6R w - - 0 1", "a1", "d1"))
        assertEquals("Rhd1", san("4k3/8/8/8/8/8/4K3/R6R w - - 0 1", "h1", "d1"))
        assertEquals("R7a4", san("4k3/R7/8/8/8/8/8/R3K3 w - - 0 1", "a7", "a4"))
        assertEquals("R1a4", san("4k3/R7/8/8/8/8/8/R3K3 w - - 0 1", "a1", "a4"))
    }

    @Test
    fun promotionAndCheckSuffixes() {
        assertEquals("a8=Q+", san("4k3/P7/8/8/8/8/8/4K3 w - - 0 1", "a7", "a8", Pieces.QUEEN))
        assertEquals("a8=N", san("4k3/P7/8/8/8/8/8/4K3 w - - 0 1", "a7", "a8", Pieces.KNIGHT))
        assertEquals("Ra8+", san("4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1", "a8"))
        assertEquals("Ra8#", san("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1", "a8"))
    }
}
