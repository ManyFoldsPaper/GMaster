package com.gmaster.app.data.engine

import android.content.Context
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.coach.CoachStyles
import com.gmaster.app.domain.coach.StyleSelector
import com.gmaster.app.domain.engine.DifficultyLadder
import com.gmaster.app.domain.engine.EngineAvailability
import com.gmaster.app.domain.engine.EngineBudget
import com.gmaster.app.domain.engine.EngineEvaluation
import com.gmaster.app.domain.engine.EngineMove
import com.gmaster.app.domain.engine.EngineResult
import com.gmaster.app.domain.engine.EngineScore
import com.gmaster.app.domain.engine.UciProtocol
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * App-facing engine API: install, handshake, real analysis and opponent move selection.
 * All heavy work runs on [Dispatchers.IO]; callers only see suspend functions and state.
 */
class EngineRepository(context: Context) {

    private val installer = StockfishInstaller(context.applicationContext)
    private val prepareMutex = Mutex()
    private var engine: UciEngine? = null

    private val _availability = MutableStateFlow(EngineAvailability.NOT_PREPARED)
    val availability: StateFlow<EngineAvailability> = _availability.asStateFlow()

    private val _status = MutableStateFlow("Engine not started")
    val status: StateFlow<String> = _status.asStateFlow()

    suspend fun prepare(): Result<Unit> = withContext(Dispatchers.IO) {
        prepareMutex.withLock {
            if (_availability.value == EngineAvailability.READY) return@withLock Result.success(Unit)
            _availability.value = EngineAvailability.PREPARING
            _status.value = "Installing engine files…"
            runCatching {
                val files = installer.install { stage -> _status.value = stage }
                if (!files.binary.canExecute()) {
                    files.binary.setExecutable(true, false)
                }
                val instance = engine ?: UciEngine(files.binary, files.net).also { engine = it }
                _status.value = "Starting Stockfish…"
                instance.ensureReady().getOrThrow()
                _status.value = "${instance.engineName} ready"
                _availability.value = EngineAvailability.READY
            }.onFailure { error ->
                _availability.value = EngineAvailability.UNAVAILABLE
                _status.value = "Engine unavailable: ${error.message ?: "unknown error"}"
                engine?.close()
                engine = null
            }
        }
    }

    suspend fun evaluate(
        fen: String,
        multiPv: Int = 3,
        depth: Int = 14,
        moveTimeMillis: Long = 1_500L,
    ): Result<EngineEvaluation> = withContext(Dispatchers.IO) {
        val instance = engine ?: return@withContext Result.failure(
            IllegalStateException("Engine is not prepared"),
        )
        runCatching {
            val budget = EngineBudget(
                elo = 2700,
                useLimitStrength = false,
                uciElo = null,
                skill = null,
                depth = depth,
                nodes = 0L,
                multiPv = multiPv,
                cpWindow = 0,
                randomness = 0f,
            )
            val result = instance.search(fen, budget, moveTimeMillis)
            toEvaluation(fen, instance, result)
        }
    }

    /**
     * Chooses and returns the opponent's move at the requested strength. The selected
     * line is always a legal engine PV move; callers still validate it against their
     * own legal-move list before playing it.
     */
    suspend fun chooseMove(
        fen: String,
        difficulty: Difficulty,
        remainingMillis: Long,
        coach: CoachId? = null,
        seed: Long = System.nanoTime(),
    ): Result<EngineMove> = withContext(Dispatchers.IO) {
        val instance = engine ?: return@withContext Result.failure(
            IllegalStateException("Engine is not prepared"),
        )
        runCatching {
            val budget = DifficultyLadder.budgetFor(difficulty)
            val moveTime = DifficultyLadder.moveTimeMillis(remainingMillis)
            val result = instance.search(fen, budget, moveTime)
            // The style may only reorder engine-approved lines inside a centipawn-loss
            // budget, so it can never turn a coach into a stronger or unsound player.
            val chosen = if (coach == null) {
                DifficultyLadder.chooseMove(result, budget, Random(seed))
            } else {
                val board = Board.fromFen(fen)
                StyleSelector.choose(
                    result = result,
                    budget = budget,
                    style = CoachStyles.of(coach),
                    board = board,
                    ply = board.fullmoveNumber * 2,
                    random = Random(seed),
                )
            } ?: throw IllegalStateException("Engine returned no move")
            EngineMove(uci = chosen, evaluation = toEvaluation(fen, instance, result))
        }
    }

    suspend fun newGame() = withContext(Dispatchers.IO) {
        engine?.newGame()
    }

    fun close() {
        engine?.close()
        engine = null
        _availability.value = EngineAvailability.NOT_PREPARED
        _status.value = "Engine stopped"
    }

    private fun toEvaluation(
        fen: String,
        instance: UciEngine,
        result: EngineResult,
    ): EngineEvaluation {
        val sideToMove = fen.split(Regex("\\s+")).getOrNull(1)?.firstOrNull() ?: 'w'
        val top = result.topLine
        val whiteScore = top?.let { UciProtocol.whitePov(it.score, sideToMove) }
        return EngineEvaluation(
            fen = fen,
            bestMove = result.bestMove ?: top?.bestMove,
            score = whiteScore,
            depth = result.depth,
            lines = result.lines,
            engineName = instance.engineName,
            engineVersion = instance.engineVersion,
        )
    }
}

/** Convenience for the UI: a compact, honest evaluation label. */
fun EngineEvaluation.label(): String = when (val value = score) {
    null -> "—"
    is EngineScore.Centipawns -> value.toString()
    is EngineScore.Mate -> value.toString()
}
