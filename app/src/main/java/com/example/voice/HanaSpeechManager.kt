package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.domain.HanaLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "HanaSpeechManager"

data class VoiceOption(
    val id: String,
    val label: String,
    val localeTag: String,
    val isNetwork: Boolean
)

class HanaSpeechManager(
    private val context: Context,
    private val onTranscriptReady: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit,
    private val onSpeechError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                    onSpeakingStateChanged(true)
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    _audioLevel.value = 0f
                    onSpeakingStateChanged(false)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    _audioLevel.value = 0f
                    onSpeakingStateChanged(false)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    _isSpeaking.value = false
                    _audioLevel.value = 0f
                    onSpeakingStateChanged(false)
                }
            })
            loadVoices()
        } else {
            Log.e(TAG, "TextToSpeech initialization failed with status $status")
        }
    }

    private fun loadVoices() {
        val voices = try {
            tts?.voices
                ?.filter { v ->
                    val lang = v.locale.language.lowercase(Locale.ROOT)
                    lang == "en" || lang == "ta"
                }
                ?.sortedWith(
                    compareByDescending<Voice> { isLikelyFemaleVoice(it) }
                        .thenBy { it.locale.toLanguageTag() }
                        .thenBy { it.name }
                )
                ?.take(16)
                ?.map { v ->
                    val genderHint = if (isLikelyFemaleVoice(v)) " · Female" else ""
                    val langLabel = if (v.locale.language == "ta") "தமிழ்" else "EN-${v.locale.country.ifBlank { "US" }}"
                    val cleanName = v.name.substringAfterLast("-").replaceFirstChar { it.uppercase() }
                    VoiceOption(
                        id = v.name,
                        label = "$langLabel ($cleanName)$genderHint",
                        localeTag = v.locale.toLanguageTag(),
                        isNetwork = v.isNetworkConnectionRequired
                    )
                }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        _availableVoices.value = voices
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase(Locale.ROOT)
        return listOf("female", "sfg", "tpd", "iob", "rjs", "tpf", "ena", "tpc", "tam", "samantha", "aria").any { it in n }
    }

    fun speak(
        rawText: String,
        language: HanaLanguage,
        preferredVoiceName: String,
        speechRate: Float,
        speechPitch: Float
    ) {
        if (!ttsReady || rawText.isBlank()) return
        val engine = tts ?: return

        // Clean emojis/markdown symbols for natural spoken delivery
        val speakable = rawText
            .replace(Regex("[*_`#~•]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (speakable.isBlank()) return

        val hasTamil = speakable.any { it in '\u0B80'..'\u0BFF' }
        val targetLocale = when {
            hasTamil || language == HanaLanguage.TAMIL -> Locale.forLanguageTag("ta-IN")
            else -> Locale.forLanguageTag("en-IN")
        }

        val voiceMatch = engine.voices?.firstOrNull { it.name == preferredVoiceName }
            ?: engine.voices?.firstOrNull {
                it.locale.language.equals(targetLocale.language, true) && isLikelyFemaleVoice(it)
            }
            ?: engine.voices?.firstOrNull {
                it.locale.language.equals(targetLocale.language, true)
            }

        if (voiceMatch != null) {
            engine.voice = voiceMatch
        } else {
            val langRes = engine.setLanguage(targetLocale)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }

        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(speechPitch.coerceIn(0.6f, 1.8f))

        val utteranceId = UUID.randomUUID().toString()
        engine.speak(speakable, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
        _audioLevel.value = 0f
        onSpeakingStateChanged(false)
    }

    fun startListening(language: HanaLanguage) {
        // Interrupt TTS if HANA is speaking
        if (_isSpeaking.value) {
            stopSpeaking()
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onSpeechError("Voice recognition service is not available on this device.")
            return
        }

        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _partialTranscript.value = ""
                onListeningStateChanged(true)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _audioLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _audioLevel.value = 0f
                onListeningStateChanged(false)
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _audioLevel.value = 0f
                onListeningStateChanged(false)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Tap mic to try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed for voice input."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network needed for voice recognition."
                    else -> "Voice input paused. Please try again."
                }
                if (error != SpeechRecognizer.ERROR_CLIENT) {
                    onSpeechError(msg)
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _audioLevel.value = 0f
                onListeningStateChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                _partialTranscript.value = ""
                if (transcript.isNotBlank()) {
                    onTranscriptReady(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                _partialTranscript.value = matches?.firstOrNull().orEmpty()
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _isListening.value = false
        _audioLevel.value = 0f
        onListeningStateChanged(false)
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
