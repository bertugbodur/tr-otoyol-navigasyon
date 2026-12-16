package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import android.speech.tts.TextToSpeech
import com.stadiamaps.ferrostar.core.SpokenInstructionObserver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.ferrostar.SpokenInstruction
import java.util.Locale

/** Türkçe sesli yönlendirme: cihazın TTS motoru (çevrimdışı ses paketi kurulu olmalı). */
class Ses(context: Context) : SpokenInstructionObserver, TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private val sessiz = MutableStateFlow(false)
    /** null: henüz bilinmiyor; false: Türkçe ses yok. */
    val turkceVar = MutableStateFlow<Boolean?>(null)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { turkceVar.value = false; return }
        val sonuc = tts.setLanguage(Locale.forLanguageTag("tr-TR"))
        turkceVar.value = sonuc != TextToSpeech.LANG_MISSING_DATA && sonuc != TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onSpokenInstructionTrigger(spokenInstruction: SpokenInstruction) {
        if (sessiz.value) return
        tts.speak(spokenInstruction.text, TextToSpeech.QUEUE_ADD, null, spokenInstruction.utteranceId.toString())
    }

    fun soyle(metin: String) { if (!sessiz.value) tts.speak(metin, TextToSpeech.QUEUE_FLUSH, null, metin.hashCode().toString()) }

    override fun stopAndClearQueue() { tts.stop() }
    override fun setMuted(isMuted: Boolean) { sessiz.value = isMuted; if (isMuted) tts.stop() }
    override val muteState: StateFlow<Boolean> get() = sessiz

    fun kapat() { tts.stop(); tts.shutdown() }
}
