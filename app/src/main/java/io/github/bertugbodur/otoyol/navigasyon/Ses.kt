package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.stadiamaps.ferrostar.core.SpokenInstructionObserver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.ferrostar.SpokenInstruction
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Türkçe sesli yönlendirme: cihazın TTS motoru (çevrimdışı ses paketi kurulu olmalı).
 *
 * Devir §6.2: ses Android'in navigasyon kanalından çalar (USAGE_ASSISTANCE_NAVIGATION_GUIDANCE) ve konuşurken
 * geçici ses odağı alır (AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK): müzik kısılır, kuyruk bitince odak bırakılır ve müzik eski
 * düzeyine döner.
 */
class Ses(context: Context) : SpokenInstructionObserver, TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private val sesYoneticisi = context.applicationContext.getSystemService(AudioManager::class.java)
    private val nitelik = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val odakIstegi = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(nitelik)
        .setWillPauseWhenDucked(false)
        .build()
    /** Söylenmeyi bekleyen ya da söylenen talimat sayısı; sıfıra inince odak bırakılır. */
    private val bekleyen = AtomicInteger(0)

    private val sessiz = MutableStateFlow(false)
    /** null: henüz bilinmiyor; false: Türkçe ses yok. */
    val turkceVar = MutableStateFlow<Boolean?>(null)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { turkceVar.value = false; return }
        tts.setAudioAttributes(nitelik)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = bitti()
            @Deprecated("Android API")
            override fun onError(utteranceId: String?) = bitti()
            // stop() ve QUEUE_FLUSH sayacı zaten sıfırlıyor; burada saymak yeni talimatın odağını erken bırakırdı.
            override fun onStop(utteranceId: String?, interrupted: Boolean) {}
        })
        val sonuc = tts.setLanguage(Locale.forLanguageTag("tr-TR"))
        turkceVar.value = sonuc != TextToSpeech.LANG_MISSING_DATA && sonuc != TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onSpokenInstructionTrigger(spokenInstruction: SpokenInstruction) {
        if (BuildConfig.DEBUG) Log.i(Seyir.ETIKET, "ses: ${spokenInstruction.text}")
        if (sessiz.value) return
        konus(spokenInstruction.text, TextToSpeech.QUEUE_ADD, spokenInstruction.utteranceId.toString())
    }

    fun soyle(metin: String) { if (!sessiz.value) konus(metin, TextToSpeech.QUEUE_FLUSH, metin.hashCode().toString()) }

    private fun konus(metin: String, kuyruk: Int, kimlik: String) {
        if (kuyruk == TextToSpeech.QUEUE_FLUSH) { tts.stop(); bekleyen.set(0) }
        if (bekleyen.getAndIncrement() == 0) sesYoneticisi.requestAudioFocus(odakIstegi)
        if (tts.speak(metin, kuyruk, null, kimlik) != TextToSpeech.SUCCESS) bitti()
    }

    private fun bitti() {
        if (bekleyen.updateAndGet { if (it > 0) it - 1 else 0 } == 0) sesYoneticisi.abandonAudioFocusRequest(odakIstegi)
    }

    override fun stopAndClearQueue() { tts.stop(); bekleyen.set(0); sesYoneticisi.abandonAudioFocusRequest(odakIstegi) }
    override fun setMuted(isMuted: Boolean) { sessiz.value = isMuted; if (isMuted) stopAndClearQueue() }
    override val muteState: StateFlow<Boolean> get() = sessiz

    fun kapat() { stopAndClearQueue(); tts.shutdown() }
}
