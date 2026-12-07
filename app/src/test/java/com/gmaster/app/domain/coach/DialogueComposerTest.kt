package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.model.CoachId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogueComposerTest {

    private fun move(
        san: String = "Nf3",
        capturedType: Int = 0,
        promotionType: Int = 0,
        givesCheck: Boolean = false,
        missedMate: Boolean = false,
    ) = CoachEvent.Move(
        by = Side.WHITE,
        san = san,
        movedType = Pieces.KNIGHT,
        capturedType = capturedType,
        promotionType = promotionType,
        givesCheck = givesCheck,
        missedMate = missedMate,
    )

    @Test
    fun captureLinesNameTheCapturedPieceForEveryCoach() {
        val event = move(san = "Nxe5", capturedType = Pieces.ROOK)
        for (coach in CoachId.entries) {
            val line = DialogueComposer.line(coach, event)
            assertTrue(
                "$coach should mention the rook: $line",
                line.contains("rook", ignoreCase = true),
            )
        }
    }

    @Test
    fun missedMateLinesOnlyAppearWhenMateWasMissed() {
        for (coach in CoachId.entries) {
            val line = DialogueComposer.line(coach, move(san = "Nf3", missedMate = true))
            assertTrue(
                "$coach should mention mate: $line",
                line.contains("mate", ignoreCase = true),
            )
        }
    }

    @Test
    fun quietLinesNeverClaimMateOrCheck() {
        val quiet = move(san = "Nf3")
        for (coach in CoachId.entries) {
            val line = DialogueComposer.line(coach, quiet)
            assertFalse("$coach invented mate: $line", line.contains("mate", ignoreCase = true))
            assertFalse("$coach invented check: $line", line.contains("check", ignoreCase = true))
        }
    }

    @Test
    fun promotionLinesMentionAPromotionOrQueen() {
        for (coach in CoachId.entries) {
            val line = DialogueComposer.line(
                coach,
                move(san = "e8=Q", promotionType = Pieces.QUEEN),
            )
            assertTrue(
                "$coach should describe the promotion: $line",
                line.contains("promot", ignoreCase = true) ||
                    line.contains("queen", ignoreCase = true),
            )
        }
    }

    @Test
    fun iraStaysWithinFourWordsForEveryEvent() {
        val events = listOf(
            CoachEvent.GameStart,
            move(san = "Nxe5", capturedType = Pieces.KNIGHT),
            move(san = "Nf3"),
            move(san = "e8=Q", promotionType = Pieces.QUEEN),
            move(san = "Qh5+", givesCheck = true),
            move(san = "Nf3", missedMate = true),
            CoachEvent.Mate(Side.WHITE),
            CoachEvent.Stalemate,
            CoachEvent.Draw("repetition"),
            CoachEvent.Resigned(Side.BLACK),
            CoachEvent.Timeout(Side.WHITE),
        )
        for (event in events) {
            val line = DialogueComposer.line(CoachId.IRA, event)
            val words = line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            assertTrue("Ira used ${words.size} words: $line", words.size <= 4)
        }
    }

    @Test
    fun coachesSoundDifferentForTheSameEvent() {
        val event = move(san = "Nxe5", capturedType = Pieces.BISHOP)
        val lines = CoachId.entries.map { DialogueComposer.line(it, event) }.toSet()
        assertTrue("Coaches should differ, got $lines", lines.size >= 4)
    }

    @Test
    fun checkmateLineIsFactualForEveryCoach() {
        for (coach in CoachId.entries) {
            val line = DialogueComposer.line(coach, CoachEvent.Mate(Side.BLACK))
            assertTrue(
                "$coach should report the mate: $line",
                line.contains("mate", ignoreCase = true),
            )
        }
    }

    @Test
    fun variantSelectionIsStableAndInRange() {
        val event = CoachEvent.GameStart
        for (coach in CoachId.entries) {
            val a = DialogueComposer.line(coach, event, variant = 0)
            val b = DialogueComposer.line(coach, event, variant = 7)
            assertTrue(a.isNotBlank())
            assertTrue(b.isNotBlank())
            // Same variant must be deterministic.
            assertEquals(a, DialogueComposer.line(coach, event, variant = 0))
        }
    }

    private fun explanation(
        san: String = "Nf3",
        movedType: Int = Pieces.KNIGHT,
        capturedType: Int = 0,
        promotionType: Int = 0,
        givesCheck: Boolean = false,
        castles: Boolean = false,
        develops: Boolean = true,
        occupiesCentre: Boolean = false,
        controlsCentre: Boolean = true,
        attackedTypes: List<Int> = emptyList(),
        missedMate: Boolean = false,
        onlyLegalMove: Boolean = false,
        phase: GamePhase = GamePhase.OPENING,
    ) = MoveExplanation(
        san = san,
        by = Side.WHITE,
        movedType = movedType,
        fromSquare = "g1",
        toSquare = "f3",
        capturedType = capturedType,
        promotionType = promotionType,
        givesCheck = givesCheck,
        castles = castles,
        develops = develops,
        occupiesCentre = occupiesCentre,
        controlsCentre = controlsCentre,
        attackedTypes = attackedTypes,
        missedMate = missedMate,
        onlyLegalMove = onlyLegalMove,
        phase = phase,
    )

    private fun review(
        quality: MoveQuality,
        bestSan: String? = "Nc3",
        before: String = "+0.4",
        after: String = "-1.1",
    ) = MoveReview(
        plyIndex = 0,
        quality = quality,
        centipawnLoss = 150,
        bestMoveSan = bestSan,
        evalBefore = before,
        evalAfter = after,
    )

    @Test
    fun explanationsDescribeWhatTheMoveAccomplished() {
        val developing = explanation()
        for (coach in CoachId.entries) {
            val line = DialogueComposer.explanation(coach, developing)
            assertTrue(
                "$coach should explain the development: $line",
                line.contains("knight", ignoreCase = true) ||
                    line.contains("develop", ignoreCase = true) ||
                    line.contains("centre", ignoreCase = true),
            )
        }

        val capture = explanation(san = "Nxe5", capturedType = Pieces.ROOK)
        for (coach in CoachId.entries) {
            val line = DialogueComposer.explanation(coach, capture)
            assertTrue(
                "$coach should name the captured rook: $line",
                line.contains("rook", ignoreCase = true),
            )
        }
    }

    @Test
    fun quietExplanationsNeverInventMateOrCheck() {
        val quiet = explanation()
        for (coach in CoachId.entries) {
            val line = DialogueComposer.explanation(coach, quiet)
            assertFalse("$coach invented mate: $line", line.contains("mate", ignoreCase = true))
            assertFalse("$coach invented check: $line", line.contains("check", ignoreCase = true))
        }
    }

    @Test
    fun mistakeReviewsNameTheBetterMoveAndTheEvaluation() {
        for (coach in CoachId.entries) {
            val line = DialogueComposer.review(
                coach,
                explanation(),
                review(MoveQuality.MISTAKE),
            )
            assertTrue(
                "$coach should suggest Nc3: $line",
                line.contains("Nc3"),
            )
            if (coach != CoachId.IRA) {
                assertTrue(
                    "$coach should quote the evaluation: $line",
                    line.contains("+0.4") && line.contains("-1.1"),
                )
            }
        }
    }

    @Test
    fun iraStaysWithinFourWordsForExplanationsAndReviews() {
        val lines = buildList {
            for (coachLine in listOf(
                explanation(),
                explanation(san = "O-O", castles = true, develops = false),
                explanation(san = "e8=Q", promotionType = Pieces.QUEEN),
                explanation(san = "Nxe5", capturedType = Pieces.ROOK, develops = false),
                explanation(san = "Qh5+", givesCheck = true, develops = false),
                explanation(san = "Nf3", missedMate = true),
            )) {
                add(DialogueComposer.explanation(CoachId.IRA, coachLine))
            }
            for (quality in MoveQuality.entries) {
                add(DialogueComposer.review(CoachId.IRA, explanation(), review(quality)))
            }
        }
        for (line in lines) {
            val words = line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            assertTrue("Ira used ${words.size} words: $line", words.size <= 4)
        }
    }

    @Test
    fun brilliantReviewsPraiseTheSacrifice() {
        for (coach in CoachId.entries) {
            val line = DialogueComposer.review(
                coach,
                explanation(),
                review(MoveQuality.BRILLIANT),
            )
            assertTrue(
                "$coach should call it brilliant: $line",
                line.contains("brilliant", ignoreCase = true),
            )
        }
    }

    @Test
    fun endgameBlundersAreLabelledAsEndgameSlips() {
        val endgame = explanation(phase = GamePhase.ENDGAME)
        val line = DialogueComposer.review(
            CoachId.MATTHEW,
            endgame,
            review(MoveQuality.BLUNDER),
        )
        assertTrue("expected an endgame label: $line", line.contains("Endgame"))
    }

    @Test
    fun summaryQuotesItsOwnCountsAndAccuracy() {
        val reviews = listOf(
            MoveReview(0, MoveQuality.BEST, 0, "Nc3", "+0.2", "+0.2"),
            MoveReview(1, MoveQuality.MISTAKE, 150, "Nc3", "+0.4", "-1.1"),
            MoveReview(2, MoveQuality.BLUNDER, 400, "Nc3", "-1.1", "-5.1"),
        )
        for (coach in CoachId.entries) {
            val line = DialogueComposer.summary(coach, reviews)
            assertTrue("$coach should quote accuracy: $line", line.contains("%"))
            if (coach != CoachId.IRA) {
                assertTrue("$coach should count the mistake: $line", line.contains("1 mistake"))
                assertTrue("$coach should count the blunder: $line", line.contains("1 blunder"))
            }
            // (100 + 30 + 0) / 3 = 43
            assertTrue("$coach should quote 43%: $line", line.contains("43%"))
        }
    }

    @Test
    fun coachesSoundDifferentWhenReviewingTheSameMistake() {
        val lines = CoachId.entries
            .map { DialogueComposer.review(it, explanation(), review(MoveQuality.BLUNDER)) }
            .toSet()
        assertTrue("Coaches should differ, got $lines", lines.size >= 4)
    }
}
