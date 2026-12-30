package com.spidy.ai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.spidy.ai.apps.AppLauncher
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
    private val main = Handler(Looper.getMainLooper())
    private var model: Model? = null
    private var wake: SpeechService? = null
    private var voice: SpidyVoice? = null
    private var store: SecureStore? = null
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
        val s = SecureStore(this)
        store = s
        val v = SpidyVoice(this, VoicePrefs(this), requireWake = false)
        v.listener = object : SpidyVoice.Listener {
            override fun onListening() {}
            override fun onSpeakingStart() {}
            override fun onResult(text: String) {
                val appReply = AppLauncher.tryHandle(this@WakeService, text)
                if (appReply != null) { voice?.speak(appReply); return }
                scope.launch {
                    val reply = GeminiClient.ask(s.apiKey, s.model, text)
                        .getOrDefault("Abhi jawab nahi mil raha, thodi der baad try karo")
                    voice?.speak(reply)
                }
            }
            override fun onSpeakingDone() {
                if (waitingForCommand) {
                    startCommand()
                } else {
                    listenForWake()
                }
            }
            override fun onError(message: String) {
                waitingForCommand = false
                listenForWake()
            }
        }
        voice = v
    }

    private fun listenForWake() {
        val m = model ?: return
        if (destroyed || wake != null || waitingForCommand) return
        try {
            val r = Recognizer(m, 16000f, GRAMMAR)
            wake = SpeechService(r, 16000f).also { it.startListening(this) }
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun stopWake() {
        wake?.shutdown()
        wake = null
    }

    // Wake word mil gaya: wake listener band karo, "Haan Addie" bolo, phir command suno
    private fun onWakeDetected(hypothesis: String) {
        if (wake == null || waitingForCommand) return
        if (PHRASES.none { hypothesis.contains(it) }) return
        stopWake()
        waitingForCommand = true
        voice?.speak("Haan Addie, bolo")
        // Backup: agar TTS ka onSpeakingDone na aaye to bhi command mic khul jaye
        main.postDelayed({ startCommand() }, 3000)
    }

    private fun startCommand() {
        if (!waitingForCommand) return
        waitingForCommand = false
        voice?.startListening(continuousMode = false)
    }

    override fun onPartialResult(hypothesis: String) {
        onWakeDetected(hypothesis)
    }

    override fun onResult(hypothesis: String) {
        onWakeDetected(hypothesis)
    }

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
        main.removeCallbacksAndMessages(null)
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
