package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.engine.EngineScore
import java.util.Locale

/** How good a move was, judged from the mover's point of view. */
enum class MoveQuality {
    BRILLIANT,
    BEST,
    GOOD,
    INACCURACY,
    MISTAKE,
    BLUNDER,
}

/** Optional emphasis the UI can use for the coach strip. */
enum class CoachTone {
    NEUTRAL,
    PRAISE,
    WARN,
    BAD,
}

/** A move quality verdict plus the evidence the coach is allowed to quote. */
data class MoveReview(
    val plyIndex: Int,
    val quality: MoveQuality,
    /** Centipawns lost compared with the engine's best move, from the mover's side. */
    val centipawnLoss: Int,
    val bestMoveSan: String?,
    /** Evaluation from the mover's point of view before the move, e.g. "+0.4". */
    val evalBefore: String,
    /** Evaluation from the mover's point of view after the move, e.g. "-1.2". */
    val evalAfter: String,
) {
    val tone: CoachTone
        get() = when (quality) {
            MoveQuality.BRILLIANT, MoveQuality.BEST -> CoachTone.PRAISE
            MoveQuality.GOOD -> CoachTone.NEUTRAL
            MoveQuality.INACCURACY -> CoachTone.WARN
            MoveQuality.MISTAKE, MoveQuality.BLUNDER -> CoachTone.BAD
        }

    companion object {
        /** Centipawn loss thresholds. Conservative because reviews are shallow. */
        const val GOOD_LIMIT = 40
        const val INACCURACY_LIMIT = 90
        const val MISTAKE_LIMIT = 220

        /**
         * Builds a verdict from two real engine evaluations. [before] and [after] are
         * both white-POV scores, exactly as [com.gmaster.app.domain.engine.EngineEvaluation]
         * reports them.
         *
         * Returns null when the engine could not produce a usable score.
         */
        fun classify(
            plyIndex: Int,
            by: Side,
            playedUci: String,
            bestMoveUci: String?,
            before: EngineScore?,
            after: EngineScore?,
            bestMoveSan: String?,
            onlyLegalMove: Boolean,
            isSacrifice: Boolean = false,
        ): MoveReview? {
            val beforeWhite = whitePovCp(before) ?: return null
            val afterWhite = whitePovCp(after) ?: return null
            val sign = if (by == Side.WHITE) 1 else -1
            val beforeCp = beforeWhite * sign
            val afterCp = afterWhite * sign
            val loss = (beforeCp - afterCp).coerceAtLeast(0)

            val playedBest = bestMoveUci != null && playedUci == bestMoveUci
            var quality = when {
                onlyLegalMove -> MoveQuality.GOOD
                // The engine's own choice while deliberately giving up material.
                isSacrifice && playedBest -> MoveQuality.BRILLIANT
                playedBest -> MoveQuality.BEST
                loss <= GOOD_LIMIT -> MoveQuality.GOOD
                loss <= INACCURACY_LIMIT -> MoveQuality.INACCURACY
                loss <= MISTAKE_LIMIT -> MoveQuality.MISTAKE
                else -> MoveQuality.BLUNDER
            }

            // In an already lost position almost every move loses centipawns; do not
            // rub it in or call a reasonable try a blunder.
            if (beforeCp <= -800 && quality != MoveQuality.BEST && quality != MoveQuality.BRILLIANT) {
                quality = if (loss <= INACCURACY_LIMIT) MoveQuality.GOOD else MoveQuality.INACCURACY
            }

            return MoveReview(
                plyIndex = plyIndex,
                quality = quality,
                centipawnLoss = loss,
                bestMoveSan = bestMoveSan,
                evalBefore = format(beforeCp),
                evalAfter = format(afterCp),
            )
        }

        /** Rough accuracy for a finished game, from the reviewed moves only. */
        fun accuracy(reviews: List<MoveReview>): Int {
            if (reviews.isEmpty()) return 100
            val scores = reviews.map {
                when (it.quality) {
                    MoveQuality.BRILLIANT, MoveQuality.BEST -> 100
                    MoveQuality.GOOD -> 85
                    MoveQuality.INACCURACY -> 60
                    MoveQuality.MISTAKE -> 30
                    MoveQuality.BLUNDER -> 0
                }
            }
            return scores.sum() / scores.size
        }

        private fun whitePovCp(score: EngineScore?): Int? = when (score) {
            null -> null
            is EngineScore.Centipawns -> score.value
            is EngineScore.Mate -> {
                val magnitude = 10_000 - (if (score.moves < 0) -score.moves else score.moves) * 10
                if (score.moves >= 0) magnitude else -magnitude
            }
        }

        private fun format(cp: Int): String = when {
            cp >= 9_000 -> "mate"
            cp <= -9_000 -> "-mate"
            else -> String.format(Locale.US, "%+.1f", cp / 100.0)
        }
    }
}
