package com.tradutsanta.app.engine

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.tradutsanta.app.data.Lang
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

enum class SpeakResult { SPOKEN, NO_HEADSET, VOICE_MISSING, ERROR }

/** Sintesi vocale: legge la traduzione solo se è collegato un auricolare. */
class TtsEngine(context: Context, private val headset: HeadsetMonitor) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val main = Handler(Looper.getMainLooper())
    private val pending = ConcurrentHashMap<String, CancellableContinuation<SpeakResult>>()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finish(utteranceId, SpeakResult.SPOKEN)
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finish(utteranceId, SpeakResult.ERROR)
                override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId, SpeakResult.ERROR)
                override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId, SpeakResult.SPOKEN)
            })
        }
    }

    private fun finish(id: String?, r: SpeakResult) {
        main.post {
            id?.let { pending.remove(it) }?.let { c -> if (c.isActive) c.resume(r) }
            _speaking.value = pending.isNotEmpty()
        }
    }

    fun hasVoice(lang: Lang): Boolean {
        val t = tts ?: return false
        return ready && t.isLanguageAvailable(lang.locale) >= TextToSpeech.LANG_AVAILABLE
    }

    /**
     * Legge [text] e ritorna a lettura finita (il chiamante può così tenere il microfono spento
     * durante la riproduzione). Con [requireHeadset] legge solo se c'è un auricolare.
     */
    suspend fun speak(text: String, lang: Lang, requireHeadset: Boolean = true): SpeakResult {
        if (text.isBlank()) return SpeakResult.SPOKEN
        if (requireHeadset && !headset.connected.value) return SpeakResult.NO_HEADSET
        val t = tts
        if (t == null || !ready) return SpeakResult.ERROR
        val r = t.setLanguage(lang.locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return SpeakResult.VOICE_MISSING
        runCatching {
            // Preferisce una voce installata sul dispositivo (niente rete)
            t.voices
                ?.filter {
                    it.locale.language == lang.code && !it.isNetworkConnectionRequired &&
                        !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                }
                ?.maxByOrNull { if (it.locale.country == lang.locale.country) 1 else 0 }
                ?.let { t.voice = it }
        }
        return suspendCancellableCoroutine { cont ->
            val id = UUID.randomUUID().toString()
            pending[id] = cont
            _speaking.value = true
            cont.invokeOnCancellation {
                pending.remove(id)
                t.stop()
                main.post { _speaking.value = pending.isNotEmpty() }
            }
            if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
                pending.remove(id)
                _speaking.value = pending.isNotEmpty()
                cont.resume(SpeakResult.ERROR)
            }
        }
    }

    fun stop() { tts?.stop() }
    fun shutdown() { tts?.stop(); tts?.shutdown() }
}
