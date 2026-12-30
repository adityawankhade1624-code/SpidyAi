package com.spidy.ai.voice

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.util.Base64
import com.spidy.ai.data.SecureStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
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
    private var awaitingCommand = false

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
    private var player: MediaPlayer? = null
    @Volatile private var speakId = 0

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

    // Gemini ki human awaaz; kuch bhi fail ho to phone wali awaaz
    fun speak(text: String) {
        stopSpeaking()
        val id = speakId
        val key = SecureStore(appContext).apiKey
        if (key.isBlank()) {
            speakWithPhone(text)
            return
        }
        Thread {
            val file = runCatching { fetchSpeech(key, text) }.getOrNull()
            post {
                if (id != speakId) file?.delete()
                else if (file == null) speakWithPhone(text)
                else play(file, text, id)
            }
        }.start()
    }

    private fun fetchSpeech(key: String, text: String): File {
        val conn = URL(TTS_URL).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8_000
            conn.readTimeout = 20_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("x-goog-api-key", key)

            val part = JSONObject()
                .put("text", text)
                .put("speech_metadata", JSONObject().put("style", STYLE))
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(part))))
                .put("generationConfig", JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", JSONObject()
                        .put("voiceConfig", JSONObject().put("voice", VOICE))))
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            check(conn.responseCode in 200..299) { "TTS HTTP ${conn.responseCode}" }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val data = JSONObject(raw)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                .getJSONObject("inlineData").getString("data")
            val file = File.createTempFile("spidy", ".wav", appContext.cacheDir)
            file.writeBytes(Base64.decode(data, Base64.DEFAULT))
            return file
        } finally {
            conn.disconnect()
        }
    }

    private fun play(file: File, text: String, id: Int) {
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                file.delete()
                if (id == speakId) {
                    releasePlayer()
                    listener?.onSpeakingDone()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                file.delete()
                if (id == speakId) {
                    releasePlayer()
                    speakWithPhone(text)
                }
                true
            }
            mp.prepare()
            mp.start()
            listener?.onSpeakingStart()
        } catch (e: Exception) {
            file.delete()
            releasePlayer()
            speakWithPhone(text)
        }
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    private fun speakWithPhone(text: String) {
        if (!ttsReady) {
            post { listener?.onError("Voice engine abhi ready nahi hai") }
            return
        }
        applyTtsSettings()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "spidy_${System.nanoTime()}")
    }

    fun stopSpeaking() {
        speakId++
        releasePlayer()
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
        stopSpeaking()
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
        if (awaitingCommand) { awaitingCommand = false; if (text.isNotEmpty()) { post { listener?.onResult(text) }; return } }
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
                awaitingCommand = true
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

    private companion object {
        const val TTS_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-lite-tts:generateContent"
        const val VOICE = "Puck"
        const val STYLE = "young teenage boy superhero, light high voice, very fast, excited, witty and friendly, casual Hindi"
    }
}
