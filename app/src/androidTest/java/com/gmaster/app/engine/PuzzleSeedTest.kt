package com.gmaster.app.engine

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.engine.EngineScore
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.puzzle.Puzzle
import com.gmaster.app.domain.puzzle.PuzzleCategory
import com.gmaster.app.domain.puzzle.PuzzleSeed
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
 * Packaged-asset verification on a real device: every line replays on the app's rules
 * engine, and a deterministic sample is confirmed by the real bundled Stockfish.
 */
@RunWith(AndroidJUnit4::class)
class PuzzleSeedTest {

    private lateinit var repository: EngineRepository
    private lateinit var puzzles: List<Puzzle>

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val result = context.assets.open(PuzzleSeed.ASSET_PATH).use { PuzzleSeed.load(it) }
        assertEquals("malformed rows in packaged seed", 0, result.skipped)
        assertEquals("packaged seed count", 240, result.puzzles.size)
        puzzles = result.puzzles
    }

    @After
    fun tearDown() {
        if (::repository.isInitialized) repository.close()
    }

    @Test
    fun packagedSeedReplaysOnTheRulesEngine() {
        for (puzzle in puzzles) {
            val board = Board.fromFen(puzzle.fen)
            assertEquals(puzzle.solverSide, board.side)
            for (uci in puzzle.moves) {
                val move = UciProtocol.toMove(uci, board.generateLegalMoves())
                assertNotNull("${puzzle.id}: illegal $uci", move)
                board.makeMove(move!!)
            }
            if (puzzle.category.isMate) {
                assertTrue(
                    "${puzzle.id}: mate line does not mate",
                    board.generateLegalMoves().isEmpty() && board.isInCheck(board.side),
                )
            }
        }
    }

    @Test
    fun stockfishConfirmsASampleAcrossAllMotifs() = runBlocking {
        repository = EngineRepository(ApplicationProvider.getApplicationContext())
        val prepared = repository.prepare()
        assumeTrue(
            "Stockfish unavailable: ${prepared.exceptionOrNull()?.message}",
            prepared.isSuccess,
        )
        // One deterministic puzzle per category keeps this bounded on an emulator.
        val sample = PuzzleCategory.entries.mapNotNull { category ->
            puzzles.filter { it.category == category }.minByOrNull { it.id }
        }
        assertEquals("every category must be sampled", PuzzleCategory.entries.size, sample.size)
        for (puzzle in sample) {
            val legal = Board.fromFen(puzzle.fen).generateLegalMoves()
            val first = UciProtocol.toMove(puzzle.moves.first(), legal)
            assertNotNull("${puzzle.id}: illegal solution", first)
            val evaluation = repository.evaluate(
                fen = puzzle.fen,
                multiPv = 1,
                depth = 14,
                moveTimeMillis = 3_000L,
            ).getOrThrow()
            val top = evaluation.lines.minByOrNull { it.multipv }
            assertNotNull("${puzzle.id}: no engine line", top)
            val best = evaluation.bestMove
            val winning = when (val score = top!!.score) {
                is EngineScore.Mate -> score.moves > 0
                is EngineScore.Centipawns -> score.value >= 100
                else -> false
            }
            assertTrue(
                "${puzzle.id} (${puzzle.category}): engine picked $best, " +
                    "solution ${first!!.uci()}, score ${top.score}",
                best == first.uci() || winning,
            )
        }
    }
}
