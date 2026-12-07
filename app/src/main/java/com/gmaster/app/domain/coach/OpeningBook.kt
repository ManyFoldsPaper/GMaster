package com.gmaster.app.domain.coach

/**
 * A small, curated book of mainline openings, used only to notice when a game leaves
 * the well-trodden paths early. It is deliberately shallow (the first two moves for each
 * side) and only speaks up when the previous position *was* in the book, so it never
 * claims knowledge it does not have.
 *
 * UCI notation (`e2e4`) keeps the comparison independent of SAN formatting.
 */
object OpeningBook {

    /** Deepest ply at which a deviation may be called. */
    private const val MAX_PLY = 4

    private val lines: List<List<String>> = listOf(
        // 1.e4 e5
        listOf("e2e4", "e7e5"),
        listOf("e2e4", "e7e5", "g1f3", "b8c6"),
        listOf("e2e4", "e7e5", "g1f3", "g8f6"),
        listOf("e2e4", "e7e5", "f1c4"),
        listOf("e2e4", "e7e5", "b1c3"),
        listOf("e2e4", "e7e5", "f2f4"),
        // 1.e4 others
        listOf("e2e4", "c7c5"),
        listOf("e2e4", "e7e6"),
        listOf("e2e4", "c7c6"),
        listOf("e2e4", "d7d5"),
        listOf("e2e4", "d7d6"),
        // 1.d4
        listOf("d2d4", "d7d5"),
        listOf("d2d4", "g8f6"),
        listOf("d2d4", "d7d5", "c2c4"),
        listOf("d2d4", "d7d5", "g1f3"),
        listOf("d2d4", "g8f6", "c2c4", "e7e6"),
        listOf("d2d4", "g8f6", "c2c4", "g7g6"),
        // Others
        listOf("c2c4"),
        listOf("g1f3"),
    )

    /**
     * True when [prefix] (UCI moves from the start of the game, including the move just
     * played) leaves every book line, after having followed one.
     */
    fun isDeviation(prefix: List<String>): Boolean {
        if (prefix.isEmpty() || prefix.size > MAX_PLY) return false
        if (lines.any { it.startsWith(prefix) }) return false
        // Only call it a deviation if we were on a book line before this move.
        val previous = prefix.dropLast(1)
        return lines.any { it.startsWith(previous) }
    }

    private fun List<String>.startsWith(prefix: List<String>): Boolean {
        if (prefix.size > size) return false
        for (index in prefix.indices) {
            if (this[index] != prefix[index]) return false
        }
        return true
    }
}
