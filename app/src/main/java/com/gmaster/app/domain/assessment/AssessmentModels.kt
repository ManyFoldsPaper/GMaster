package com.gmaster.app.domain.assessment

/**
 * One built-in assessment position. The solution is a single UCI move that the in-app
 * rules engine has verified (see `AssessmentPuzzlesTest`), so correctness is never
 * guessed at runtime.
 */
data class AssessmentPuzzle(
    val id: String,
    val motif: String,
    val fen: String,
    val solutionUci: String,
    /** Difficulty weight used by the estimator, not shown as a rating claim. */
    val weight: Int,
    val givesCheck: Boolean = false,
    val mates: Boolean = false,
    val captures: Boolean = false,
    val promotes: Boolean = false,
)

/** What happened on one puzzle. */
data class PuzzleAttempt(
    val puzzle: AssessmentPuzzle,
    val correct: Boolean,
    val elapsedMillis: Long,
)

/** One short assessment game and its result from the student's point of view. */
data class AssessmentGameOutcome(
    val opponentElo: Int,
    /** 1.0 win, 0.5 draw, 0.0 loss. */
    val score: Double,
    val playerColor: com.gmaster.app.domain.chess.Side,
    val finished: Boolean,
    val elapsedMillis: Long,
)

/** The final, always-range-shaped estimate. Never presented as a FIDE rating. */
data class AssessmentEstimate(
    val elo: Int,
    val low: Int,
    val high: Int,
) {
    val label: String get() = "$elo"
    val rangeLabel: String get() = "$low–$high"
}

/**
 * Combines tactical correctness and short-game results into one conservative estimate.
 *
 * The two signals are deliberately separate: puzzle weights measure recognition across
 * motifs, while the game score is converted into an Elo delta against the two stepping
 * opponents. Neither signal alone decides the number.
 */
object AssessmentEstimator {

    const val MIN_ELO = 100
    const val MAX_ELO = 2700
    private const val RANGE = 150

    fun estimate(
        puzzles: List<PuzzleAttempt>,
        games: List<AssessmentGameOutcome>,
    ): AssessmentEstimate {
        val puzzleElo = puzzleEstimate(puzzles)
        val gameElo = gameEstimate(games)
        // Tactics are the stronger signal in a very short assessment.
        val combined = 0.65 * puzzleElo + 0.35 * gameElo
        val elo = combined.toInt().coerceIn(MIN_ELO, MAX_ELO)
        return AssessmentEstimate(
            elo = elo,
            low = (elo - RANGE).coerceAtLeast(MIN_ELO),
            high = (elo + RANGE).coerceAtMost(MAX_ELO),
        )
    }

    /**
     * Weighted share of solved puzzles, mapped onto 400..2000. A solver who only gets
     * the easiest positions lands near 400; a clean sweep lands near 2000.
     */
    fun puzzleEstimate(puzzles: List<PuzzleAttempt>): Int {
        if (puzzles.isEmpty()) return 800
        val total = puzzles.sumOf { it.puzzle.weight }
        if (total <= 0) return 800
        val earned = puzzles.filter { it.correct }.sumOf { it.puzzle.weight }
        val fraction = earned.toDouble() / total
        return (400 + 1600 * fraction).toInt()
    }

    /**
     * Starts at 800 and applies a K=400 Elo update for each short game. Beating both
     * weak stepping opponents is deliberately worth only ~1000, because two short games
     * cannot certify a high rating; losing both drops the estimate sharply.
     */
    fun gameEstimate(games: List<AssessmentGameOutcome>): Int {
        if (games.isEmpty()) return 800
        var rating = 800.0
        for (game in games) {
            val expected = 1.0 / (1.0 + Math.pow(10.0, (game.opponentElo - rating) / 400.0))
            rating += 400.0 * (game.score - expected)
        }
        return rating.toInt().coerceIn(MIN_ELO, MAX_ELO)
    }
}
