package com.spidy.ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.spidy.ai.data.SecureStore
import com.spidy.ai.data.VoicePrefs

@Composable
fun SettingsScreen(store: SecureStore, voicePrefs: VoicePrefs) {
    var apiKey by remember { mutableStateOf(store.apiKey) }
    var model by remember { mutableStateOf(store.model) }
    var speed by remember { mutableStateOf(voicePrefs.speechRate) }
    var pitch by remember { mutableStateOf(voicePrefs.pitch) }
    var language by remember { mutableStateOf(voicePrefs.language) }
    var status by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Text("Gemini", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Gemini API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Model") },
            supportingText = { Text("Default: ${SecureStore.DEFAULT_MODEL}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Voice", style = MaterialTheme.typography.titleMedium)

        Text("Speed: ${"%.2f".format(speed)}")
        Slider(
            value = speed,
            onValueChange = { speed = it },
            valueRange = 0.5f..2.0f
        )

        Text("Pitch: ${"%.2f".format(pitch)}")
        Slider(
            value = pitch,
            onValueChange = { pitch = it },
            valueRange = 0.5f..2.0f
        )

        Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Language: $language")
            OutlinedButton(onClick = {
                language = if (language == "hi-IN") "en-IN" else "hi-IN"
            }) {
                Text("Badlo")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                store.apiKey = apiKey
                store.model = model
                voicePrefs.speechRate = speed
                voicePrefs.pitch = pitch
                voicePrefs.language = language
                status = "Save ho gaya"
            }) {
                Text("Save")
            }
            OutlinedButton(onClick = {
                apiKey = ""
                store.apiKey = ""
                status = "Key hata di gayi"
            }) {
                Text("Clear key")
            }
        }

        if (status.isNotEmpty()) {
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
