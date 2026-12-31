package com.example.ember.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * 100% offline dark-fantasy Polish Narrator powered by Android's local TextToSpeech engine.
 * Gracefully degrades to subtitle-only mode if TTS voice data is missing on a device.
 */
class NarratorEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var initStarted = false
    @Volatile private var ready = false
    @Volatile var enabled: Boolean = true
    @Volatile private var lastSpeakMs = 0L

    fun warmUp() {
        if (initStarted || tts != null) return
        initStarted = true
        runCatching {
            tts = TextToSpeech(appContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            return
        }
        val engine = tts ?: return
        val pl = Locale("pl", "PL")
        val langRes = runCatching { engine.setLanguage(pl) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Keep initialized even if Polish pack isn't preinstalled; device default fallback still works offline
            runCatching { engine.setLanguage(Locale.getDefault()) }
        }
        runCatching {
            engine.setPitch(0.74f)
            engine.setSpeechRate(0.92f)
        }
        ready = true
    }

    fun speak(line: String, urgent: Boolean = false) {
        if (!enabled || !ready || line.isBlank()) return
        val now = System.currentTimeMillis()
        if (!urgent && now - lastSpeakMs < 3600L) return
        lastSpeakMs = now
        val engine = tts ?: return
        val mode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        runCatching {
            engine.speak(line, mode, null, "ember_narration_${now}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        ready = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
