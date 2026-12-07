package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.engine.DifficultyLadder
import com.gmaster.app.domain.engine.EngineBudget
import com.gmaster.app.domain.engine.EngineLine
import com.gmaster.app.domain.engine.EngineResult
import com.gmaster.app.domain.engine.EngineScore
import com.gmaster.app.domain.model.CoachId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoachStyleTest {

    private val captureFen = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"

    private fun line(multipv: Int, cp: Int, move: String) = EngineLine(
        multipv = multipv,
        depth = 10,
        score = EngineScore.Centipawns(cp),
        pv = listOf(move, "a7a6"),
    )

    private fun result(vararg lines: EngineLine) = EngineResult(
        bestMove = lines.first().bestMove,
        ponder = null,
        lines = lines.toList(),
        depth = 10,
    )

    @Test
    fun precisionCoachesAlwaysPlayTheEngineBest() {
        val board = Board.fromFen(captureFen)
        val engine = result(
            line(1, 30, "g1f3"),
            line(2, 30, "e4d5"),
        )
        repeat(50) { seed ->
            val chosen = StyleSelector.choose(
                result = engine,
                budget = DifficultyLadder.budgetForElo(1800),
                style = CoachStyles.of(CoachId.MANYFOLDS),
                board = board,
                ply = 4,
                random = Random(seed),
            )
            assertEquals("g1f3", chosen)
        }
    }

    @Test
    fun theAggressiveCoachTakesMoreThanThePositionalOne() {
        val board = Board.fromFen(captureFen)
        val engine = result(
            line(1, 30, "e4d5"),
            line(2, 30, "g1f3"),
        )
        fun captures(id: CoachId): Int = (0 until 200).count { seed ->
            StyleSelector.choose(
                result = engine,
                budget = DifficultyLadder.budgetForElo(1800),
                style = CoachStyles.of(id),
                board = board,
                ply = 4,
                random = Random(seed),
            ) == "e4d5"
        }
        // Equal scores, so the decision is purely the style: Tabeen likes the capture,
        // Matthew prefers the developing move.
        val tabeen = captures(CoachId.TABEEN)
        val matthew = captures(CoachId.MATTHEW)
        assertTrue("Tabeen should favour the capture ($tabeen/200)", tabeen > 90)
        assertTrue("Matthew should prefer development ($matthew/200)", matthew < 100)
        assertTrue("styles should differ measurably", tabeen > matthew + 15)
    }

    @Test
    fun styleNeverSpendsMoreThanItsCentipawnBudget() {
        val board = Board.fromFen(captureFen)
        // The second line is 60 cp worse: inside Tabeen's 90 cp budget, outside
        // Matthew's 50 cp budget.
        val engine = result(
            line(1, 30, "g1f3"),
            line(2, -30, "e4d5"),
        )
        val budget = DifficultyLadder.budgetForElo(1800)
        repeat(200) { seed ->
            val matthew = StyleSelector.choose(
                result = engine,
                budget = budget,
                style = CoachStyles.of(CoachId.MATTHEW),
                board = board,
                ply = 4,
                random = Random(seed),
            )
            assertEquals("g1f3", matthew)
        }
        val tabeenPickedSecond = (0 until 200).any { seed ->
            StyleSelector.choose(
                result = engine,
                budget = budget,
                style = CoachStyles.of(CoachId.TABEEN),
                board = board,
                ply = 4,
                random = Random(seed),
            ) == "e4d5"
        }
        assertTrue(tabeenPickedSecond)
    }

    @Test
    fun weakLevelsKeepTheDifficultyWindow() {
        val board = Board.fromFen(captureFen)
        val engine = result(
            line(1, 30, "g1f3"),
            line(2, -500, "e4d5"),
        )
        val budget: EngineBudget = DifficultyLadder.budgetForElo(300)
        repeat(100) { seed ->
            val chosen = StyleSelector.choose(
                result = engine,
                budget = budget,
                style = CoachStyles.of(CoachId.TABEEN),
                board = board,
                ply = 4,
                random = Random(seed),
            )
            // 530 cp worse: outside the weak level's 450 cp window, so style cannot
            // rescue it even for the most aggressive coach.
            assertTrue(chosen == "g1f3")
        }
    }

    @Test
    fun selectionIsDeterministicForASeed() {
        val board = Board.fromFen(captureFen)
        val engine = result(line(1, 30, "g1f3"), line(2, 20, "e4d5"))
        val style = CoachStyles.of(CoachId.RADIT)
        fun pick() = StyleSelector.choose(
            engine, DifficultyLadder.budgetForElo(1800), style, board, 4, Random(7),
        )
        assertEquals(pick(), pick())
    }
}
