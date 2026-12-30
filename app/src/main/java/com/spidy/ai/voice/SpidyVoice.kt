package com.spidy.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.spidy.ai.data.VoicePrefs
import java.util.Locale

class SpidyVoice(context: Context, private val prefs: VoicePrefs,
    private val requireWake: Boolean = true
) {

    interface Listener {
        fun onListening()
        fun onResult(text: String)
        fun onSpeakingStart()
        fun onSpeakingDone()
        fun onError(message: String)
    }

    var listener: Listener? = null

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var ttsReady = false
    private var continuous = false
    private var recognizer: SpeechRecognizer? = null

    private val tts: TextToSpeech = TextToSpeech(appContext) { status ->
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) applyTtsSettings()
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                post { listener?.onSpeakingStart() }
            }

            override fun onDone(utteranceId: String?) {
                post { listener?.onSpeakingDone() }
            }

            override fun onError(utteranceId: String?) {
                post { listener?.onSpeakingDone() }
            }
        })
    }

    private fun post(block: () -> Unit) {
        main.post { block() }
    }

    fun applyTtsSettings() {
        val locale = if (prefs.language == "hi-IN") Locale("hi", "IN") else Locale("en", "IN")
        if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
            tts.setLanguage(Locale.ENGLISH)
        }
        tts.setSpeechRate(prefs.speechRate)
        tts.setPitch(prefs.pitch)
    }

    fun speak(text: String) {
        if (!ttsReady) {
            post { listener?.onError("Voice engine abhi ready nahi hai") }
            return
        }
        applyTtsSettings()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "spidy_${System.nanoTime()}")
    }

    fun stopSpeaking() {
        tts.stop()
    }

    fun startListening(continuousMode: Boolean) {
        continuous = continuousMode
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            post { listener?.onError("Is phone mein speech recognition available nahi hai") }
            return
        }
        val sr = recognizer ?: createRecognizer().also { recognizer = it }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        sr.startListening(intent)
    }

    fun stopListening() {
        continuous = false
        recognizer?.stopListening()
    }

    fun release() {
        continuous = false
        recognizer?.destroy()
        recognizer = null
        tts.stop()
        tts.shutdown()
    }

    private fun createRecognizer(): SpeechRecognizer {
        val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                post { listener?.onListening() }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                val retry = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (continuous && retry) {
                    restartSoon()
                } else {
                    continuous = false
                    post { listener?.onError(errorText(error)) }
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                handleText(text)
            }
        })
        return sr
    }

    private fun handleText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) {
            if (continuous) restartSoon() else post { listener?.onError("Kuch sunai nahi diya") }
            return
        }
        if (requireWake && prefs.wakeWordMode) {
            val lower = text.lowercase(Locale.ROOT)
            val match = listOf("spidy", "spidey", "speedy", "स्पाइडी", "स्पाईडी", "स्पाइडर", "स्पीडी")
                .firstNotNullOfOrNull { word ->
                    val at = lower.indexOf(word)
                    if (at >= 0) at to word.length else null
                }
            if (match == null) {
                if (continuous) restartSoon()
                return
            }
            val command = text
                .substring(match.first + match.second)
                .trim(' ', ',', '.', '!', '?')
            if (command.isEmpty()) {
                if (continuous) restartSoon()
                return
            }
            post { listener?.onResult(command) }
        } else {
            post { listener?.onResult(text) }
        }
    }

    private fun restartSoon() {
        main.postDelayed({ if (continuous) startListening(true) }, 400)
    }

    private fun errorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Samajh nahi aaya, dobara bolo"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Kuch bola hi nahi"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network issue, internet check karo"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission nahi hai"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy hai, thodi der baad try karo"
        else -> "Voice error ($error)"
    }
}
