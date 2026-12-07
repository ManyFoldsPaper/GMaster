package com.gmaster.app.data.engine

import com.gmaster.app.domain.engine.EngineBudget
import com.gmaster.app.domain.engine.EngineLine
import com.gmaster.app.domain.engine.EngineResult
import com.gmaster.app.domain.engine.UciProtocol
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A single Stockfish process speaking UCI.
 *
 * Requests are serialized with a mutex. The reader coroutine owns stdout and completes
 * the pending search when `bestmove` arrives. A stalled search is cancelled with
 * `stop`; if the process does not recover it is killed and restarted on the next call.
 * Every method performs blocking I/O on [Dispatchers.IO].
 */
class UciEngine(
    private val binary: File,
    private val net: File,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val lock = Any()

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null
    private var ready = false

    private var uciOk: CompletableDeferred<Unit>? = null
    private var readyOk: CompletableDeferred<Unit>? = null
    private var pending: CompletableDeferred<EngineResult>? = null

    private val lines = LinkedHashMap<Int, EngineLine>()
    private var searchDepth = 0

    @Volatile
    var engineName: String = "Stockfish"
        private set

    @Volatile
    var engineVersion: String = "unknown"
        private set

    val isReady: Boolean get() = ready

    suspend fun ensureReady(): Result<Unit> = mutex.withLock {
        runCatching { ensureReadyLocked() }
    }

    /** Tells the engine to forget the previous game's hash/repetition state. */
    suspend fun newGame() = mutex.withLock {
        if (ready) runCatching { send("ucinewgame") }
    }

    private suspend fun ensureReadyLocked() {
        if (ready) return
        startProcess()
        val uciSignal = CompletableDeferred<Unit>()
        synchronized(lock) { uciOk = uciSignal }
        send("uci")
        withTimeout(15_000) { uciSignal.await() }
        send("setoption name EvalFile value ${net.absolutePath}")
        send("setoption name Threads value 1")
        send("setoption name Hash value 32")
        val readySignal = CompletableDeferred<Unit>()
        synchronized(lock) { readyOk = readySignal }
        send("isready")
        withTimeout(30_000) { readySignal.await() }
        ready = true
    }

    private fun startProcess() {
        stopProcess()
        val started = ProcessBuilder(binary.absolutePath)
            .directory(net.parentFile)
            .redirectErrorStream(true)
            .start()
        process = started
        writer = started.outputStream.bufferedWriter()
        readerJob = scope.launch {
            try {
                started.inputStream.bufferedReader().use { reader ->
                    readLoop(reader)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (closed: IOException) {
                // Closing the process pipes during shutdown/restart can interrupt a
                // blocking read. That is expected and must not fail the caller.
            } finally {
                synchronized(lock) {
                    if (process === started) {
                        ready = false
                        pending?.completeExceptionally(
                            IllegalStateException("Stockfish exited unexpectedly"),
                        )
                        pending = null
                    }
                }
            }
        }
    }

    private fun readLoop(reader: BufferedReader) {
        while (true) {
            val raw = reader.readLine() ?: break
            handleLine(raw.trim())
        }
    }

    private fun handleLine(line: String) {
        when {
            line == "uciok" -> synchronized(lock) { uciOk }?.complete(Unit)
            line == "readyok" -> synchronized(lock) { readyOk }?.complete(Unit)
            line.startsWith("id name ") -> engineName = line.removePrefix("id name ").trim()
            line.startsWith("id author ") -> engineVersion = line.removePrefix("id author ").trim()
            line.startsWith("info ") -> {
                val parsed = UciProtocol.parseInfo(line) ?: return
                synchronized(lock) {
                    val previous = lines[parsed.multipv]
                    if (previous == null || parsed.depth >= previous.depth) {
                        lines[parsed.multipv] = parsed
                    }
                    if (parsed.depth > searchDepth) searchDepth = parsed.depth
                }
            }
            line.startsWith("bestmove") -> {
                val move = UciProtocol.parseBestMove(line)
                val result = synchronized(lock) {
                    val snapshot = lines.values.sortedBy { it.multipv }
                    val completed = EngineResult(
                        bestMove = move?.first,
                        ponder = move?.second,
                        lines = snapshot,
                        depth = searchDepth,
                    )
                    val signal = pending
                    pending = null
                    signal to completed
                }
                result.first?.complete(result.second)
            }
        }
    }

    private fun send(command: String) {
        val out = writer ?: error("Engine is not running")
        out.write(command)
        out.newLine()
        out.flush()
    }

    private suspend fun configure(budget: EngineBudget) {
        send("setoption name MultiPV value ${budget.multiPv}")
        // Skill Level is sticky across searches. Full-strength callers (evaluate/review)
        // pass null, so reset it explicitly instead of inheriting the opponent's level.
        send("setoption name Skill Level value ${budget.skill ?: 20}")
        if (budget.useLimitStrength) {
            send("setoption name UCI_LimitStrength value true")
            send("setoption name UCI_Elo value ${budget.uciElo ?: budget.elo}")
        } else {
            send("setoption name UCI_LimitStrength value false")
        }
        val readySignal = CompletableDeferred<Unit>()
        synchronized(lock) { readyOk = readySignal }
        send("isready")
        withTimeout(10_000) { readySignal.await() }
    }

    /**
     * Searches one position. [moveTimeMillis] is used when no node budget is supplied;
     * the watchdog always allows extra time for the engine to answer `stop`.
     */
    suspend fun search(
        fen: String,
        budget: EngineBudget,
        moveTimeMillis: Long = 0L,
    ): EngineResult = mutex.withLock {
        ensureReadyLocked()
        configure(budget)

        synchronized(lock) {
            lines.clear()
            searchDepth = 0
        }
        val signal = CompletableDeferred<EngineResult>()
        synchronized(lock) { pending = signal }

        send("position fen $fen")
        val go = buildString {
            append("go")
            if (moveTimeMillis > 0L) append(" movetime $moveTimeMillis")
            if (budget.nodes > 0L) append(" nodes ${budget.nodes}")
            if (budget.depth > 0) append(" depth ${budget.depth}")
        }
        send(go)

        val timeout = (if (moveTimeMillis > 0L) moveTimeMillis else 5_000L) + 15_000L
        try {
            return withTimeout(timeout) { signal.await() }
        } catch (timeoutError: TimeoutCancellationException) {
            // The engine overran its budget. Ask it to stop; if it cannot, kill it so
            // the next search starts from a clean process.
            runCatching { send("stop") }
            val recovered = try {
                withTimeout(3_000) { signal.await() }
            } catch (second: TimeoutCancellationException) {
                null
            }
            if (recovered == null) {
                stopProcess()
                throw IllegalStateException("Stockfish stopped responding")
            }
            return recovered
        } catch (cancelled: CancellationException) {
            // A newer request cancelled this one (new game, undo). Always stop the
            // search before releasing the mutex, otherwise the next `go` would be
            // queued behind an unfinished search.
            runCatching { send("stop") }
            withContext(NonCancellable) {
                withTimeoutOrNull(2_000) { signal.await() }
            }
            throw cancelled
        }
    }

    private fun stopProcess() {
        ready = false
        synchronized(lock) {
            pending?.completeExceptionally(IllegalStateException("Stockfish stopped"))
            pending = null
        }
        runCatching { writer?.close() }
        writer = null
        runCatching { process?.destroy() }
        process = null
        readerJob?.cancel()
        readerJob = null
    }

    fun close() {
        runCatching { if (process != null) send("quit") }
        stopProcess()
        scope.cancel()
    }
}
