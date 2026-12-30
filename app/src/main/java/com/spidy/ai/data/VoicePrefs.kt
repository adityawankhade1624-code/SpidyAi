package com.spidy.ai.data

import android.content.Context

class VoicePrefs(context: Context) {

    private val prefs = context.getSharedPreferences("spidy_voice_prefs", Context.MODE_PRIVATE)

    var speechRate: Float
        get() = prefs.getFloat(KEY_RATE, 1.0f)
        set(value) {
            prefs.edit().putFloat(KEY_RATE, value).apply()
        }

    var pitch: Float
        get() = prefs.getFloat(KEY_PITCH, 1.0f)
        set(value) {
            prefs.edit().putFloat(KEY_PITCH, value).apply()
        }

    var language: String
        get() = prefs.getString(KEY_LANG, "en-IN") ?: "en-IN"
        set(value) {
            prefs.edit().putString(KEY_LANG, value).apply()
        }

    var wakeWordMode: Boolean
        get() = prefs.getBoolean(KEY_WAKE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_WAKE, value).apply()
        }

    companion object {
        private const val KEY_RATE = "rate"
        private const val KEY_PITCH = "pitch"
        private const val KEY_LANG = "lang"
        private const val KEY_WAKE = "wake"
    }
}
