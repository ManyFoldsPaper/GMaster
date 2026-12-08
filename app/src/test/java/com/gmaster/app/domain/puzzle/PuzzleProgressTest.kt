package com.gmaster.app.domain.puzzle

import com.gmaster.app.domain.chess.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleProgressTest {

    private val day = 86_400_000L

    private fun puzzle(id: String, rating: Int, category: PuzzleCategory = PuzzleCategory.FORK) =
        Puzzle(
            id = id,
            fen = "8/8/8/8/8/8/8/K6k w - - 0 1",
            moves = listOf("a1a2"),
            rating = rating,
            category = category,
            themes = emptyList(),
            san = listOf("Ka2"),
            setupSan = "",
            solverSide = Side.WHITE,
        )

    @Test
    fun `solving a higher rated puzzle gains more than a lower rated one`() {
        val low = PuzzleRating.updated(800, 500, solved = true, hintsUsed = 0)
        val high = PuzzleRating.updated(800, 1800, solved = true, hintsUsed = 0)
        assertTrue(high > low)
        assertTrue(low > 800)
    }

    @Test
    fun `losing to a low rated puzzle costs more`() {
        val lowLoss = 800 - PuzzleRating.updated(800, 500, solved = false, hintsUsed = 0)
        val highLoss = 800 - PuzzleRating.updated(800, 1800, solved = false, hintsUsed = 0)
        assertTrue(lowLoss > highLoss)
    }

    @Test
    fun `hints reduce the reward but never subtract on a solve`() {
        val clean = PuzzleRating.updated(800, 800, solved = true, hintsUsed = 0)
        val hinted = PuzzleRating.updated(800, 800, solved = true, hintsUsed = 2)
        assertTrue(clean > hinted)
        assertTrue(hinted > 800)
    }

    @Test
    fun `spaced repetition moves solved puzzles out and failed ones back`() {
        assertEquals(1, SpacedRepetition.nextIntervalIndex(0, solved = true))
        assertEquals(4, SpacedRepetition.nextIntervalIndex(3, solved = true))
        assertEquals(0, SpacedRepetition.nextIntervalIndex(1, solved = false))
        assertEquals(1, SpacedRepetition.nextIntervalIndex(3, solved = false))
    }

    @Test
    fun `due dates reflect the box interval`() {
        val now = 1_000_000L
        assertEquals(now, SpacedRepetition.dueAt(now, 0, solved = false))
        assertEquals(now + 3 * day, SpacedRepetition.dueAt(now, 2, solved = true))
    }

    @Test
    fun `streak counts consecutive days ending today or yesterday`() {
        val today = 20_000L
        assertEquals(3, PuzzleStreak.current(setOf(today, today - 1, today - 2), today))
        assertEquals(3, PuzzleStreak.current(setOf(today - 1, today - 2, today - 3), today))
        assertEquals(0, PuzzleStreak.current(setOf(today - 2), today))
        assertEquals(4, PuzzleStreak.best(setOf(1, 2, 3, 4, 10, 11)))
    }

    @Test
    fun `recommender prefers due reviews then new puzzles near the rating`() {
        val now = 100 * day
        val due = puzzle("due", 1200)
        val freshNear = puzzle("fresh-near", 900)
        val freshFar = puzzle("fresh-far", 2000)
        val progress = mapOf(
            due.id to PuzzleProgressSummary(due.id, now - 1, 1, 2, 0, true, now - day),
        )
        val picked = PuzzleRecommender.next(
            listOf(freshFar, freshNear, due),
            progress,
            userRating = 850,
            nowMillis = now,
        )
        assertEquals(due.id, picked?.id)

        val pickedFresh = PuzzleRecommender.next(
            listOf(freshFar, freshNear),
            emptyMap(),
            userRating = 850,
            nowMillis = now,
        )
        assertEquals(freshNear.id, pickedFresh?.id)
    }

    @Test
    fun `recommender respects the category filter`() {
        val fork = puzzle("fork", 1000, PuzzleCategory.FORK)
        val pin = puzzle("pin", 1000, PuzzleCategory.PIN)
        val picked = PuzzleRecommender.next(
            listOf(fork, pin),
            emptyMap(),
            userRating = 1000,
            nowMillis = 0,
            category = PuzzleCategory.PIN,
        )
        assertEquals(pin.id, picked?.id)
        assertNull(
            PuzzleRecommender.next(
                listOf(fork),
                emptyMap(),
                userRating = 1000,
                nowMillis = 0,
                category = PuzzleCategory.PIN,
            ),
        )
    }

    @Test
    fun `stats aggregate attempts and due reviews`() {
        val now = 10 * day
        val attempts = listOf(
            PuzzleAttemptSummary("a", PuzzleCategory.FORK, 900, now - day, true, 0),
            PuzzleAttemptSummary("b", PuzzleCategory.PIN, 900, now, false, 1),
        )
        val progress = listOf(
            PuzzleProgressSummary("a", now + day, 1, 1, 0, true, now - day),
            PuzzleProgressSummary("b", now, 0, 1, 1, false, now),
        )
        val stats = PuzzleStatsCalculator.compute(850, attempts, progress, now, 0)
        assertEquals(2, stats.attempted)
        assertEquals(1, stats.solved)
        assertEquals(50, stats.accuracyPercent)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(1, stats.dueCount)
        assertNotNull(stats)
    }
}
