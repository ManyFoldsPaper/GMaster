package com.gmaster.app.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import com.gmaster.app.R

/** Short, offline sound effects. All samples are generated PCM assets in res/raw. */
enum class SoundCue {
    TAP,
    MOVE,
    CAPTURE,
    CHECK,
    SUCCESS,
    ERROR,
    TICK,
    START,
}

val LocalSoundEffects = staticCompositionLocalOf<SoundEffects?> { null }

/**
 * A tiny SoundPool wrapper. Board and UI sounds are deliberately short and quiet so
 * they add feedback without becoming background noise. The app owns one instance.
 */
class SoundEffects(context: Context) {

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var volume: Float = 0.8f

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val samples = mutableMapOf<SoundCue, Int>()
    private val loaded = mutableSetOf<Int>()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loaded += sampleId
        }
        load(context)
    }

    private fun load(context: Context) {
        samples[SoundCue.TAP] = pool.load(context, R.raw.sfx_tap, 1)
        samples[SoundCue.MOVE] = pool.load(context, R.raw.sfx_move, 1)
        samples[SoundCue.CAPTURE] = pool.load(context, R.raw.sfx_capture, 1)
        samples[SoundCue.CHECK] = pool.load(context, R.raw.sfx_check, 1)
        samples[SoundCue.SUCCESS] = pool.load(context, R.raw.sfx_success, 1)
        samples[SoundCue.ERROR] = pool.load(context, R.raw.sfx_error, 1)
        samples[SoundCue.TICK] = pool.load(context, R.raw.sfx_tick, 1)
        samples[SoundCue.START] = pool.load(context, R.raw.sfx_start, 1)
    }

    fun play(cue: SoundCue) {
        if (!enabled || volume <= 0f) return
        val id = samples[cue] ?: return
        if (id !in loaded) return
        val left = volume.coerceIn(0f, 1f)
        pool.play(id, left, left, 1, 0, 1f)
    }

    fun release() {
        pool.release()
    }
}
