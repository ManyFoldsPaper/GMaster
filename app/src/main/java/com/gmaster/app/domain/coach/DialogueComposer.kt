package com.gmaster.app.domain.coach

import com.gmaster.app.domain.chess.GameStatus
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.game.PlayedMove
import com.gmaster.app.domain.model.CoachId

/**
 * Turns a verified [CoachEvent] into one line of personality-driven speech.
 *
 * Rules:
 * - The composer only mentions facts carried by the event (a capture, a check, a
 *   promotion, a missed mate, a result). It never invents tactics.
 * - Every coach describes the same fact in its own voice.
 * - Ira keeps to a tiny vocabulary, but still exactly the same facts.
 */
object DialogueComposer {

    fun line(coach: CoachId, event: CoachEvent, variant: Int = 0): String = when (coach) {
        CoachId.TABEEN -> tabeen(event, variant)
        CoachId.MATTHEW -> matthew(event, variant)
        CoachId.MANYFOLDS -> manyFolds(event, variant)
        CoachId.RADIT -> radit(event, variant)
        CoachId.IRA -> ira(event, variant)
    }

    private fun pieceName(type: Int): String = when (type) {
        Pieces.PAWN -> "pawn"
        Pieces.KNIGHT -> "knight"
        Pieces.BISHOP -> "bishop"
        Pieces.ROOK -> "rook"
        Pieces.QUEEN -> "queen"
        Pieces.KING -> "king"
        else -> "piece"
    }

    private fun pick(options: List<String>, variant: Int): String =
        options[Math.floorMod(variant, options.size)]

    private fun tabeen(event: CoachEvent, variant: Int): String = when (event) {
        CoachEvent.GameStart -> pick(
            listOf(
                "Let's go! I want blood on the board.",
                "New game. Time to attack.",
            ),
            variant,
        )
        is CoachEvent.Move -> when {
            event.missedMate -> pick(
                listOf(
                    "You had mate in one! ${event.san} misses it. Look again.",
                    "${event.san}? There was mate in one. Focus!",
                ),
                variant,
            )
            event.promotionType != 0 -> pick(
                listOf(
                    "Promotion! ${event.san}. That pawn was always a queen.",
                    "${event.san}! A new queen joins the attack.",
                ),
                variant,
            )
            event.capturedType != 0 -> pick(
                listOf(
                    "${event.san}. I'll take that ${pieceName(event.capturedType)}!",
                    "${pieceName(event.capturedType)}? Mine. ${event.san}.",
                    "${event.san}. Free ${pieceName(event.capturedType)} — perfect.",
                ),
                variant,
            )
            event.givesCheck -> pick(
                listOf(
                    "Check! ${event.san}. Keep him running.",
                    "${event.san}. Check. Now finish it!",
                ),
                variant,
            )
            else -> pick(
                listOf(
                    "${event.san}. Keep the pressure on.",
                    "Develop and hit something.",
                    "${event.san}. I want an attack.",
                ),
                variant,
            )
        }
        is CoachEvent.Mate -> "Checkmate. The king falls."
        CoachEvent.Stalemate -> "Stalemate. He wriggled out."
        is CoachEvent.Draw -> "A draw by ${event.reason}. Next time we finish it."
        is CoachEvent.Resigned -> "${event.winner.displayName} wins by resignation."
        is CoachEvent.Timeout -> "${event.winner.displayName} wins on time."
    }

