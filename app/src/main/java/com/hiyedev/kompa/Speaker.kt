package com.hiyedev.kompa

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Lee las respuestas en voz alta. */
class Speaker(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.forLanguageTag("es-ES")
        ready = true
        pending?.let { say(it) }
        pending = null
    }

    fun say(text: String) {
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kompa") else pending = text
    }

    fun shutdown() = tts.shutdown()
}
