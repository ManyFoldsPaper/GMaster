package com.gmaster.app.domain.assessment

/**
 * The eight assessment positions. Each is a legal position with exactly the intended
 * tactical idea available to the side to move; `AssessmentPuzzlesTest` checks that the
 * solution is legal and that the claimed motif (mate, capture, check, promotion) is real.
 */
object AssessmentPuzzles {

    val all: List<AssessmentPuzzle> = listOf(
        AssessmentPuzzle(
            id = "back-rank",
            motif = "Back-rank mate",
            fen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
            solutionUci = "e1e8",
            weight = 500,
            mates = true,
        ),
        AssessmentPuzzle(
            id = "queen-mate",
            motif = "Queen mate",
            fen = "7k/5K2/8/8/8/8/8/6Q1 w - - 0 1",
            solutionUci = "g1g7",
            weight = 700,
            mates = true,
        ),
        AssessmentPuzzle(
            id = "knight-fork",
            motif = "Knight fork",
            fen = "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1",
            solutionUci = "d5c7",
            weight = 900,
            givesCheck = true,
        ),
        AssessmentPuzzle(
            id = "pin",
            motif = "Pin and win",
            fen = "3k4/8/5n2/6B1/8/8/8/4K3 w - - 0 1",
            solutionUci = "g5f6",
            weight = 1100,
            givesCheck = true,
            captures = true,
        ),
        AssessmentPuzzle(
            id = "skewer",
            motif = "Skewer",
            fen = "4k3/8/8/4q3/8/8/8/4R1K1 w - - 0 1",
            solutionUci = "e1e5",
            weight = 1300,
            givesCheck = true,
            captures = true,
        ),
        AssessmentPuzzle(
            id = "promotion",
            motif = "Promotion",
            fen = "7k/P7/8/8/8/8/8/7K w - - 0 1",
            solutionUci = "a7a8q",
            weight = 1500,
            givesCheck = true,
            promotes = true,
        ),
        AssessmentPuzzle(
            id = "capture-attacker",
            motif = "Remove the attacker",
            fen = "4k3/8/8/8/8/8/4q3/4K3 w - - 0 1",
            solutionUci = "e1e2",
            weight = 1700,
            captures = true,
        ),
        AssessmentPuzzle(
            id = "smothered-mate",
            motif = "Smothered mate",
            fen = "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1",
            solutionUci = "g5f7",
            weight = 1900,
            mates = true,
        ),
    )

    const val PUZZLE_COUNT = 8
}
