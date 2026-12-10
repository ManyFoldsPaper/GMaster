package com.gmaster.app.data.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.gmaster.app.domain.coach.CoachVoice
import com.gmaster.app.domain.coach.VoiceStatus
import com.gmaster.app.domain.coach.VoiceTunings
import com.gmaster.app.domain.model.CoachId
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Five distinct coach voices from one bundled, fully offline neural speech model.
 *
 * This replaces the device TextToSpeech engine. Android TTS gave every coach the same
 * system voice; pitch changes alone could not carry five different personalities. The
 * app now ships a compact multi-speaker VITS model (LibriTTS-R, int8, ~22 MB) through
 * sherpa-onnx, and each coach maps to a different speaker plus the existing pitch and
 * pace profile.
 *
 * Nothing leaves the device and no network permission is used.
 */
class NeuralCoachVoice(private val context: Context) : CoachVoice {

    private val _status = MutableStateFlow<VoiceStatus>(VoiceStatus.Initializing)
    override val status: StateFlow<VoiceStatus> = _status.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val generation = AtomicInteger(0)

    @Volatile
    private var engine: OfflineTts? = null
    private var loadJob: Job? = null
    private var speakJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private data class SpeakerVoice(
        val sid: Int,
        val description: String,
    )

    private data class PendingLine(
        val coach: CoachId,
        val text: String,
        val rateMultiplier: Float,
        val volume: Float,
        val interrupt: Boolean,
    )

    private var pending: PendingLine? = null

    private val speakers: Map<CoachId, SpeakerVoice> = mapOf(
        // Chosen by measured pitch and pace from the 904 available speakers.
        CoachId.TABEEN to SpeakerVoice(20, "bright, quick female"),
        CoachId.MATTHEW to SpeakerVoice(380, "low, steady male"),
        CoachId.MANYFOLDS to SpeakerVoice(200, "clear, direct male"),
        CoachId.RADIT to SpeakerVoice(620, "light, fast male"),
        CoachId.IRA to SpeakerVoice(240, "low, measured female"),
    )

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { }

    init {
        initialize()
    }

