package com.gmaster.app.domain.puzzle

import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.model.CoachId

/**
 * Puzzle-specific coaching. Every line is built from facts already verified in the
 * seed: the category, the solver's moves and the final position. No tactic is invented.
 *
 * All five coaches rotate by puzzle id (see [Puzzle.coachIndex]) and describe the same
 * chess facts in their own voice.
 */
object PuzzleCoach {

    fun intro(coach: CoachId, puzzle: Puzzle): String {
        val side = if (puzzle.solverSide == Side.WHITE) "White" else "Black"
        val task = puzzle.category.objective
        return when (coach) {
            CoachId.TABEEN -> "$side to move. $task — and make it hurt."
            CoachId.MATTHEW -> "$side to move. Calm down and find the move. $task."
            CoachId.MANYFOLDS -> "$side to move. $task. Precision first."
            CoachId.RADIT -> "$side to move! $task. Quick eyes!"
            CoachId.IRA -> "$side. $task."
        }
    }

    fun wrong(coach: CoachId): String = when (coach) {
        CoachId.TABEEN -> "No! That is legal, but it is not the kill. Look again."
        CoachId.MATTHEW -> "Legal, but not the best. Check what the opponent is defending."
        CoachId.MANYFOLDS -> "Not the move. Recalculate the forcing line."
        CoachId.RADIT -> "Not it. Something sharper is there!"
        CoachId.IRA -> "Wrong. Try again."
    }

    fun correct(coach: CoachId, step: PuzzleStep): String = when (coach) {
        CoachId.TABEEN -> "${step.san}! Yes. Keep going."
        CoachId.MATTHEW -> "${step.san}. That is the precise move."
        CoachId.MANYFOLDS -> "${step.san}. Correct. Finish it."
        CoachId.RADIT -> "${step.san}! Fast and accurate."
        CoachId.IRA -> "${step.san}. Good."
    }

    fun hint(coach: CoachId, hint: String): String = when (coach) {
        CoachId.TABEEN -> "Hint: $hint"
        CoachId.MATTHEW -> "A quiet hint: $hint"
        CoachId.MANYFOLDS -> "Hint. $hint"
        CoachId.RADIT -> "Psst — $hint"
        CoachId.IRA -> "Hint. $hint"
    }

    fun solved(coach: CoachId, puzzle: Puzzle, hintsUsed: Int): String {
        val clean = if (hintsUsed == 0) "No hints." else "Used $hintsUsed hint(s)."
        return when (coach) {
            CoachId.TABEEN -> "Solved! $clean The line was ${puzzle.solutionLine}."
            CoachId.MATTHEW -> "Well calculated. $clean The full line: ${puzzle.solutionLine}."
            CoachId.MANYFOLDS -> "Solved. $clean ${puzzle.solutionLine}."
            CoachId.RADIT -> "Got it! $clean ${puzzle.solutionLine}."
            CoachId.IRA -> "Solved. $clean ${puzzle.solutionLine}."
        }
    }

    fun revealed(coach: CoachId, puzzle: Puzzle): String = when (coach) {
        CoachId.TABEEN -> "The line was ${puzzle.solutionLine}. Now go find it yourself!"
        CoachId.MATTHEW -> "Here is the verified line: ${puzzle.solutionLine}. Study the idea."
        CoachId.MANYFOLDS -> "Solution: ${puzzle.solutionLine}. Learn the pattern."
        CoachId.RADIT -> "It was ${puzzle.solutionLine}. Try the next one!"
        CoachId.IRA -> "Solution: ${puzzle.solutionLine}."
    }

    fun explanation(puzzle: Puzzle): String {
        val solverSan = puzzle.san.filterIndexed { index, _ -> index % 2 == 0 }
        val idea = when (puzzle.category) {
            PuzzleCategory.MATE_1 -> "The move covers every escape and gives checkmate."
            PuzzleCategory.MATE_2 -> "The forcing sequence leaves the king with no defence."
            PuzzleCategory.MATE_3 -> "Each check narrows the king's options until mate is unavoidable."
            PuzzleCategory.FORK -> "The key move attacks two targets at once, so one cannot be saved."
            PuzzleCategory.PIN -> "The pinned piece cannot move without exposing something more valuable."
            PuzzleCategory.SKEWER -> "The attack hits a more valuable piece first; it must move and lose the piece behind it."
            PuzzleCategory.DISCOVERED_ATTACK -> "Moving one piece opens a line for the piece behind it, creating two threats."
            PuzzleCategory.DEFLECTION -> "The defender is forced away from the square or piece it was guarding."
            PuzzleCategory.REMOVE_DEFENDER -> "Removing the defender leaves the target undefended."
            PuzzleCategory.SACRIFICE -> "Material is given up to break the defensive structure and force a win."
            PuzzleCategory.DEFENCE -> "This is the most resilient defensive resource in the position."
            PuzzleCategory.ENDGAME -> "The line converts the endgame advantage through king activity and pawn play."
            PuzzleCategory.QUIET_MOVE -> "The strongest move is quiet: it improves the position without forcing anything."
            PuzzleCategory.OPENING -> "The opponent's opening setup has a tactical flaw, and this punishes it."
            PuzzleCategory.VERY_LONG -> "The solution is a long forcing line, not a one-move trick."
            PuzzleCategory.MASTER -> "This is the kind of precise move strong players find in a complex position."
        }
        return buildString {
            append(idea)
            append(" Your verified moves: ")
            append(solverSan.joinToString(" "))
            append(".")
        }
    }
}
