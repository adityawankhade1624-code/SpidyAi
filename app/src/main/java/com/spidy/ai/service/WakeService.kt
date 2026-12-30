package com.spidy.ai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.spidy.ai.data.GeminiClient
import com.spidy.ai.data.SecureStore
import com.spidy.ai.data.VoicePrefs
import com.spidy.ai.voice.SpidyVoice
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

class WakeService : Service(), RecognitionListener {

    private val scope = MainScope()
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var wake: SpeechService? = null
    private var voice: SpidyVoice? = null
    private var waitingForCommand = false
    private var destroyed = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        running = true
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }
        setupVoice()
        StorageService.unpack(this, "model-en-us", "model",
            { loaded: Model ->
                if (destroyed) {
                    loaded.close()
                } else {
                    model = loaded
                    listenForWake()
                }
            },
            { _ -> stopSelf() })
        return START_NOT_STICKY
    }

    private fun setupVoice() {
        val v = SpidyVoice(this, VoicePrefs(this), requireWake = false)
        val store = SecureStore(this)
        v.listener = object : SpidyVoice.Listener {
            override fun onListening() {}
            override fun onSpeakingStart() {}
            override fun onResult(text: String) {
                scope.launch {
                    val reply = GeminiClient.ask(store.apiKey, store.model, text)
                        .getOrDefault("Abhi jawab nahi mil raha, thodi der baad try karo")
                    v.speak(reply)
                }
            }
            override fun onSpeakingDone() {
                if (waitingForCommand) {
                    waitingForCommand = false
                    v.startListening(continuousMode = false)
                } else {
                    listenForWake()
                }
            }
            override fun onError(message: String) = listenForWake()
        }
        voice = v
    }

    private fun listenForWake() {
        val m = model ?: return
        if (destroyed || wake != null) return
        try {
            val r = Recognizer(m, 16000f, GRAMMAR)
            recognizer = r
            wake = SpeechService(r, 16000f).also { it.startListening(this) }
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun stopWake() {
        wake?.stop()
        wake?.shutdown()
        wake = null
        recognizer?.close()
        recognizer = null
    }

    override fun onResult(hypothesis: String) {
        if (wake == null || PHRASES.none { hypothesis.contains(it) }) return
        stopWake()
        waitingForCommand = true
        waitingForCommand = true
        voice?.speak("Haan Addie, bolo")
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (waitingForCommand) {
                waitingForCommand = false
                v.startListening(continuousMode = false)
            }
        }, 2500)
    }

    override fun onPartialResult(hypothesis: String) {}
    override fun onFinalResult(hypothesis: String) {}
    override fun onTimeout() {}
    override fun onError(exception: Exception) = stopSelf()

    private fun buildNotification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "SPIDY wake word", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, WakeService::class.java).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("SPIDY sun raha hai")
            .setContentText("Bolo: Hey Spidy")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Band karo", stop).build())
            .build()
    }

    override fun onDestroy() {
        destroyed = true
        running = false
        scope.cancel()
        stopWake()
        voice?.release()
        model?.close()
        super.onDestroy()
    }

    companion object {
        const val START = "com.spidy.ai.START"
        const val STOP = "com.spidy.ai.STOP"
        private const val CHANNEL = "spidy_wake"
        private val PHRASES = listOf("hey spider", "hey speedy")
        private const val GRAMMAR = "[\"hey spider\", \"hey speedy\", \"[unk]\"]"
        var running = false
            private set
    }
}