    private fun matthew(event: CoachEvent, variant: Int): String = when (event) {
        CoachEvent.GameStart -> pick(
            listOf(
                "Let's play a clean game. Small edges win.",
                "Calm and precise. Let's begin.",
            ),
            variant,
        )
        is CoachEvent.Move -> when {
            event.missedMate -> pick(
                listOf(
                    "${event.san} overlooks mate in one. Find the forcing line.",
                    "Mate in one was there. ${event.san} misses it.",
                ),
                variant,
            )
            event.promotionType != 0 -> pick(
                listOf(
                    "${event.san} promotes. A new queen changes everything.",
                    "Promotion by ${event.san}. Convert carefully.",
                ),
                variant,
            )
            event.capturedType != 0 -> pick(
                listOf(
                    "${event.san}. I'll take the ${pieceName(event.capturedType)}.",
                    "${pieceName(event.capturedType)} captured with ${event.san}.",
                    "${event.san}. The ${pieceName(event.capturedType)} was loose.",
                ),
                variant,
            )
            event.givesCheck -> pick(
                listOf(
                    "${event.san} gives check. Keep it controlled.",
                    "${event.san}. Check — don't overextend.",
                ),
                variant,
            )
            else -> pick(
                listOf(
                    "${event.san}. Solid. Improve your worst piece.",
                    "Good. ${event.san} keeps the structure sound.",
                    "${event.san}. Patience. Small edges win.",
                ),
                variant,
            )
        }
        is CoachEvent.Mate -> "Checkmate. The position was decided."
        CoachEvent.Stalemate -> "Stalemate. The draw is fair."
        is CoachEvent.Draw -> "Draw by ${event.reason}. A balanced result."
        is CoachEvent.Resigned -> "${event.winner.displayName} wins by resignation."
        is CoachEvent.Timeout -> "${event.winner.displayName} wins on time."
    }

    private fun manyFolds(event: CoachEvent, variant: Int): String = when (event) {
        CoachEvent.GameStart -> pick(
            listOf(
                "No excuses. Play the best move.",
                "Begin. Accuracy first.",
            ),
            variant,
        )
        is CoachEvent.Move -> when {
            event.missedMate -> pick(
                listOf(
                    "${event.san} missed forced mate. Be precise.",
                    "Mate in one was available. ${event.san} is not it.",
                ),
                variant,
            )
            event.promotionType != 0 -> pick(
                listOf(
                    "${event.san}. Promote. Convert.",
                    "Promotion by ${event.san}. Finish it.",
                ),
                variant,
            )
            event.capturedType != 0 -> pick(
                listOf(
                    "${event.san}. ${pieceName(event.capturedType)} taken. Justified.",
                    "${pieceName(event.capturedType)} captured with ${event.san}. Correct.",
                ),
                variant,
            )
            event.givesCheck -> pick(
                listOf(
                    "${event.san}. Check. Continue accurately.",
                    "${event.san} gives check. Stay precise.",
                ),
                variant,
            )
            else -> pick(
                listOf(
                    "${event.san}. Correct. Next.",
                    "Played ${event.san}. Continue accurately.",
                    "${event.san}. No excuses — keep the level.",
                ),
                variant,
            )
        }
        is CoachEvent.Mate -> "Checkmate. The result is clear."
        CoachEvent.Stalemate -> "Stalemate. Half a point."
        is CoachEvent.Draw -> "Draw by ${event.reason}."
        is CoachEvent.Resigned -> "${event.winner.displayName} wins by resignation."
        is CoachEvent.Timeout -> "${event.winner.displayName} wins on time."
    }

