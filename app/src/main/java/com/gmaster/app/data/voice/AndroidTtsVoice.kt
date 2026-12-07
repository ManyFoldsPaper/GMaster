package com.gmaster.app.data.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.gmaster.app.domain.coach.CoachVoice
import com.gmaster.app.domain.coach.VoiceStatus
import com.gmaster.app.domain.coach.VoiceTunings
import com.gmaster.app.domain.model.CoachId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local speech through the platform's TextToSpeech service.
 *
 * Offline-first rules:
 * - Only voices that report `isNetworkConnectionRequired == false` are accepted.
 * - English data and language support are checked explicitly; a missing voice becomes a
 *   visible [VoiceStatus.NoOfflineVoice] instead of silent failure or a network call.
 * - A transient audio-focus request lets music/podcasts duck while a coach speaks.
 */
class AndroidTtsVoice(private val context: Context) : CoachVoice {

    private val _status = MutableStateFlow<VoiceStatus>(VoiceStatus.Initializing)
    override val status: StateFlow<VoiceStatus> = _status.asStateFlow()

    private var tts: TextToSpeech? = null
    private var offlineVoice: Voice? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { }

    init {
        tts = TextToSpeech(context.applicationContext) { result ->
            if (result != TextToSpeech.SUCCESS) {
                _status.value = VoiceStatus.Unavailable("The device speech engine did not start.")
                return@TextToSpeech
            }
            configure()
        }
    }

    private fun configure() {
        val engine = tts ?: return
        engine.setAudioAttributes(audioAttributes)

        val locale = Locale.US
        val availability = engine.isLanguageAvailable(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            _status.value = VoiceStatus.NoOfflineVoice(
                "No offline English speech data is installed for this device.",
            )
            return
        }

        // TextToSpeech exposes installed voices from API 21. Only local voices qualify:
        // the app must work in airplane mode and must never send coach lines to a server.
        val englishOffline = engine.voices.orEmpty()
            .filter { voice ->
                val language = voice.locale?.language
                (language == "en" || language == "eng") && !voice.isNetworkConnectionRequired
            }
            .sortedByDescending { qualityRank(it.quality) }

        val chosen = englishOffline.firstOrNull()
        if (chosen == null) {
            _status.value = VoiceStatus.NoOfflineVoice(
                "No offline English voice is installed. Music and the board still work.",
            )
            return
        }

        offlineVoice = chosen
        engine.voice = chosen
        engine.setPitch(1f)
        engine.setSpeechRate(1f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                abandonFocus()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                abandonFocus()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                abandonFocus()
            }
        })

        val engineName = runCatching { engine.defaultEngine }.getOrNull() ?: "System TTS"
        _status.value = VoiceStatus.Ready(engineName, chosen.name)
    }

    override fun speak(
        coach: CoachId,
        text: String,
        rateMultiplier: Float,
        volume: Float,
        interrupt: Boolean,
    ) {
        val engine = tts ?: return
        if (_status.value !is VoiceStatus.Ready) return
        val line = text.trim()
        if (line.isEmpty()) return

        val tuning = VoiceTunings.of(coach, rateMultiplier, volume)
        engine.setPitch(tuning.pitch)
        engine.setSpeechRate(tuning.rate)

        // Duck other audio for the duration of the coach line. If focus is refused we
        // still speak: coach feedback is part of gameplay, not background media.
        requestFocus()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, tuning.volume)
        }
        val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val result = engine.speak(line, mode, params, "coach-${UUID.randomUUID()}")
        if (result != TextToSpeech.SUCCESS) abandonFocus()
    }

    override fun stop() {
        tts?.stop()
        abandonFocus()
    }

    override fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        abandonFocus()
        _status.value = VoiceStatus.Unavailable("Voice was shut down.")
    }

    private fun requestFocus() {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = audioFocusRequest ?: AudioFocusRequest.Builder(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { audioFocusRequest = it }
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
        }
    }

    private fun abandonFocus() {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusListener)
        }
    }

    private fun qualityRank(quality: Int): Int = when (quality) {
        Voice.QUALITY_VERY_HIGH -> 5
        Voice.QUALITY_HIGH -> 4
        Voice.QUALITY_NORMAL -> 3
        Voice.QUALITY_LOW -> 2
        Voice.QUALITY_VERY_LOW -> 1
        else -> 0
    }
}
