package com.gmaster.app.domain.puzzle

import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/** A completed attempt, independent of Room so rating/spacing logic is testable. */
data class PuzzleAttemptSummary(
    val puzzleId: String,
    val category: PuzzleCategory,
    val puzzleRating: Int,
    val attemptedAtMillis: Long,
    val solved: Boolean,
    val hintsUsed: Int,
)

/** Progress stored per puzzle for review scheduling. */
data class PuzzleProgressSummary(
    val puzzleId: String,
    val dueAtMillis: Long,
    val intervalIndex: Int,
    val attempts: Int,
    val lapses: Int,
    val lastSolved: Boolean,
    val lastAttemptAtMillis: Long,
)

data class PuzzleStats(
    val rating: Int = 800,
    val attempted: Int = 0,
    val solved: Int = 0,
    val accuracyPercent: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val dueCount: Int = 0,
)

/** Elo-style update against the puzzle's own Lichess rating. */
object PuzzleRating {

    const val MIN = 400
    const val MAX = 2800
    const val DEFAULT = 800

    fun updated(userRating: Int, puzzleRating: Int, solved: Boolean, hintsUsed: Int): Int {
        val expected = 1.0 / (1.0 + 10.0.pow((puzzleRating - userRating) / 400.0))
        val score = if (solved) 1.0 else 0.0
        // Hints lower the value of a solve but never make a correct solve a loss.
        val k = when {
            !solved -> 26.0
            hintsUsed == 0 -> 32.0
            hintsUsed == 1 -> 22.0
            else -> 14.0
        }
        return (userRating + k * (score - expected)).roundToInt().coerceIn(MIN, MAX)
    }
}

/**
 * Small Leitner-style schedule. Solved puzzles move one box further out; failed
 * puzzles fall back two boxes and become due immediately.
 */
object SpacedRepetition {

    /** Days until the next review for each box (0 = today/review now). */
    val INTERVAL_DAYS = intArrayOf(0, 1, 3, 7, 14, 30, 60)

    fun nextIntervalIndex(current: Int, solved: Boolean): Int =
        if (solved) {
            (current + 1).coerceAtMost(INTERVAL_DAYS.lastIndex)
        } else {
            (current - 2).coerceAtLeast(0)
        }

    fun dueAt(nowMillis: Long, intervalIndex: Int, solved: Boolean): Long {
        if (!solved) return nowMillis
        val days = INTERVAL_DAYS[intervalIndex.coerceIn(0, INTERVAL_DAYS.lastIndex)]
        return nowMillis + days * 86_400_000L
    }
}

/** Local-day helpers that work below API 26 without java.time desugaring. */
object PuzzleStreak {

    fun localDay(millis: Long, offsetMillis: Int): Long =
        floor((millis + offsetMillis).toDouble() / 86_400_000.0).toLong()

    /**
     * [days] are local epoch days with at least one attempt. A streak is still alive
     * if the most recent training day is today or yesterday.
     */
    fun current(days: Set<Long>, today: Long): Int {
        if (days.isEmpty()) return 0
        var cursor = if (days.contains(today)) today else if (days.contains(today - 1)) today - 1 else return 0
        var streak = 0
        while (days.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    fun best(days: Set<Long>): Int {
        if (days.isEmpty()) return 0
        var best = 0
        var run = 0
        var previous: Long? = null
        for (day in days.sorted()) {
            run = if (previous != null && day == previous + 1) run + 1 else 1
            best = maxOf(best, run)
            previous = day
        }
        return best
    }
}

/**
 * Picks the next puzzle: due reviews first, then new material near the user's rating,
 * then the least-recently-seen solved puzzle. Deterministic for a fixed clock.
 */
object PuzzleRecommender {

    fun next(
        puzzles: List<Puzzle>,
        progress: Map<String, PuzzleProgressSummary>,
        userRating: Int,
        nowMillis: Long,
        category: PuzzleCategory? = null,
    ): Puzzle? {
        val pool = puzzles.filter { category == null || it.category == category }
        if (pool.isEmpty()) return null
        val due = pool.filter { p ->
            val item = progress[p.id]
            item != null && item.dueAtMillis <= nowMillis
        }
        val fresh = pool.filter { progress[it.id] == null }
        val solvedBefore = pool.filter { progress[it.id] != null }
        val candidates = when {
            due.isNotEmpty() -> due
            fresh.isNotEmpty() -> fresh
            else -> solvedBefore
        }
        return candidates.minWithOrNull(
            compareBy<Puzzle>(
                { kotlin.math.abs(it.rating - userRating) },
                { progress[it.id]?.lastAttemptAtMillis ?: Long.MAX_VALUE },
                { it.id },
            ),
        )
    }
}

/** Aggregates attempts and review progress for the dashboard. */
object PuzzleStatsCalculator {

    fun compute(
        rating: Int,
        attempts: List<PuzzleAttemptSummary>,
        progress: List<PuzzleProgressSummary>,
        nowMillis: Long,
        tzOffsetMillis: Int,
    ): PuzzleStats {
        val solvedAttempts = attempts.count { it.solved }
        val uniqueAttempted = attempts.map { it.puzzleId }.toSet().size
        val days = attempts.map { PuzzleStreak.localDay(it.attemptedAtMillis, tzOffsetMillis) }.toSet()
        val today = PuzzleStreak.localDay(nowMillis, tzOffsetMillis)
        return PuzzleStats(
            rating = rating,
            attempted = uniqueAttempted,
            solved = solvedAttempts,
            accuracyPercent = if (attempts.isEmpty()) 0 else (solvedAttempts * 100.0 / attempts.size).roundToInt(),
            currentStreakDays = PuzzleStreak.current(days, today),
            bestStreakDays = PuzzleStreak.best(days),
            dueCount = progress.count { it.dueAtMillis <= nowMillis },
        )
    }
}
