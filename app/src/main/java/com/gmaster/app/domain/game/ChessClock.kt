package com.gmaster.app.domain.game

import com.gmaster.app.domain.chess.Side

/**
 * Deterministic countdown clock for both sides.
 *
 * Time is injected (`nowMillis`) so the behaviour is fully testable on the JVM.
 * An unlimited game has `initialMillis == 0` and never counts down.
 */
class ChessClock(
    val initialMillis: Long,
    val incrementMillis: Long = 0L,
) {
    var whiteMillis: Long = initialMillis
        private set
    var blackMillis: Long = initialMillis
        private set

    var activeSide: Side? = null
        private set

    private var lastStamp: Long = 0L

    val isUnlimited: Boolean get() = initialMillis == 0L
    val isRunning: Boolean get() = activeSide != null

    fun remaining(side: Side): Long =
        if (side == Side.WHITE) whiteMillis else blackMillis

    fun start(side: Side, nowMillis: Long) {
        if (isUnlimited) return
        activeSide = side
        lastStamp = nowMillis
    }

    /**
     * Charges the elapsed time to the active side.
     * Returns the side whose flag fell, or null when both still have time.
     */
    fun tick(nowMillis: Long): Side? {
        val side = activeSide ?: return null
        if (isUnlimited) return null

        val elapsed = (nowMillis - lastStamp).coerceAtLeast(0L)
        lastStamp = nowMillis
        if (side == Side.WHITE) {
            whiteMillis = (whiteMillis - elapsed).coerceAtLeast(0L)
        } else {
            blackMillis = (blackMillis - elapsed).coerceAtLeast(0L)
        }
        return when {
            whiteMillis == 0L -> Side.WHITE
            blackMillis == 0L -> Side.BLACK
            else -> null
        }.also { if (it != null) activeSide = null }
    }

    /**
     * Ends the mover's turn and starts the opponent's. The mover receives the
     * increment, mirroring standard clock behaviour.
     */
    fun switchTo(side: Side, nowMillis: Long) {
        if (isUnlimited) return
        tick(nowMillis)?.let { return }
        val mover = side.opposite()
        if (mover == Side.WHITE) {
            whiteMillis += incrementMillis
        } else {
            blackMillis += incrementMillis
        }
        activeSide = side
        lastStamp = nowMillis
    }

    /** Stops the clock without changing the remaining time. */
    fun stop(nowMillis: Long) {
        if (isUnlimited) return
        tick(nowMillis)
        activeSide = null
    }

    fun reset() {
        whiteMillis = initialMillis
        blackMillis = initialMillis
        activeSide = null
        lastStamp = 0L
    }

    /** Restores a snapshot (used by undo). Time starts counting from [nowMillis]. */
    fun restore(
        white: Long,
        black: Long,
        active: Side?,
        nowMillis: Long,
    ) {
        if (isUnlimited) return
        whiteMillis = white
        blackMillis = black
        activeSide = active
        lastStamp = nowMillis
    }
}