    private fun radit(event: CoachEvent, variant: Int): String = when (event) {
        CoachEvent.GameStart -> pick(
            listOf(
                "Ooh, a new game. Let's make it weird.",
                "Gambit time? Let's have fun.",
            ),
            variant,
        )
        is CoachEvent.Move -> when {
            event.missedMate -> pick(
                listOf(
                    "So close! ${event.san} missed mate in one.",
                    "Mate in one was right there. ${event.san} missed it!",
                ),
                variant,
            )
            event.promotionType != 0 -> pick(
                listOf(
                    "${event.san}! New queen, new tricks.",
                    "Promotion! ${event.san} changes the game.",
                ),
                variant,
            )
            event.capturedType != 0 -> pick(
                listOf(
                    "${event.san}! Grabbed the ${pieceName(event.capturedType)}. Surprise!",
                    "${pieceName(event.capturedType)} taken with ${event.san}! Fun.",
                    "${event.san}. Snack acquired: ${pieceName(event.capturedType)}.",
                ),
                variant,
            )
            event.givesCheck -> pick(
                listOf(
                    "${event.san}. Check — now scramble!",
                    "Check! ${event.san}. Run!",
                ),
                variant,
            )
            else -> pick(
                listOf(
                    "${event.san}. Sneaky. I like it.",
                    "Ooh, ${event.san}. Interesting.",
                    "${event.san}. Let's keep it weird.",
                ),
                variant,
            )
        }
        is CoachEvent.Mate -> "Checkmate! What a finish."
        CoachEvent.Stalemate -> "Stalemate! Sneaky escape."
        is CoachEvent.Draw -> "Draw by ${event.reason}. Rematch?"
        is CoachEvent.Resigned -> "${event.winner.displayName} wins by resignation."
        is CoachEvent.Timeout -> "${event.winner.displayName} wins on time."
    }

    /** Ira: tiny vocabulary, same facts. Every line is at most four words. */
    private fun ira(event: CoachEvent, variant: Int): String = when (event) {
        CoachEvent.GameStart -> pick(listOf("Play.", "Begin."), variant)
        is CoachEvent.Move -> when {
            event.missedMate -> pick(listOf("Mate missed.", "Missed mate."), variant)
            event.promotionType != 0 -> pick(listOf("Queen.", "Promoted."), variant)
            event.capturedType != 0 -> pick(
                listOf("Took ${pieceName(event.capturedType)}.", "Capture."),
                variant,
            )
            event.givesCheck -> pick(listOf("Check.", "Check."), variant)
            else -> pick(listOf("Fine.", "Next.", "Play."), variant)
        }
        is CoachEvent.Mate -> pick(listOf("Mate.", "${event.winner.displayName} wins."), variant)
        CoachEvent.Stalemate -> pick(listOf("Draw.", "Stalemate."), variant)
        is CoachEvent.Draw -> pick(listOf("Draw.", "Draw."), variant)
        is CoachEvent.Resigned -> pick(
            listOf("Resigned.", "${event.winner.displayName} wins."),
            variant,
        )
        is CoachEvent.Timeout -> pick(
            listOf("Time.", "${event.winner.displayName} wins."),
            variant,
        )
    }

    // ---------------------------------------------------------------------------------
    // Move explanation and review
    //
    // The functions below never narrate notation alone. They say what the move does
    // ([describe] is built only from board facts) and, once the engine has reviewed the
    // move, whether it was best/good/inaccurate/mistake/blunder, with the evaluation and
    // the engine's better move.
    // ---------------------------------------------------------------------------------

    /** A short, board-verified description of what the move accomplished. */
    private fun describe(ex: MoveExplanation): String {
        val facts = ArrayList<String>(4)
        if (ex.castles) facts.add("castles the king to safety")
        if (ex.isPromotion) facts.add("promotes to a ${pieceName(ex.promotionType)}")
        if (ex.isCapture) facts.add("captures the ${pieceName(ex.capturedType)}")
        if (ex.givesCheck) facts.add("gives check")
        if (ex.isFork) {
            facts.add("forks the " + ex.forkTargets.distinct().joinToString(" and ") { pieceName(it) })
        } else if (ex.attackedTypes.isNotEmpty()) {
            facts.add("attacks the ${pieceName(ex.attackedTypes.first())}")
        }
        if (ex.createsPin) facts.add("pins the ${pieceName(ex.pinnedTargets.first())}")
        if (ex.isSacrifice) facts.add("offers the ${pieceName(ex.movedType)}")
        if (ex.develops) facts.add("develops the ${pieceName(ex.movedType)}")
        if (ex.occupiesCentre) {
            facts.add("takes the centre")
        } else if (ex.controlsCentre) {
            facts.add("controls the centre")
        }
        if (ex.openingDeviation) facts.add("leaves the opening book")
        return when {
            facts.isEmpty() -> "keeps the position sound"
            facts.size == 1 -> facts[0]
            else -> facts.dropLast(1).joinToString(", ") + " and " + facts.last()
        }
    }

