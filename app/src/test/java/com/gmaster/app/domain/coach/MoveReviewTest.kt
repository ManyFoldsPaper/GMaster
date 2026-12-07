package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.engine.EngineScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveReviewTest {

    private fun cp(value: Int): EngineScore = EngineScore.Centipawns(value)

    private fun review(
        before: EngineScore?,
        after: EngineScore?,
        by: Side = Side.WHITE,
        played: String = "g1f3",
        best: String? = "b1c3",
        bestSan: String? = "Nc3",
        onlyMove: Boolean = false,
    ) = MoveReview.classify(
        plyIndex = 0,
        by = by,
        playedUci = played,
        bestMoveUci = best,
        before = before,
        after = after,
        bestMoveSan = bestSan,
        onlyLegalMove = onlyMove,
    )

    @Test
    fun playingTheEngineBestMoveIsBest() {
        val verdict = review(cp(20), cp(20), played = "g1f3", best = "g1f3")!!
        assertEquals(MoveQuality.BEST, verdict.quality)
        assertEquals(0, verdict.centipawnLoss)
    }

    @Test
    fun centipawnLossDrivesClassification() {
        assertEquals(MoveQuality.GOOD, review(cp(40), cp(10))!!.quality)
        assertEquals(MoveQuality.INACCURACY, review(cp(40), cp(-30))!!.quality)
        assertEquals(MoveQuality.MISTAKE, review(cp(40), cp(-110))!!.quality)
        assertEquals(MoveQuality.BLUNDER, review(cp(40), cp(-360))!!.quality)
    }

    @Test
    fun evaluationIsReportedFromTheMoversPointOfView() {
        // Black is worse by a pawn, then improves by a fifth of a pawn.
        val black = review(cp(-100), cp(-80), by = Side.BLACK, played = "e7e5", best = "b8c6")!!
        assertEquals("+1.0", black.evalBefore)
        assertEquals("+0.8", black.evalAfter)
        assertEquals(MoveQuality.GOOD, black.quality)
        assertEquals(20, black.centipawnLoss)
    }

    @Test
    fun aLostPositionIsNotRubIn() {
        val lost = review(cp(-1500), cp(-1900))!!
        assertEquals(MoveQuality.INACCURACY, lost.quality)
    }

    @Test
    fun forcedMovesAreNotBlamed() {
        val forced = review(cp(0), cp(-900), onlyMove = true)!!
        assertEquals(MoveQuality.GOOD, forced.quality)
    }

    @Test
    fun mateScoresFormatAsMate() {
        val won = review(EngineScore.Mate(3), EngineScore.Mate(2))!!
        assertEquals("mate", won.evalBefore)
        assertEquals("mate", won.evalAfter)

        val losing = review(cp(0), EngineScore.Mate(-2))!!
        assertEquals("-mate", losing.evalAfter)
    }

    @Test
    fun missingScoresMeansNoVerdict() {
        assertNull(review(null, cp(0)))
        assertNull(review(cp(0), null))
    }

    @Test
    fun bestSacrificeIsBrilliant() {
        val sacrifice = MoveReview.classify(
            plyIndex = 0,
            by = Side.WHITE,
            playedUci = "g1f3",
            bestMoveUci = "g1f3",
            before = cp(0),
            after = cp(0),
            bestMoveSan = "Nf3",
            onlyLegalMove = false,
            isSacrifice = true,
        )!!
        assertEquals(MoveQuality.BRILLIANT, sacrifice.quality)
        assertEquals(CoachTone.PRAISE, sacrifice.tone)
    }

    @Test
    fun badSacrificeIsStillABlunder() {
        val sacrifice = MoveReview.classify(
            plyIndex = 0,
            by = Side.WHITE,
            playedUci = "g1f3",
            bestMoveUci = "b1c3",
            before = cp(0),
            after = cp(-400),
            bestMoveSan = "Nc3",
            onlyLegalMove = false,
            isSacrifice = true,
        )!!
        assertEquals(MoveQuality.BLUNDER, sacrifice.quality)
    }

    @Test
    fun accuracySummarisesOnlyReviewedMoves() {
        val good = review(cp(20), cp(20), played = "g1f3", best = "g1f3")!!
        val slip = review(cp(40), cp(-360))!!
        val accuracy = MoveReview.accuracy(listOf(good, slip))
        // (100 + 0) / 2
        assertEquals(50, accuracy)
        assertEquals(100, MoveReview.accuracy(emptyList()))
    }
}