    private fun initialize() {
        loadJob?.cancel()
        _status.value = VoiceStatus.Initializing
        loadJob = scope.launch {
            val result = runCatching {
                val dataDir = ensureEspeakData()
                val config = OfflineTtsConfig(
                    model = OfflineTtsModelConfig(
                        vits = OfflineTtsVitsModelConfig(
                            model = "$ASSET_DIR/model.onnx",
                            tokens = "$ASSET_DIR/tokens.txt",
                            dataDir = dataDir,
                            noiseScale = 0.333f,
                            noiseScaleW = 0.333f,
                            lengthScale = 1.0f,
                        ),
                        numThreads = 2,
                        debug = false,
                        provider = "cpu",
                    ),
                    maxNumSentences = 1,
                )
                OfflineTts(assetManager = context.assets, config = config)
            }
            result.onSuccess { tts ->
                engine = tts
                val count = runCatching { tts.numSpeakers() }.getOrDefault(0)
                Log.i(TAG, "Neural voice ready: $count speakers")
                _status.value = VoiceStatus.Ready(
                    engine = "GMaster Neural Voice",
                    voice = "5 coach characters",
                )
                pending?.let { queued ->
                    pending = null
                    speak(
                        queued.coach,
                        queued.text,
                        queued.rateMultiplier,
                        queued.volume,
                        queued.interrupt,
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "Neural voice failed to start", error)
                _status.value = VoiceStatus.Unavailable(
                    "The bundled coach voices could not start on this device. " +
                        "Everything else in GMaster still works.",
                )
            }
        }
    }

    /**
     * sherpa-onnx reads model.onnx and tokens.txt directly from the APK, but espeak-ng
     * needs a real directory on disk for its phoneme tables. Extract the bundled English
     * data once (and again whenever [ESPEAK_DATA_VERSION] changes) into private storage.
     */
    private fun ensureEspeakData(): String {
        val root = File(context.filesDir, ESPEAK_DIR)
        val marker = File(context.filesDir, "$ESPEAK_DIR.version")
        if (root.isDirectory && marker.isFile && marker.readText() == ESPEAK_DATA_VERSION) {
            return root.absolutePath
        }
        root.deleteRecursively()
        marker.delete()
        copyAssetTree("$ASSET_DIR/$ESPEAK_DIR", root)
        marker.writeText(ESPEAK_DATA_VERSION)
        Log.i(TAG, "Extracted espeak-ng data to ${root.absolutePath}")
        return root.absolutePath
    }

    private fun copyAssetTree(assetPath: String, destination: File) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            runCatching {
                context.assets.open(assetPath).use { input ->
                    destination.parentFile?.mkdirs()
                    FileOutputStream(destination).use { output -> input.copyTo(output) }
                }
            }.onFailure {
                // An empty asset directory has no bytes to copy.
                destination.mkdirs()
            }
            return
        }
        destination.mkdirs()
        for (child in children) {
            copyAssetTree("$assetPath/$child", File(destination, child))
        }
    }

    override fun refresh() {
        stop()
        generation.incrementAndGet()
        speakJob?.cancel()
        speakJob = null
        pending = null
        engine?.let { runCatching { it.release() } }
        engine = null
        initialize()
    }

    override fun speak(
        coach: CoachId,
        text: String,
        rateMultiplier: Float,
        volume: Float,
        interrupt: Boolean,
    ) {
        val line = text.trim()
        if (line.isEmpty()) return
        if (_status.value is VoiceStatus.Initializing) {
            pending = PendingLine(coach, line, rateMultiplier, volume, interrupt)
            return
        }
        if (_status.value !is VoiceStatus.Ready) return

        val tts = engine ?: return
        val myGeneration = generation.incrementAndGet()
        speakJob?.cancel()
        stopPlayback()

        val speaker = speakers.getValue(coach)
        val tuning = VoiceTunings.of(coach, rateMultiplier, volume)
        speakJob = scope.launch {
            val started = System.currentTimeMillis()
            val audio = runCatching {
                tts.generate(line, sid = speaker.sid, speed = tuning.rate)
            }.getOrElse { error ->
                Log.e(TAG, "Speech generation failed", error)
                return@launch
            }
            if (myGeneration != generation.get()) return@launch
            Log.i(
                TAG,
                "Generated ${audio.samples.size} samples at ${audio.sampleRate} Hz " +
                    "for ${coach.name} (sid=${speaker.sid}) in " +
                    "${System.currentTimeMillis() - started} ms",
            )
            play(audio.samples, audio.sampleRate, tuning.pitch, tuning.volume, myGeneration)
        }
    }

    private suspend fun play(
        samples: FloatArray,
        sampleRate: Int,
        pitch: Float,
        volume: Float,
        myGeneration: Int,
    ) {
        if (samples.isEmpty() || sampleRate <= 0) return
        val pcm = ShortArray(samples.size) { index ->
            (samples[index].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).let { if (it > 0) it else pcm.size * 2 }
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(max(minBuffer, pcm.size * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrElse { error ->
            Log.e(TAG, "Could not create audio track", error)
            return
        }

        activeTrack = track
        requestFocus()
        try {
            track.setVolume(volume.coerceIn(0f, 1f))
            track.play()
            runCatching {
                track.playbackParams = PlaybackParams()
                    .setSpeed(1f)
                    .setPitch(pitch.coerceIn(0.5f, 2f))
            }

            var offset = 0
            while (offset < pcm.size && activeTrack === track && myGeneration == generation.get()) {
                val written = track.write(pcm, offset, minOf(4096, pcm.size - offset))
                if (written <= 0) break
                offset += written
            }

            // Let the buffered tail finish instead of cutting the sentence off.
            val deadline = System.currentTimeMillis() + 15_000
            while (activeTrack === track &&
                myGeneration == generation.get() &&
                track.playbackHeadPosition < pcm.size &&
                System.currentTimeMillis() < deadline
            ) {
                delay(20)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Playback stopped", error)
        } finally {
            if (activeTrack === track) activeTrack = null
            runCatching { track.stop() }
            runCatching { track.release() }
            abandonFocus()
        }
    }

    override fun stop() {
        generation.incrementAndGet()
        stopPlayback()
    }

    private fun stopPlayback() {
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.release() }
        }
        abandonFocus()
    }

    override fun shutdown() {
        stop()
        speakJob?.cancel()
        loadJob?.cancel()
        engine?.let { runCatching { it.release() } }
        engine = null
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
            runCatching { manager.requestAudioFocus(request) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun abandonFocus() {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { runCatching { manager.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(focusListener) }
        }
    }

    private companion object {
        const val TAG = "NeuralCoachVoice"
        const val ASSET_DIR = "coach_tts"
        const val ESPEAK_DIR = "espeak-ng-data"
        const val ESPEAK_DATA_VERSION = "1"
    }
}