    private fun String.capitalised(): String =
        replaceFirstChar { if (it.isLowerCase()) it.uppercaseChar() else it }

    /**
     * One-line post-game wrap-up built only from the reviews that actually ran, so the
     * counts and accuracy are auditable rather than invented.
     */
    fun summary(
        coach: CoachId,
        reviews: List<MoveReview>,
        variant: Int = 0,
    ): String {
        val mistakes = reviews.count { it.quality == MoveQuality.MISTAKE }
        val blunders = reviews.count { it.quality == MoveQuality.BLUNDER }
        val accuracy = MoveReview.accuracy(reviews)
        fun plural(n: Int, noun: String) = "$n $noun" + if (n == 1) "" else "s"
        val count = "${plural(mistakes, "mistake")}, ${plural(blunders, "blunder")}"
        return when (coach) {
            CoachId.TABEEN -> if (blunders + mistakes == 0) {
                "Clean game! Accuracy $accuracy%. Next time, more blood."
            } else {
                "Accuracy $accuracy%. You gave away $count. Fix that and nobody stops you."
            }
            CoachId.MATTHEW -> if (blunders + mistakes == 0) {
                "Game over. Accuracy $accuracy% — a disciplined performance."
            } else {
                "Game over. Accuracy $accuracy%, with $count. Review those moments."
            }
            CoachId.MANYFOLDS -> "Accuracy $accuracy%. $count. Study the misses."
            CoachId.RADIT -> if (blunders + mistakes == 0) {
                "Accuracy $accuracy%! No disasters. Rematch?"
            } else {
                "Accuracy $accuracy%, and $count. Wild, but let's fix them."
            }
            CoachId.IRA -> "Accuracy $accuracy%."
        }
    }

    private fun best(r: MoveReview): String = r.bestMoveSan ?: "the engine move"

    /** Names the phase only when a slip happened there, so nothing is invented. */
    private fun slip(ex: MoveExplanation): String =
        if (ex.phase == GamePhase.ENDGAME) "Endgame slip. " else ""

    /** Instant explanation, before any engine review is available. */
    fun explanation(coach: CoachId, ex: MoveExplanation, variant: Int = 0): String =
        when (coach) {
            CoachId.TABEEN -> tabeenExplain(ex, variant)
            CoachId.MATTHEW -> matthewExplain(ex, variant)
            CoachId.MANYFOLDS -> manyFoldsExplain(ex, variant)
            CoachId.RADIT -> raditExplain(ex, variant)
            CoachId.IRA -> iraExplain(ex, variant)
        }

    /** Explanation plus the engine's verdict, including the player's mistakes. */
    fun review(coach: CoachId, ex: MoveExplanation, review: MoveReview, variant: Int = 0): String =
        when (coach) {
            CoachId.TABEEN -> tabeenReview(ex, review, variant)
            CoachId.MATTHEW -> matthewReview(ex, review, variant)
            CoachId.MANYFOLDS -> manyFoldsReview(ex, review, variant)
            CoachId.RADIT -> raditReview(ex, review, variant)
            CoachId.IRA -> iraReview(ex, review, variant)
        }

    private fun tabeenExplain(ex: MoveExplanation, variant: Int): String = when {
        ex.missedMate -> pick(
            listOf(
                "You had mate in one and ${ex.san} misses it. Look again!",
                "${ex.san}? Mate in one was sitting there. Find it!",
            ),
            variant,
        )
        ex.onlyLegalMove -> "${ex.san}. Forced. Keep fighting."
        else -> "${ex.san} ${describe(ex)}. " + pick(
            listOf("Now attack.", "Keep the pressure on.", "Good. Hit something next."),
            variant,
        )
    }

