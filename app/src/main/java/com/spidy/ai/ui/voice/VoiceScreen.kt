package com.spidy.ai.ui.voice

import android.Manifest
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.spidy.ai.data.GeminiClient
import com.spidy.ai.data.SecureStore
import com.spidy.ai.data.VoicePrefs
import com.spidy.ai.service.WakeService
import com.spidy.ai.voice.SpidyVoice
import kotlinx.coroutines.launch

@Composable
fun VoiceScreen(store: SecureStore, prefs: VoicePrefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = remember { SpidyVoice(context, prefs) }

    var status by remember { mutableStateOf("Mic dabao aur bolo") }
    var lastUser by remember { mutableStateOf("") }
    var lastReply by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var wakeMode by remember { mutableStateOf(prefs.wakeWordMode) }

    fun startMic() {
        listening = true
        status = "Sun raha hoon..."
        voice.startListening(continuousMode = wakeMode)
    }

    fun ask(text: String) {
        lastUser = text
        status = "SPIDY soch raha hai..."
        scope.launch {
            val result = GeminiClient.ask(store.apiKey, store.model, text)
            result
                .onSuccess { reply ->
                    lastReply = reply
                    status = "SPIDY bol raha hai..."
                    voice.speak(reply)
                }
                .onFailure { error ->
                    lastReply = "Error: ${error.message}"
                    status = "Jawab nahi aaya"
                    if (wakeMode) startMic()
                }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startMic()
        } else {
            listening = false
            status = "Mic permission chahiye"
        }
    }

    fun onMicClick() {
        if (listening) {
            voice.stopListening()
            listening = false
            status = "Ruk gaya"
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startMic()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        voice.listener = object : SpidyVoice.Listener {
            override fun onListening() {
                status = "Sun raha hoon..."
            }

            override fun onResult(text: String) {
                listening = false
                voice.stopListening()
                ask(text)
            }

            override fun onSpeakingStart() {
                voice.stopListening()
                listening = false
                status = "SPIDY bol raha hai..."
            }

            override fun onSpeakingDone() {
                if (wakeMode) {
                    startMic()
                } else {
                    status = "Mic dabao aur bolo"
                }
            }

            override fun onError(message: String) {
                listening = false
                status = message
            }
        }
    }

    var background by remember { mutableStateOf(WakeService.running) }

    fun startBackground() {
        voice.stopListening()
        listening = false
        wakeMode = false
        prefs.wakeWordMode = false
        ContextCompat.startForegroundService(
            context,
            Intent(context, WakeService::class.java).setAction(WakeService.START)
        )
        background = true
    }

    val backgroundPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) startBackground()
        else status = "Mic permission chahiye"
    }

    DisposableEffect(Unit) {
        onDispose { voice.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Voice Assistant",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Hey Spidy mode (sirf app khuli ho tab)",
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = wakeMode,
                onCheckedChange = { checked ->
                    wakeMode = checked
                    prefs.wakeWordMode = checked
                    if (!checked) {
                        voice.stopListening()
                        listening = false
                    }
                }
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Background Hey Spidy (app band ho tab bhi)", modifier = Modifier.weight(1f))
            Switch(
                checked = background,
                onCheckedChange = { on ->
                    if (on) {
                        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
                        backgroundPermissions.launch(needed.toTypedArray())
                    } else {
                        context.stopService(Intent(context, WakeService::class.java))
                        background = false
                    }
                }
            )
        }

        FilledIconButton(
            onClick = { onMicClick() },
            modifier = Modifier.size(96.dp)
        ) {
            Icon(
                if (listening) Icons.Default.Mic else Icons.Default.MicOff,
                contentDescription = "Mic"
            )
        }

        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (lastUser.isNotEmpty()) {
            Text("Tum: $lastUser", style = MaterialTheme.typography.bodyLarge)
        }
        if (lastReply.isNotEmpty()) {
            Text("SPIDY: $lastReply", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
