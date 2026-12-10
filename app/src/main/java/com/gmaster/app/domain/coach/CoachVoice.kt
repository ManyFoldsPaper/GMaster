package com.gmaster.app.domain.coach

import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.CoachProfiles
import kotlinx.coroutines.flow.StateFlow

/** What the offline speech engine can currently do. */
sealed interface VoiceStatus {
    /** TextToSpeech is still starting up. */
    data object Initializing : VoiceStatus

    /** A local English voice is available. */
    data class Ready(val engine: String, val voice: String) : VoiceStatus

    /**
     * The device has no usable offline English voice. Voice is disabled rather than
     * falling back to a network voice, because the app is offline-first.
     */
    data class NoOfflineVoice(val detail: String) : VoiceStatus

    /** TextToSpeech itself could not start or was shut down. */
    data class Unavailable(val detail: String) : VoiceStatus
}

/** Pitch/rate/volume for one utterance, derived from the coach profile and settings. */
data class VoiceTuning(
    val pitch: Float,
    val rate: Float,
    val volume: Float,
)

object VoiceTunings {
    const val MIN = 0.5f
    const val MAX = 2f

    /**
     * Combines the coach's own voice character with the user's global speed and volume.
     * Values are clamped so no device receives an out-of-range rate or pitch.
     */
    fun of(coach: CoachId, rateMultiplier: Float, volume: Float): VoiceTuning {
        val profile = CoachProfiles.of(coach)
        return VoiceTuning(
            pitch = profile.voicePitch.coerceIn(MIN, MAX),
            rate = (profile.voiceRate * rateMultiplier).coerceIn(MIN, MAX),
            volume = volume.coerceIn(0f, 1f),
        )
    }
}

/**
 * Speaks coach lines through a local engine. Implementations must never block the UI
 * thread and must stay usable when no voice is installed.
 */
interface CoachVoice {
    val status: StateFlow<VoiceStatus>

    /**
     * Speaks [text] as [coach]. [interrupt] cuts off the previous utterance so a newer
     * coach line is never buried behind an old one.
     */
    fun speak(
        coach: CoachId,
        text: String,
        rateMultiplier: Float,
        volume: Float,
        interrupt: Boolean = true,
    )

    fun stop()

    /** Reinitialises the engine after the user installs or changes a voice. */
    fun refresh() = Unit

    fun shutdown()
}

/** No-op voice used when speech is unavailable or switched off. */
class SilentVoice(
    private val reason: String = "Voice is switched off",
) : CoachVoice {
    private val _status = kotlinx.coroutines.flow.MutableStateFlow<VoiceStatus>(
        VoiceStatus.Unavailable(reason),
    )
    override val status: StateFlow<VoiceStatus> = _status

    override fun speak(
        coach: CoachId,
        text: String,
        rateMultiplier: Float,
        volume: Float,
        interrupt: Boolean,
    ) = Unit

    override fun stop() = Unit

    override fun shutdown() = Unit
}
