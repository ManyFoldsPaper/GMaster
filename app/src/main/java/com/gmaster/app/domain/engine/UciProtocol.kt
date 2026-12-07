package com.gmaster.app.domain.engine

import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Sq

/**
 * Parsing for the subset of the UCI protocol the app needs. Kept free of Android and
 * process code so it can be unit-tested with captured engine output.
 */
object UciProtocol {

    private val depthRegex = Regex("\\bdepth (\\d+)")
    private val multipvRegex = Regex("\\bmultipv (\\d+)")
    private val scoreRegex = Regex("\\bscore (cp|mate) (-?\\d+)")
    private val pvRegex = Regex("\\bpv (.+)$")
    private val bestMoveRegex = Regex("^bestmove\\s+(\\S+)(?:\\s+ponder\\s+(\\S+))?.*$")

    /** Returns null for `info` lines that carry no search result (e.g. currmove). */
    fun parseInfo(line: String): EngineLine? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("info ")) return null
        val score = scoreRegex.find(trimmed)?.let { match ->
            val value = match.groupValues[2].toIntOrNull() ?: return@let null
            when (match.groupValues[1]) {
                "cp" -> EngineScore.Centipawns(value)
                else -> EngineScore.Mate(value)
            }
        } ?: return null
        val depth = depthRegex.find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val multipv = multipvRegex.find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val pv = pvRegex.find(trimmed)?.groupValues?.get(1)
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }
            ?.filterNot { it == "(none)" }
            .orEmpty()
        return EngineLine(multipv = multipv, depth = depth, score = score, pv = pv)
    }

    /** Returns the best move and optional ponder move from a `bestmove` line. */
    fun parseBestMove(line: String): Pair<String?, String?>? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("bestmove")) return null
        val match = bestMoveRegex.matchEntire(trimmed) ?: return null
        val move = match.groupValues[1].takeUnless { it == "(none)" || it.isEmpty() }
        val ponder = match.groupValues[2].takeUnless { it == "(none)" || it.isEmpty() }
        return move to ponder
    }

    /**
     * Resolves a UCI move string such as `e2e4` or `e7e8q` against the caller's legal
     * moves. Returns null for anything the rules engine does not accept, which keeps a
     * malformed or stale engine answer from ever mutating the game.
     */
    fun toMove(uci: String, legalMoves: List<Move>): Move? {
        val normalized = uci.trim().lowercase()
        if (normalized.length !in 4..5) return null
        val from = Sq.parse(normalized.substring(0, 2))
        val to = Sq.parse(normalized.substring(2, 4))
        if (from == Sq.NONE || to == Sq.NONE) return null
        val promotionType = if (normalized.length == 5) {
            when (normalized[4]) {
                'q' -> Pieces.QUEEN
                'r' -> Pieces.ROOK
                'b' -> Pieces.BISHOP
                'n' -> Pieces.KNIGHT
                else -> return null
            }
        } else {
            0
        }
        return legalMoves.firstOrNull {
            it.from == from && it.to == to && it.promotion == promotionType
        }
    }

    /** Converts a UCI score to an approximate centipawn value for simple comparisons. */
    fun centipawns(score: EngineScore): Int = when (score) {
        is EngineScore.Centipawns -> score.value
        is EngineScore.Mate -> if (score.moves >= 0) 100_000 - score.moves else -100_000 - score.moves
    }

    /** Flips a score to White's point of view, given the side to move. */
    fun whitePov(score: EngineScore, sideToMove: Char): EngineScore = when (score) {
        is EngineScore.Centipawns ->
            if (sideToMove == 'b') EngineScore.Centipawns(-score.value) else score
        is EngineScore.Mate ->
            if (sideToMove == 'b') EngineScore.Mate(-score.moves) else score
    }
}
