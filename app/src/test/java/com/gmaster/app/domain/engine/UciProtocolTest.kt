package com.gmaster.app.domain.engine

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Sq
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UciProtocolTest {

    @Test
    fun parsesCentipawnInfo() {
        val line = UciProtocol.parseInfo(
            "info depth 12 seldepth 18 multipv 2 score cp -34 nodes 12345 nps 1000 " +
                "hashfull 12 tbhits 0 time 250 pv e7e5 g1f3 b8c6",
        )
        assertEquals(12, line?.depth)
        assertEquals(2, line?.multipv)
        assertEquals(EngineScore.Centipawns(-34), line?.score)
        assertEquals(listOf("e7e5", "g1f3", "b8c6"), line?.pv)
    }

    @Test
    fun parsesMateInfo() {
        val line = UciProtocol.parseInfo(
            "info depth 9 multipv 1 score mate 3 nodes 4000 time 80 pv d1h5 g7g6 h5f7",
        )
        assertEquals(EngineScore.Mate(3), line?.score)
        assertEquals("d1h5", line?.bestMove)
    }

    @Test
    fun ignoresInfoWithoutScore() {
        assertNull(UciProtocol.parseInfo("info depth 5 currmove e2e4 currmovenumber 1"))
        assertNull(UciProtocol.parseInfo("info string NNUE evaluation using nn.nnue"))
    }

    @Test
    fun parsesBestMoveAndPonder() {
        val parsed = UciProtocol.parseBestMove("bestmove e2e4 ponder e7e5")
        assertEquals("e2e4", parsed?.first)
        assertEquals("e7e5", parsed?.second)
        assertEquals(null, UciProtocol.parseBestMove("bestmove (none)")?.first)
    }

    @Test
    fun centipawnConversionOrdersMatesAboveNormalScores() {
        assertTrue(
            UciProtocol.centipawns(EngineScore.Mate(1)) >
                UciProtocol.centipawns(EngineScore.Centipawns(900)),
        )
        assertTrue(
            UciProtocol.centipawns(EngineScore.Mate(-1)) <
                UciProtocol.centipawns(EngineScore.Centipawns(-900)),
        )
    }

    @Test
    fun resolvesUciMovesAgainstLegalList() {
        val legal = Board.fromFen(Board.START_FEN).generateLegalMoves()
        val move = UciProtocol.toMove("e2e4", legal)
        assertEquals(Sq.parse("e2"), move?.from)
        assertEquals(Sq.parse("e4"), move?.to)
        assertEquals(null, UciProtocol.toMove("e2e5", legal))
        assertEquals(null, UciProtocol.toMove("zzzz", legal))
    }

    @Test
    fun resolvesPromotionSuffix() {
        val board = Board.fromFen("8/P6k/8/8/8/8/8/7K w - - 0 1")
        val legal = board.generateLegalMoves()
        val queen = UciProtocol.toMove("a7a8q", legal)
        val knight = UciProtocol.toMove("a7a8n", legal)
        assertEquals(Pieces.QUEEN, queen?.promotion)
        assertEquals(Pieces.KNIGHT, knight?.promotion)
    }

    @Test
    fun whitePovFlipsBlackScores() {
        assertEquals(
            EngineScore.Centipawns(40),
            UciProtocol.whitePov(EngineScore.Centipawns(-40), 'b'),
        )
        assertEquals(
            EngineScore.Centipawns(40),
            UciProtocol.whitePov(EngineScore.Centipawns(40), 'w'),
        )
    }
}
