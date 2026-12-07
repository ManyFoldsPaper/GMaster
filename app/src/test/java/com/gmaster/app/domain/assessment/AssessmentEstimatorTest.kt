package com.gmaster.app.domain.assessment

import com.gmaster.app.domain.chess.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentEstimatorTest {

    private fun attempt(weight: Int, correct: Boolean) = PuzzleAttempt(
        puzzle = AssessmentPuzzles.all.first().copy(weight = weight),
        correct = correct,
        elapsedMillis = 4_000,
    )

    private fun game(opponentElo: Int, score: Double) = AssessmentGameOutcome(
        opponentElo = opponentElo,
        score = score,
        playerColor = Side.WHITE,
        finished = true,
        elapsedMillis = 20_000,
    )

    @Test
    fun perfectTacticsAndTwoWinsProduceAStrongEstimate() {
        val puzzles = AssessmentPuzzles.all.map { attempt(it.weight, true) }
        val games = listOf(game(400, 1.0), game(800, 1.0))
        val estimate = AssessmentEstimator.estimate(puzzles, games)
        assertTrue("strong performance should estimate high: ${estimate.elo}", estimate.elo >= 1500)
        assertTrue(estimate.high <= AssessmentEstimator.MAX_ELO)
    }

    @Test
    fun noTacticsAndTwoLossesProduceAWeakEstimate() {
        val puzzles = AssessmentPuzzles.all.map { attempt(it.weight, false) }
        val games = listOf(game(400, 0.0), game(800, 0.0))
        val estimate = AssessmentEstimator.estimate(puzzles, games)
        assertTrue("weak performance should estimate low: ${estimate.elo}", estimate.elo < 500)
        assertTrue(estimate.low >= AssessmentEstimator.MIN_ELO)
    }

    @Test
    fun strongPerformanceClearlyBeatsWeakPerformance() {
        val strong = AssessmentEstimator.estimate(
            AssessmentPuzzles.all.map { attempt(it.weight, true) },
            listOf(game(400, 1.0), game(800, 1.0)),
        )
        val weak = AssessmentEstimator.estimate(
            AssessmentPuzzles.all.map { attempt(it.weight, false) },
            listOf(game(400, 0.0), game(800, 0.0)),
        )
        assertTrue("${strong.elo} should exceed ${weak.elo}", strong.elo > weak.elo + 800)
    }

    @Test
    fun middlingResultsLandInTheMiddle() {
        val puzzles = AssessmentPuzzles.all.mapIndexed { index, puzzle ->
            attempt(puzzle.weight, index % 2 == 0)
        }
        val estimate = AssessmentEstimator.estimate(
            puzzles,
            listOf(game(400, 1.0), game(800, 0.0)),
        )
        assertTrue("unexpected mid estimate: ${estimate.elo}", estimate.elo in 500..1400)
    }

    @Test
    fun rangeAlwaysContainsTheEstimateAndStaysInBounds() {
        val cases = listOf(
            emptyList<PuzzleAttempt>() to emptyList<AssessmentGameOutcome>(),
            AssessmentPuzzles.all.map { attempt(it.weight, true) } to
                listOf(game(400, 1.0), game(800, 1.0)),
            AssessmentPuzzles.all.map { attempt(it.weight, false) } to
                listOf(game(400, 0.0), game(800, 0.0)),
        )
        for ((puzzles, games) in cases) {
            val estimate = AssessmentEstimator.estimate(puzzles, games)
            assertTrue(estimate.low <= estimate.elo)
            assertTrue(estimate.elo <= estimate.high)
            assertTrue(estimate.low >= AssessmentEstimator.MIN_ELO)
            assertTrue(estimate.high <= AssessmentEstimator.MAX_ELO)
        }
    }

    @Test
    fun missingSignalsFallBackToNeutral() {
        assertEquals(800, AssessmentEstimator.puzzleEstimate(emptyList()))
        assertEquals(800, AssessmentEstimator.gameEstimate(emptyList()))
    }
}
