package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.local.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID

data class VoiceEngineState(
    val isRecognizerAvailable: Boolean = false,
    val isTtsReady: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialText: String = "",
    val rmsLevel: Float = 0f,
    val activeLanguage: AssistantLanguage = AssistantLanguage.BENGALI,
    val isSelectedLanguageTtsAvailable: Boolean = true,
    val lastError: String? = null
)

class VoiceController(private val context: Context) {
    private val _state = MutableStateFlow(
        VoiceEngineState(
            isRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var onFinalTranscriptCallback: ((String) -> Unit)? = null
    private var onTtsFileDoneCallback: ((Boolean) -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            val ready = status == TextToSpeech.SUCCESS
            _state.value = _state.value.copy(isTtsReady = ready)
            if (ready) {
                applyLanguage(_state.value.activeLanguage)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                        if (utteranceId?.startsWith("FILE_") == true) {
                            onTtsFileDoneCallback?.invoke(true)
                            onTtsFileDoneCallback = null
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                        if (utteranceId?.startsWith("FILE_") == true) {
                            onTtsFileDoneCallback?.invoke(false)
                            onTtsFileDoneCallback = null
                        }
                    }
                })
            }
        }
    }

    fun applyLanguage(language: AssistantLanguage, speechRate: Float = 1.0f) {
        val locale = Locale.forLanguageTag(language.code)
        val availability = tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        tts?.setSpeechRate(speechRate.coerceIn(0.6f, 1.6f))
        val supported = availability != TextToSpeech.LANG_MISSING_DATA &&
            availability != TextToSpeech.LANG_NOT_SUPPORTED
        _state.value = _state.value.copy(
            activeLanguage = language,
            isSelectedLanguageTtsAvailable = supported
        )
    }

    fun startListening(
        language: AssistantLanguage,
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                lastError = "Android Speech Recognition service is not available on this device. Install Google Speech Services or use Text Chat."
            )
            return
        }

        // Support instant barge-in / interruption while Jarvis is speaking
        stopSpeaking()
        onFinalTranscriptCallback = onResult

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isListening = true,
                        partialText = "",
                        lastError = null
                    )
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech network timeout (download offline language pack in Android Settings for offline voice)"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Speech recognition error ($error)"
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsLevel = 0f,
                        lastError = msg
                    )
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    _state.value = _state.value.copy(
                        isListening = false,
                        partialText = best,
                        rmsLevel = 0f
                    )
                    if (best.isNotEmpty()) {
                        onFinalTranscriptCallback?.invoke(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.value = _state.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.code)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.code)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }

    fun speak(text: String, language: AssistantLanguage, rate: Float = 1.0f) {
        if (!_state.value.isTtsReady || text.isBlank()) return
        applyLanguage(language, rate)
        val cleanText = text.replace("*", "").replace("#", "")
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "JARVIS_${UUID.randomUUID()}")
    }

    fun stopSpeaking() {
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun synthesizeToWav(
        text: String,
        language: AssistantLanguage,
        outputFile: File,
        onComplete: (Boolean) -> Unit
    ) {
        if (!_state.value.isTtsReady || text.isBlank()) {
            onComplete(false)
            return
        }
        applyLanguage(language, 1.0f)
        onTtsFileDoneCallback = onComplete
        val res = tts?.synthesizeToFile(text, null, outputFile, "FILE_${UUID.randomUUID()}")
        if (res != TextToSpeech.SUCCESS) {
            onTtsFileDoneCallback = null
            onComplete(false)
        }
    }

    fun openInstallTtsDataIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun release() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
