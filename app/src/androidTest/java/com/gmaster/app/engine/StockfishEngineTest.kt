package com.gmaster.app.engine

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.engine.EngineScore
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.model.Difficulty
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real bundled Stockfish on the test device. These tests need an x86_64 or
 * arm64 emulator/device; they skip (rather than fake a pass) if the binary is absent.
 */
@RunWith(AndroidJUnit4::class)
class StockfishEngineTest {

    private lateinit var repository: EngineRepository

    @Before
    fun setUp() {
        repository = EngineRepository(ApplicationProvider.getApplicationContext())
        val prepared = runBlocking { repository.prepare() }
        assumeTrue(
            "Stockfish unavailable: ${prepared.exceptionOrNull()?.message}",
            prepared.isSuccess,
        )
    }

    @After
    fun tearDown() {
        if (::repository.isInitialized) repository.close()
    }

    @Test
    fun reportsRealEvaluationWithPv() = runBlocking {
        val evaluation = repository.evaluate(
            fen = Board.START_FEN,
            multiPv = 3,
            depth = 12,
            moveTimeMillis = 2_000L,
        ).getOrThrow()

        assertTrue(
            "unexpected engine name: ${evaluation.engineName}",
            evaluation.engineName.contains("Stockfish", ignoreCase = true),
        )
        assertTrue("depth ${evaluation.depth}", evaluation.depth >= 6)
        assertNotNull(evaluation.score)
        assertTrue(evaluation.lines.isNotEmpty())
        assertNotNull(evaluation.bestMove)
        assertTrue(evaluation.lines.all { it.pv.isNotEmpty() })
    }

    @Test
    fun detectsMateInOne() = runBlocking {
        // Ra8#: the black king is boxed in by its own pawns.
        val fen = "6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1"
        val evaluation = repository.evaluate(
            fen = fen,
            multiPv = 1,
            depth = 14,
            moveTimeMillis = 4_000L,
        ).getOrThrow()
        val top = evaluation.lines.minByOrNull { it.multipv }
        assertEquals(EngineScore.Mate(1), top?.score)
        assertEquals("a1a8", evaluation.bestMove)
    }

    @Test
    fun choosesLegalMovesAtBothDifficultyExtremes() = runBlocking {
        val legal = Board.fromFen(Board.START_FEN).generateLegalMoves()
        listOf(Difficulty.HUNDRED, Difficulty.TWENTY_SEVEN_HUNDRED).forEach { difficulty ->
            val move = repository.chooseMove(
                fen = Board.START_FEN,
                difficulty = difficulty,
                remainingMillis = 60_000L,
                seed = 7L,
            ).getOrThrow()
            assertNotNull(
                "${difficulty.label} produced ${move.uci}",
                UciProtocol.toMove(move.uci, legal),
            )
            assertTrue(move.evaluation.depth >= 1)
        }
    }

    @Test
    fun answersWithinABoundedTimeBudget() = runBlocking {
        val started = System.nanoTime()
        repository.chooseMove(
            fen = Board.START_FEN,
            difficulty = Difficulty.TWENTY_SEVEN_HUNDRED,
            remainingMillis = 3_000L,
            seed = 1L,
        ).getOrThrow()
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("took ${elapsedMs}ms", elapsedMs < 10_000L)
    }
}
