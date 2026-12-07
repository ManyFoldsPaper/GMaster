package com.gmaster.app.domain.engine

import com.gmaster.app.domain.model.Difficulty
import kotlin.random.Random

/**
 * Engine settings for one playing strength.
 *
 * Stockfish's `UCI_LimitStrength`/`UCI_Elo` covers roughly 1320+ Elo. Below that the
 * ladder uses Skill Level plus strict depth/node caps and a bounded choice among
 * MultiPV candidates. Candidates outside the centipawn window are discarded, so even
 * the weakest level never plays random illegal or absurd moves.
 */
data class EngineBudget(
    val elo: Int,
    val useLimitStrength: Boolean,
    val uciElo: Int?,
    val skill: Int?,
    val depth: Int,
    val nodes: Long,
    val multiPv: Int,
    val cpWindow: Int,
    /** 0 = always the best candidate, 1 = uniform among the window. */
    val randomness: Float,
)

object DifficultyLadder {

    fun budgetFor(difficulty: Difficulty): EngineBudget = budgetForElo(difficulty.elo)

    fun budgetForElo(elo: Int): EngineBudget = when {
        elo <= 100 -> weak(elo, skill = 0, depth = 2, nodes = 1_000, multiPv = 6, window = 600, random = 0.85f)
        elo <= 200 -> weak(elo, skill = 0, depth = 3, nodes = 2_000, multiPv = 5, window = 500, random = 0.82f)
        elo <= 300 -> weak(elo, skill = 1, depth = 4, nodes = 3_000, multiPv = 5, window = 450, random = 0.78f)
        elo <= 400 -> weak(elo, skill = 2, depth = 5, nodes = 5_000, multiPv = 4, window = 400, random = 0.72f)
        elo <= 500 -> weak(elo, skill = 4, depth = 6, nodes = 8_000, multiPv = 4, window = 350, random = 0.62f)
        elo <= 600 -> weak(elo, skill = 6, depth = 7, nodes = 12_000, multiPv = 3, window = 300, random = 0.55f)
        elo <= 700 -> weak(elo, skill = 8, depth = 8, nodes = 18_000, multiPv = 3, window = 250, random = 0.48f)
        elo <= 800 -> weak(elo, skill = 10, depth = 9, nodes = 25_000, multiPv = 3, window = 220, random = 0.40f)
        elo <= 900 -> weak(elo, skill = 12, depth = 10, nodes = 40_000, multiPv = 3, window = 180, random = 0.30f)
        elo <= 1100 -> weak(elo, skill = 14, depth = 11, nodes = 60_000, multiPv = 3, window = 150, random = 0.22f)
        elo <= 1400 -> limited(elo, 1320, depth = 12, nodes = 100_000, multiPv = 2)
        elo <= 1600 -> limited(elo, 1500, depth = 13, nodes = 120_000, multiPv = 2)
        elo <= 1800 -> limited(elo, 1700, depth = 14, nodes = 160_000, multiPv = 2)
        elo <= 2100 -> limited(elo, 2000, depth = 16, nodes = 250_000, multiPv = 2)
        elo <= 2500 -> limited(elo, 2400, depth = 18, nodes = 400_000, multiPv = 2)
        else -> limited(elo, 2700, depth = 20, nodes = 700_000, multiPv = 1)
    }

    private fun weak(
        elo: Int,
        skill: Int,
        depth: Int,
        nodes: Long,
        multiPv: Int,
        window: Int,
        random: Float,
    ) = EngineBudget(
        elo = elo,
        useLimitStrength = false,
        uciElo = null,
        skill = skill,
        depth = depth,
        nodes = nodes,
        multiPv = multiPv,
        cpWindow = window,
        randomness = random,
    )

    private fun limited(
        elo: Int,
        uciElo: Int,
        depth: Int,
        nodes: Long,
        multiPv: Int,
    ) = EngineBudget(
        elo = elo,
        useLimitStrength = true,
        uciElo = uciElo,
        skill = null,
        depth = depth,
        nodes = nodes,
        multiPv = multiPv,
        cpWindow = 0,
        randomness = 0f,
    )

    /**
     * Picks the move the opponent actually plays. For limited-strength levels the
     * engine's own best move is used. For weak levels the choice is restricted to
     * lines within [EngineBudget.cpWindow] and weighted so better moves remain more
     * likely at higher levels.
     */
    fun chooseMove(result: EngineResult, budget: EngineBudget, random: Random): String? {
        val lines = result.lines.sortedBy { it.multipv }
        if (lines.isEmpty()) return result.bestMove
        if (budget.useLimitStrength) return result.bestMove ?: lines.first().bestMove

        // Scores are from the side to move, so the strongest candidate has the
        // highest centipawn value. Mates sort above every normal score.
        val best = lines.maxOf { UciProtocol.centipawns(it.score) }
        val candidates = lines.filter {
            best - UciProtocol.centipawns(it.score) <= budget.cpWindow
        }
        if (candidates.size <= 1) return candidates.firstOrNull()?.bestMove ?: result.bestMove

        val threshold = random.nextDouble()
        val bestWeight = 1.0 - budget.randomness.toDouble()
        val restWeight = budget.randomness.toDouble() / (candidates.size - 1)
        var cumulative = 0.0
        candidates.forEachIndexed { index, line ->
            cumulative += if (index == 0) bestWeight else restWeight
            if (threshold <= cumulative) return line.bestMove
        }
        return candidates.last().bestMove
    }

    /**
     * A safe time budget for one move. Leaves the engine most of the remaining clock
     * while keeping the UI responsive on a slow device.
     */
    fun moveTimeMillis(remainingMillis: Long): Long = when {
        remainingMillis <= 0L -> 10L
        remainingMillis < 3_000L -> remainingMillis / 12L
        remainingMillis < 10_000L -> remainingMillis / 20L
        remainingMillis < 60_000L -> 1_200L
        else -> 2_000L
    }

    /**
     * A minimum "thinking" pause for the opponent, scaled by strength and clipped so it
     * never spends a dangerous share of a short clock.
     *
     * Low levels stop on a small node cap in a few milliseconds, which leaves their
     * clock frozen near its starting value and makes the opponent feel automated. The
     * move is still a real search; this only ensures the opponent visibly spends some
     * of its own time (and that the clock actually counts down) before replying.
     */
    fun minimumThinkMillis(difficulty: Difficulty, remainingMillis: Long): Long {
        val base = when {
            difficulty.elo <= 400 -> 700L
            difficulty.elo <= 900 -> 1_000L
            difficulty.elo <= 1_400 -> 1_300L
            else -> 1_600L
        }
        if (remainingMillis <= 0L) return 0L
        // Never burn more than ~1/40 of the remaining clock on the pause.
        return minOf(base, remainingMillis / 40L)
    }
}
