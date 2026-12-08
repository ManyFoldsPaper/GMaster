package com.gmaster.app.domain.puzzle

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.engine.UciProtocol
import java.io.File
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate that stops an illegal or unsolvable puzzle from shipping.
 *
 * It reads the exact asset packaged into the APK and replays every solution on the
 * app's 0x88 rules engine. The import script performs the same replay with
 * python-chess and real Stockfish; this test is the runtime authority.
 */
class PuzzleSeedValidationTest {

    private fun loadSeed(): PuzzleSeed.SeedResult {
        val direct = File("src/main/assets/puzzles/gmaster_puzzles.dat")
        val parent = File("../app/src/main/assets/puzzles/gmaster_puzzles.dat")
        val file = when {
            direct.exists() -> direct
            parent.exists() -> parent
            else -> error("seed asset not found from ${File(".").absolutePath}")
        }
        return file.inputStream().use { PuzzleSeed.load(it) }
    }

    @Test
    fun `seed loads without malformed rows`() {
        val seed = loadSeed()
        assertEquals("malformed seed rows", 0, seed.skipped)
        assertEquals("unexpected puzzle count", 240, seed.puzzles.size)
        assertEquals("duplicate ids", seed.puzzles.size, seed.puzzles.map { it.id }.toSet().size)
    }

    @Test
    fun `every category has a usable set`() {
        val seed = loadSeed()
        for (category in PuzzleCategory.entries) {
            val count = seed.puzzles.count { it.category == category }
            assertTrue("$category only has $count puzzles", count >= 10)
        }
    }

    @Test
    fun `every puzzle starts with the solver to move and a legal move`() {
        val seed = loadSeed()
        for (puzzle in seed.puzzles) {
            val board = Board.fromFen(puzzle.fen)
            assertEquals("${puzzle.id}: wrong side to move", puzzle.solverSide, board.side)
            val legal = board.generateLegalMoves()
            assertTrue("${puzzle.id}: no legal moves", legal.isNotEmpty())
            assertNotNull(
                "${puzzle.id}: first solution move is illegal",
                UciProtocol.toMove(puzzle.moves.first(), legal),
            )
            assertEquals(
                "${puzzle.id}: SAN count does not match move count",
                puzzle.moves.size,
                puzzle.san.size,
            )
            assertTrue("${puzzle.id}: rating out of range", puzzle.rating in 600..2600)
        }
    }

    @Test
    fun `every solution line replays legally and mate puzzles end in mate`() {
        val seed = loadSeed()
        for (puzzle in seed.puzzles) {
            val board = Board.fromFen(puzzle.fen)
            for ((index, uci) in puzzle.moves.withIndex()) {
                val legal = board.generateLegalMoves()
                val move = UciProtocol.toMove(uci, legal)
                assertNotNull("${puzzle.id}: illegal move $uci at ply $index", move)
                board.makeMove(move!!)
            }
            if (puzzle.category.isMate) {
                assertTrue(
                    "${puzzle.id}: mate puzzle does not end in checkmate (${board.toFen()})",
                    board.generateLegalMoves().isEmpty() && board.isInCheck(board.side),
                )
            }
            // The final position must not be a bare king vs king draw for a "crushing"
            // line; Lichess only stores winning material or mate.
            assertTrue(
                "${puzzle.id}: solution leaves insufficient material",
                !board.hasInsufficientMaterial(),
            )
        }
    }

    @Test
    fun `solver moves alternate and the stored SAN line is usable`() {
        val seed = loadSeed()
        for (puzzle in seed.puzzles) {
            assertEquals("${puzzle.id}: wrong solver move count", puzzle.moves.size - puzzle.solverMoveCount, puzzle.solverMoveCount - 1)
            assertTrue("${puzzle.id}: empty SAN", puzzle.san.none { it.isBlank() })
            assertTrue("${puzzle.id}: blank setup SAN", puzzle.setupSan.isNotBlank())
            assertTrue("${puzzle.id}: unexpected solver side", puzzle.solverSide in Side.entries)
        }
    }
}
