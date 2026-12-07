package com.gmaster.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnAndUciTest {

    private val scholarsMate = """
        [Event "Test"]
        [Site "Offline"]
        [White "A"]
        [Black "B"]
        [Result "1-0"]

        1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6?? 4. Qxf7# 1-0
    """.trimIndent()

    @Test
    fun parsesHeadersAndTokens() {
        val parsed = PgnReader.parse(scholarsMate)
        assertEquals("Test", parsed.headers["Event"])
        assertEquals(
            listOf("e4", "e5", "Bc4", "Nc6", "Qh5", "Nf6??", "Qxf7#"),
            parsed.tokens,
        )
    }

    @Test
    fun replaysScholarsMate() {
        val game = PgnReader.replay(scholarsMate).getOrThrow()
        assertEquals(7, game.history.size)
        assertEquals(listOf("e4", "e5", "Bc4", "Nc6", "Qh5", "Nf6", "Qxf7#"), game.history.map { it.san })
        val status = game.status
        assertTrue(status is GameStatus.Checkmate)
        assertEquals(Side.WHITE, (status as GameStatus.Checkmate).winner)
    }

    @Test
    fun replaysFromFenHeader() {
        val pgn = """
            [FEN "7k/5Q2/5K2/8/8/8/8/8 w - - 0 1"]

            1. Qg7#
        """.trimIndent()
        val game = PgnReader.replay(pgn).getOrThrow()
        assertEquals(1, game.history.size)
        assertEquals("Qg7#", game.history[0].san)
        assertTrue(game.status is GameStatus.Checkmate)
    }

    @Test
    fun rejectsIllegalPgn() {
        val result = PgnReader.replay("1. e4 e5 2. e4")
        assertTrue(result.isFailure)
    }

    @Test
    fun uciRoundTrip() {
        val move = Uci.parse("e7e8q")
        assertEquals("e7e8q", move?.uci())
        assertEquals(Pieces.QUEEN, move?.promotion)
        assertEquals("g1f3", Uci.parse("g1f3")?.uci())
        assertEquals(null, Uci.parse("z9z9"))
        assertEquals(null, Uci.parse("e2"))
    }
}
