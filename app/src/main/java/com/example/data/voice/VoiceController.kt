package com.example.data.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "NexisVoiceController"

enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

data class VoiceUiState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val partialTranscript: String = "",
    val lastUserPrompt: String = "",
    val spokenResponse: String = "",
    val amplitude: Float = 0f, // Normalized 0f..1f
    val errorMessage: String? = null,
    val speechAvailable: Boolean = true,
    val ttsReady: Boolean = false,
)

class VoiceController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsInitialized = false
    private var ttsInitializing = false
    private var onSpeakDoneCallback: (() -> Unit)? = null
    private var pendingSpeakRequest: (() -> Unit)? = null
    private var activePartialRescueRunnable: Runnable? = null
    private var activeDeliverPartial: (() -> Unit)? = null

    private val _state = MutableStateFlow(
        VoiceUiState(
            speechAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        if (ttsInitializing) return
        ttsInitializing = true
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    ttsInitializing = false
                    val ready = status == TextToSpeech.SUCCESS
                    ttsInitialized = ready
                    if (ready) {
                        val tts = textToSpeech
                        if (tts != null) {
                            try {
                                tts.setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                            } catch (_: Exception) {
                            }
                            selectWarmNaturalVoice(tts)
                        }
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.post {
                                    _state.value = _state.value.copy(
                                        phase = VoicePhase.SPEAKING,
                                        errorMessage = null,
                                    )
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                mainHandler.post {
                                    if (_state.value.phase == VoicePhase.SPEAKING) {
                                        _state.value = _state.value.copy(
                                            phase = VoicePhase.IDLE,
                                            amplitude = 0f,
                                        )
                                    }
                                    val cb = onSpeakDoneCallback
                                    onSpeakDoneCallback = null
                                    cb?.invoke()
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                handleTtsUtteranceError()
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                handleTtsUtteranceError()
                            }
                        })
                    }
                    _state.value = _state.value.copy(ttsReady = ready)
                    val pending = pendingSpeakRequest
                    pendingSpeakRequest = null
                    if (pending != null) {
                        if (ready) {
                            pending.invoke()
                        } else {
                            val cb = onSpeakDoneCallback
                            onSpeakDoneCallback = null
                            _state.value = _state.value.copy(
                                phase = VoicePhase.IDLE,
                                amplitude = 0f,
                                errorMessage = "Voice output isn't ready on this phone. Check Text-to-Speech settings.",
                            )
                            cb?.invoke()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            ttsInitializing = false
            pendingSpeakRequest = null
            Log.w(TAG, "TextToSpeech initialization unavailable", e)
        }
    }

    private fun handleTtsUtteranceError() {
        mainHandler.post {
            if (_state.value.phase == VoicePhase.SPEAKING) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.IDLE,
                    amplitude = 0f,
                )
            }
            val cb = onSpeakDoneCallback
            onSpeakDoneCallback = null
            cb?.invoke()
        }
    }

    fun startListening(
        preferOffline: Boolean = false,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        startListeningInternal(
            preferOffline = preferOffline,
            allowOnlineFallback = preferOffline,
            onFinalResult = onFinalResult,
            onError = onError,
        )
    }

    private fun startListeningInternal(
        preferOffline: Boolean,
        allowOnlineFallback: Boolean,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        mainHandler.post {
            stopSpeakingInternal()
            val hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicPermission) {
                val msg = "Microphone permission is required for Voice Mode."
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    errorMessage = msg,
                )
                onError(msg)
                return@post
            }
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            _state.value = _state.value.copy(speechAvailable = available)
            if (!available) {
                val msg = "Speech recognition isn't available on this phone. Make sure Google or Samsung Speech Services is enabled."
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    speechAvailable = false,
                    errorMessage = msg,
                )
                onError(msg)
                return@post
            }

            try {
                destroyRecognizer()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                speechRecognizer = recognizer
                var latestPartial = ""
                var resultDelivered = false

                fun deliverResult(text: String) {
                    if (resultDelivered || text.isBlank()) return
                    resultDelivered = true
                    activePartialRescueRunnable?.let { mainHandler.removeCallbacks(it) }
                    activePartialRescueRunnable = null
                    activeDeliverPartial = null
                    _state.value = _state.value.copy(
                        partialTranscript = text,
                        lastUserPrompt = text,
                        amplitude = 0f,
                        errorMessage = null,
                    )
                    onFinalResult(text)
                }

                activeDeliverPartial = {
                    val text = latestPartial.trim()
                    if (text.isNotBlank()) {
                        deliverResult(text)
                    }
                }

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            phase = VoicePhase.LISTENING,
                            partialTranscript = "",
                            errorMessage = null,
                            amplitude = 0.14f,
                        )
                    }

                    override fun onBeginningOfSpeech() {
                        _state.value = _state.value.copy(
                            phase = VoicePhase.LISTENING,
                            errorMessage = null,
                            amplitude = 0.25f,
                        )
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 11f).coerceIn(0.05f, 1f)
                        _state.value = _state.value.copy(amplitude = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(amplitude = 0.12f)
                    }

                    override fun onError(error: Int) {
                        if (resultDelivered) return
                        // Rescue already-heard partial words on timeout or no-match!
                        if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                            latestPartial.isNotBlank()
                        ) {
                            deliverResult(latestPartial.trim())
                            return
                        }
                        // If offline recognition failed (common on phones without offline packs), seamlessly retry online!
                        if (allowOnlineFallback && (
                                error == SpeechRecognizer.ERROR_NO_MATCH ||
                                    error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                                    error == SpeechRecognizer.ERROR_CLIENT ||
                                    error == SpeechRecognizer.ERROR_NETWORK ||
                                    error == SpeechRecognizer.ERROR_SERVER
                                )
                        ) {
                            Log.d(TAG, "Offline speech failed (code=$error); retrying online")
                            startListeningInternal(
                                preferOffline = false,
                                allowOnlineFallback = false,
                                onFinalResult = onFinalResult,
                                onError = onError,
                            )
                            return
                        }
                        val message = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Speak clearly or tap the mic to try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening paused after silence. Tap the mic when you're ready."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Speech recognition needs internet on this phone. Check your connection."
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue. Check if another app is using the mic."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice engine is busy. Wait a second and tap again."
                            else -> "Couldn't process audio (code $error). Try again."
                        }
                        _state.value = _state.value.copy(
                            phase = VoicePhase.IDLE,
                            amplitude = 0f,
                            errorMessage = message,
                        )
                        onError(message)
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty().ifBlank { latestPartial.trim() }
                        if (text.isNotEmpty()) {
                            deliverResult(text)
                        } else {
                            _state.value = _state.value.copy(
                                phase = VoicePhase.IDLE,
                                amplitude = 0f,
                                errorMessage = "No speech detected. Tap the mic and speak.",
                            )
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            latestPartial = partial
                            _state.value = _state.value.copy(
                                partialTranscript = partial,
                                errorMessage = null,
                            )
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val langTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                    if (preferOffline) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                recognizer.startListening(intent)
                _state.value = _state.value.copy(
                    phase = VoicePhase.LISTENING,
                    partialTranscript = "",
                    errorMessage = null,
                    amplitude = 0.12f,
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                val msg = e.localizedMessage ?: "Unable to start microphone."
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    errorMessage = msg,
                )
                onError(msg)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            val deliver = activeDeliverPartial
            if (deliver != null) {
                val rescue = Runnable { deliver() }
                activePartialRescueRunnable?.let { mainHandler.removeCallbacks(it) }
                activePartialRescueRunnable = rescue
                mainHandler.postDelayed(rescue, 650L)
            }
            if (_state.value.phase == VoicePhase.LISTENING) {
                _state.value = _state.value.copy(phase = VoicePhase.IDLE, amplitude = 0f)
            }
        }
    }

    fun setThinking(userPrompt: String) {
        _state.value = _state.value.copy(
            phase = VoicePhase.THINKING,
            lastUserPrompt = userPrompt,
            partialTranscript = "",
            spokenResponse = "",
            amplitude = 0.25f,
            errorMessage = null,
        )
    }

    fun updateStreamingResponse(text: String) {
        _state.value = _state.value.copy(spokenResponse = text)
    }

    fun setError(message: String) {
        _state.value = _state.value.copy(
            phase = VoicePhase.ERROR,
            amplitude = 0f,
            errorMessage = message,
        )
    }

    fun setIdleWithResponse(text: String) {
        _state.value = _state.value.copy(
            phase = VoicePhase.IDLE,
            spokenResponse = text,
            amplitude = 0f,
        )
    }

    private fun selectWarmNaturalVoice(tts: TextToSpeech) {
        try {
            val defaultLocale = Locale.getDefault()
            val targetLang = if (defaultLocale.language == "en") defaultLocale else Locale.US
            val voices = tts.voices
            if (voices.isNullOrEmpty()) {
                tts.language = targetLang
                return
            }
            // Score available voices to pick the warmest, highest-quality installed voice on device.
            // Prefer offline/installed voices so Samsung/Android never fails silently waiting on network TTS.
            val best = voices
                .filter { v ->
                    v.locale.language.equals(targetLang.language, ignoreCase = true) &&
                        !v.isNetworkConnectionRequired &&
                        !v.features.orEmpty().contains("notInstalled")
                }
                .maxByOrNull { v ->
                    var score = 0
                    val name = v.name.lowercase()
                    if (v.locale.country.equals("US", ignoreCase = true)) score += 20
                    if (v.locale.country.equals("GB", ignoreCase = true)) score += 16
                    if (v.quality >= android.speech.tts.Voice.QUALITY_VERY_HIGH) score += 80
                    else if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 50
                    if ("neural" in name || "wavenet" in name || "studio" in name || "natural" in name || "journey" in name || "chirp" in name) score += 60
                    if ("enhanced" in name || "premium" in name || "hd" in name) score += 35
                    if ("tpf" in name || "sfg" in name || "iob" in name || "iom" in name || "tpd" in name || "iol" in name || "warm" in name || "calm" in name || "female" in name) score += 18
                    if ("espeak" in name || "compact" in name) score -= 80
                    score
                }
            if (best != null) {
                val res = tts.setVoice(best)
                if (res == TextToSpeech.ERROR) {
                    tts.language = targetLang
                } else {
                    Log.d(TAG, "Selected installed voice: ${best.name} (quality=${best.quality})")
                }
            } else {
                tts.language = targetLang
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not pick natural voice; falling back to default locale", e)
            try {
                tts.language = Locale.getDefault()
            } catch (_: Exception) {
            }
        }
    }

    fun speak(
        text: String,
        rate: Float = 1.0f,
        pitch: Float = 0.96f,
        onDone: (() -> Unit)? = null,
    ) {
        mainHandler.post {
            // Stop active speech recognition so the mic doesn't hear Mii AI's own voice.
            destroyRecognizer()
            onSpeakDoneCallback = onDone
            val clean = stripMarkdownForSpeech(text)
            if (clean.isBlank()) {
                _state.value = _state.value.copy(phase = VoicePhase.IDLE, amplitude = 0f)
                onSpeakDoneCallback = null
                onDone?.invoke()
                return@post
            }
            _state.value = _state.value.copy(
                spokenResponse = text,
                errorMessage = null,
            )
            if (!ttsInitialized || textToSpeech == null) {
                pendingSpeakRequest = {
                    speak(text = text, rate = rate, pitch = pitch, onDone = onDone)
                }
                initTts()
                return@post
            }
            try {
                val tts = textToSpeech ?: run {
                    onSpeakDoneCallback = null
                    onDone?.invoke()
                    return@post
                }
                tts.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
                tts.setPitch(pitch.coerceIn(0.7f, 1.4f))
                val utteranceId = UUID.randomUUID().toString()
                _state.value = _state.value.copy(phase = VoicePhase.SPEAKING)
                val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtLeast(1000)
                val truncated = if (clean.length > maxLen) clean.take(maxLen - 3) + "..." else clean
                var result = tts.speak(truncated, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (result == TextToSpeech.ERROR) {
                    // Fallback to system default locale voice and retry once.
                    tts.language = Locale.getDefault()
                    result = tts.speak(truncated, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
                }
                if (result == TextToSpeech.ERROR) {
                    Log.w(TAG, "TTS speak returned ERROR after fallback")
                    _state.value = _state.value.copy(
                        phase = VoicePhase.IDLE,
                        amplitude = 0f,
                        errorMessage = "Couldn't play voice audio. Check your media volume or Text-to-Speech engine.",
                    )
                    onSpeakDoneCallback = null
                    onDone?.invoke()
                }
            } catch (e: Exception) {
                Log.w(TAG, "TTS speak failed", e)
                _state.value = _state.value.copy(phase = VoicePhase.IDLE, amplitude = 0f)
                onSpeakDoneCallback = null
                onDone?.invoke()
            }
        }
    }

    private fun stopSpeakingInternal() {
        pendingSpeakRequest = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
    }

    fun stopAll() {
        mainHandler.post {
            pendingSpeakRequest = null
            onSpeakDoneCallback = null
            stopSpeakingInternal()
            destroyRecognizer()
            _state.value = _state.value.copy(
                phase = VoicePhase.IDLE,
                amplitude = 0f,
                partialTranscript = "",
            )
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(
            errorMessage = null,
            phase = if (_state.value.phase == VoicePhase.ERROR) VoicePhase.IDLE else _state.value.phase,
        )
    }

    private fun destroyRecognizer() {
        activePartialRescueRunnable?.let { mainHandler.removeCallbacks(it) }
        activePartialRescueRunnable = null
        activeDeliverPartial = null
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        mainHandler.post {
            stopSpeakingInternal()
            destroyRecognizer()
            try {
                textToSpeech?.shutdown()
            } catch (_: Exception) {
            }
            textToSpeech = null
            ttsInitialized = false
        }
    }

    private fun stripMarkdownForSpeech(raw: String): String =
        SpeechTextSanitizer.cleanForSpeech(raw)
}