    private fun matthewExplain(ex: MoveExplanation, variant: Int): String = when {
        ex.missedMate -> "${ex.san} overlooks mate in one. Find the forcing line."
        ex.onlyLegalMove -> "${ex.san}. Forced, so play on calmly."
        else -> "${ex.san} ${describe(ex)}. " + pick(
            listOf("Small edges win.", "Calm and precise.", "Improve your worst piece next."),
            variant,
        )
    }

    private fun manyFoldsExplain(ex: MoveExplanation, variant: Int): String = when {
        ex.missedMate -> "Mate in one was available. ${ex.san} is not it."
        ex.onlyLegalMove -> "${ex.san}. Forced. Continue accurately."
        else -> "${ex.san}. ${describe(ex).capitalised()}. " + pick(
            listOf("Next.", "Continue accurately.", "No excuses."),
            variant,
        )
    }

    private fun raditExplain(ex: MoveExplanation, variant: Int): String = when {
        ex.missedMate -> "So close! ${ex.san} missed mate in one."
        ex.onlyLegalMove -> "${ex.san}. Only move. Stay weird."
        else -> "${ex.san}! ${describe(ex).capitalised()}. " + pick(
            listOf("I like it.", "Let's keep it weird.", "Interesting."),
            variant,
        )
    }

    private fun iraExplain(ex: MoveExplanation, variant: Int): String = when {
        ex.missedMate -> pick(listOf("Mate missed.", "Mate there."), variant)
        ex.castles -> pick(listOf("Castled.", "King safe."), variant)
        ex.isPromotion -> pick(listOf("Queen.", "Promoted."), variant)
        ex.isCapture -> pick(listOf("Took ${pieceName(ex.capturedType)}.", "Capture."), variant)
        ex.givesCheck -> pick(listOf("Check.", "Check."), variant)
        ex.develops -> pick(
            listOf("${pieceName(ex.movedType).capitalised()} out.", "Developed."),
            variant,
        )
        ex.occupiesCentre -> pick(listOf("Centre.", "Took centre."), variant)
        ex.controlsCentre -> pick(listOf("Centre held.", "Controls centre."), variant)
        ex.attackedTypes.isNotEmpty() -> pick(
            listOf("Attacks ${pieceName(ex.attackedTypes.first())}.", "Threat."),
            variant,
        )
        else -> pick(listOf("Fine.", "Next.", "Okay."), variant)
    }

    private fun tabeenReview(ex: MoveExplanation, r: MoveReview, variant: Int): String =
        when (r.quality) {
            MoveQuality.BRILLIANT ->
                "Brilliant! ${ex.san} ${describe(ex)}. That's the attack."
            MoveQuality.BEST -> pick(
                listOf(
                    "Best move. ${ex.san} ${describe(ex)}. Keep it up!",
                    "${ex.san} is the best move. ${describe(ex).capitalised()}. Now attack!",
                ),
                variant,
            )
            MoveQuality.GOOD -> "${ex.san} ${describe(ex)}. Solid — now find the attack."
            MoveQuality.INACCURACY ->
                "${ex.san} is loose. ${best(r)} was stronger " +
                    "(${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.MISTAKE ->
                "${slip(ex)}Mistake. ${best(r)} was better " +
                    "(${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.BLUNDER ->
                "${slip(ex)}Blunder! ${best(r)} was the move " +
                    "(${r.evalBefore} to ${r.evalAfter})."
        }

    private fun matthewReview(ex: MoveExplanation, r: MoveReview, variant: Int): String =
        when (r.quality) {
            MoveQuality.BRILLIANT ->
                "Brilliant. ${ex.san} ${describe(ex)} — calculated, not guessed."
            MoveQuality.BEST -> pick(
                listOf(
                    "Best move. ${ex.san} ${describe(ex)}. That is how you build an edge.",
                    "${ex.san} is best. ${describe(ex).capitalised()}. Well judged.",
                ),
                variant,
            )
            MoveQuality.GOOD -> "${ex.san} ${describe(ex)}. Good. Keep the structure sound."
            MoveQuality.INACCURACY ->
                "Inaccuracy: ${best(r)} was more accurate (${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.MISTAKE ->
                "${slip(ex)}Mistake: ${best(r)} was better " +
                    "(${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.BLUNDER ->
                "${slip(ex)}That loses material. ${best(r)} was the move " +
                    "(${r.evalBefore} to ${r.evalAfter})."
        }

