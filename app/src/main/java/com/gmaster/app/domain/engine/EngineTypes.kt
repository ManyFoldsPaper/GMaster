package com.gmaster.app.domain.engine

/** A score reported by a UCI engine, always from the side-to-move's point of view. */
sealed interface EngineScore {
    data class Centipawns(val value: Int) : EngineScore {
        override fun toString(): String = String.format("%+.2f", value / 100.0)
    }

    /** Positive means the side to move mates in [moves]; negative means it gets mated. */
    data class Mate(val moves: Int) : EngineScore {
        override fun toString(): String = if (moves >= 0) "#$moves" else "#-${-moves}"
    }
}

/** One principal variation (MultiPV line) reported by the engine. */
data class EngineLine(
    val multipv: Int,
    val depth: Int,
    val score: EngineScore,
    val pv: List<String>,
) {
    val bestMove: String? get() = pv.firstOrNull()
}

/** Final result of one search. */
data class EngineResult(
    val bestMove: String?,
    val ponder: String?,
    val lines: List<EngineLine>,
    val depth: Int,
) {
    val topLine: EngineLine? get() = lines.minByOrNull { it.multipv }
}

/** Everything the UI needs to show a real, auditable evaluation. */
data class EngineEvaluation(
    val fen: String,
    val bestMove: String?,
    val score: EngineScore?,
    val depth: Int,
    val lines: List<EngineLine>,
    val engineName: String,
    val engineVersion: String,
)

/** A move chosen for the opponent, with the evaluation behind it. */
data class EngineMove(
    val uci: String,
    val evaluation: EngineEvaluation,
)

enum class EngineAvailability {
    NOT_PREPARED,
    PREPARING,
    READY,
    UNAVAILABLE,
}
