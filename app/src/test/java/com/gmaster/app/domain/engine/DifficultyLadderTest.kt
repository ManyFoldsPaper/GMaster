package com.gmaster.app.domain.engine

import com.gmaster.app.domain.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DifficultyLadderTest {

    private fun line(multipv: Int, cp: Int, move: String) = EngineLine(
        multipv = multipv,
        depth = 10,
        score = EngineScore.Centipawns(cp),
        pv = listOf(move, "a7a6"),
    )

    @Test
    fun mapsWeakAndLimitedLevels() {
        val weakest = DifficultyLadder.budgetFor(Difficulty.HUNDRED)
        assertEquals(false, weakest.useLimitStrength)
        assertEquals(0, weakest.skill)
        assertEquals(6, weakest.multiPv)

        val mid = DifficultyLadder.budgetFor(Difficulty.FIFTEEN_HUNDRED)
        assertTrue(mid.useLimitStrength)
        assertEquals(1500, mid.uciElo)
        assertEquals(2, mid.multiPv)

        val strongest = DifficultyLadder.budgetFor(Difficulty.TWENTY_SEVEN_HUNDRED)
        assertEquals(2700, strongest.uciElo)
        assertEquals(1, strongest.multiPv)
    }

    @Test
    fun limitedStrengthUsesEngineBestMove() {
        val result = EngineResult(
            bestMove = "e2e4",
            ponder = null,
            lines = listOf(line(1, 30, "e2e4"), line(2, 5, "d2d4")),
            depth = 12,
        )
        assertEquals(
            "e2e4",
            DifficultyLadder.chooseMove(
                result,
                DifficultyLadder.budgetFor(Difficulty.TWO_THOUSAND),
                Random(1),
            ),
        )
    }

    @Test
    fun weakLevelsNeverLeaveTheWindow() {
        val budget = DifficultyLadder.budgetFor(Difficulty.HUNDRED)
        val result = EngineResult(
            bestMove = "e2e4",
            ponder = null,
            lines = listOf(
                line(1, 50, "e2e4"),
                line(2, 20, "d2d4"),
                line(3, -400, "a2a3"),
                line(4, -700, "h2h3"),
            ),
            depth = 6,
        )
        // 600 cp window: -400 (450 cp worse than best) is still allowed; -700 is not.
        val allowed = setOf("e2e4", "d2d4", "a2a3")
        repeat(200) { seed ->
            val chosen = DifficultyLadder.chooseMove(result, budget, Random(seed))
            assertTrue("seed $seed chose $chosen", chosen in allowed)
        }
    }

    @Test
    fun weakLevelsAreDeterministicForASeed() {
        val result = EngineResult(
            bestMove = "e2e4",
            ponder = null,
            lines = listOf(line(1, 50, "e2e4"), line(2, 40, "d2d4"), line(3, 30, "c2c4")),
            depth = 6,
        )
        val budget = DifficultyLadder.budgetFor(Difficulty.THREE_HUNDRED)
        val first = DifficultyLadder.chooseMove(result, budget, Random(42))
        val second = DifficultyLadder.chooseMove(result, budget, Random(42))
        assertEquals(first, second)
    }

    @Test
    fun ladderBudgetsGrowWithRating() {
        val budgets = Difficulty.entries.sortedBy { it.elo }
            .map { DifficultyLadder.budgetFor(it) }
        budgets.zipWithNext { lower, higher ->
            assertTrue(
                "nodes must not shrink from ${lower.elo} to ${higher.elo}",
                higher.nodes >= lower.nodes,
            )
            assertTrue(
                "depth must not shrink from ${lower.elo} to ${higher.elo}",
                higher.depth >= lower.depth,
            )
            assertTrue(
                "multipv must not grow from ${lower.elo} to ${higher.elo}",
                higher.multiPv <= lower.multiPv,
            )
        }
    }

    @Test
    fun strongerCandidatesWinAgainstWorseScores() {
        val result = EngineResult(
            bestMove = "d1h5",
            ponder = null,
            lines = listOf(
                line(1, 120, "d1h5"),
                line(2, 30, "g1f3"),
                line(3, -80, "a2a3"),
            ),
            depth = 8,
        )
        // With randomness 0 the best line must always be chosen.
        val strict = DifficultyLadder.budgetFor(Difficulty.HUNDRED).copy(randomness = 0f)
        repeat(20) { seed ->
            assertEquals(
                "d1h5",
                DifficultyLadder.chooseMove(result, strict, Random(seed)),
            )
        }
    }

    @Test
    fun timeBudgetStaysBounded() {
        assertTrue(DifficultyLadder.moveTimeMillis(0) in 1..10)
        assertTrue(DifficultyLadder.moveTimeMillis(500) <= 50)
        assertTrue(DifficultyLadder.moveTimeMillis(5_000) <= 250)
        assertTrue(DifficultyLadder.moveTimeMillis(600_000) <= 2_000)
    }

    @Test
    fun minimumThinkTimeIsBoundedAndNeverBurnsShortClocks() {
        // Normal clock: a sensible pause that grows with strength.
        assertTrue(DifficultyLadder.minimumThinkMillis(Difficulty.HUNDRED, 600_000) in 500..1_000)
        assertTrue(
            DifficultyLadder.minimumThinkMillis(Difficulty.TWENTY_SEVEN_HUNDRED, 600_000) >=
                DifficultyLadder.minimumThinkMillis(Difficulty.HUNDRED, 600_000),
        )
        // Short clock: never spend more than a small fraction of what is left.
        assertTrue(DifficultyLadder.minimumThinkMillis(Difficulty.EIGHT_HUNDRED, 500) <= 12)
        assertEquals(0L, DifficultyLadder.minimumThinkMillis(Difficulty.EIGHT_HUNDRED, 0))
    }
}