    private fun manyFoldsReview(ex: MoveExplanation, r: MoveReview, variant: Int): String =
        when (r.quality) {
            MoveQuality.BRILLIANT -> "Brilliant. ${ex.san}. ${describe(ex).capitalised()}."
            MoveQuality.BEST -> pick(
                listOf("Best. ${ex.san}. ${describe(ex).capitalised()}.", "${ex.san}. Best. Next."),
                variant,
            )
            MoveQuality.GOOD -> "Good. ${ex.san}. ${describe(ex).capitalised()}."
            MoveQuality.INACCURACY ->
                "Inaccuracy. ${best(r)} was better. ${r.evalBefore} to ${r.evalAfter}."
            MoveQuality.MISTAKE ->
                "${slip(ex)}Mistake. ${best(r)} was better. " +
                    "${r.evalBefore} to ${r.evalAfter}."
            MoveQuality.BLUNDER ->
                "${slip(ex)}Blunder. ${best(r)} better. ${r.evalBefore} to ${r.evalAfter}."
        }

    private fun raditReview(ex: MoveExplanation, r: MoveReview, variant: Int): String =
        when (r.quality) {
            MoveQuality.BRILLIANT ->
                "${ex.san}! Brilliant! ${describe(ex).capitalised()} — wow."
            MoveQuality.BEST -> pick(
                listOf(
                    "${ex.san}! Best move. ${describe(ex).capitalised()} — love it.",
                    "Best! ${ex.san} ${describe(ex)}. Sneaky and strong.",
                ),
                variant,
            )
            MoveQuality.GOOD -> "${ex.san} works. ${describe(ex).capitalised()}."
            MoveQuality.INACCURACY ->
                "Ooh, that's loose. ${best(r)} was stronger " +
                    "(${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.MISTAKE ->
                "${slip(ex)}Ouch, a mistake! ${best(r)} was the move " +
                    "(${r.evalBefore} to ${r.evalAfter})."
            MoveQuality.BLUNDER ->
                "${slip(ex)}Yikes, a blunder! ${best(r)} was there " +
                    "(${r.evalBefore} to ${r.evalAfter})."
        }

    /** Ira: at most four words, but the same verdict and the same better move. */
    private fun iraReview(
        ex: MoveExplanation,
        r: MoveReview,
        variant: Int,
    ): String = when (r.quality) {
        MoveQuality.BRILLIANT -> "Brilliant!"
        MoveQuality.BEST -> pick(listOf("Best.", "Best move."), variant)
        MoveQuality.GOOD -> pick(listOf("Good.", "Fine."), variant)
        MoveQuality.INACCURACY -> "Sloppy. ${best(r)}."
        MoveQuality.MISTAKE ->
            if (ex.phase == GamePhase.ENDGAME) "Endgame. ${best(r)}." else "Mistake. ${best(r)}."
        MoveQuality.BLUNDER ->
            if (ex.phase == GamePhase.ENDGAME) "Endgame. ${best(r)}." else "Blunder. ${best(r)}."
    }
}

/**
 * Stable convenience wrapper: picks the latest event and a variant derived from the
 * move count, so the line does not flicker while only the clock is ticking.
 */
object CoachCommentary {

    fun line(coach: CoachId, history: List<PlayedMove>, status: GameStatus): String {
        val event = GameEventDetector.latest(history, status) ?: return ""
        return DialogueComposer.line(coach, event, history.size)
    }
}
