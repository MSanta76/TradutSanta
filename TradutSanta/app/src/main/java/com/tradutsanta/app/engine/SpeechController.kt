package com.tradutsanta.app.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.tradutsanta.app.data.Lang
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface SttResult {
    data class Text(val text: String) : SttResult
    data object NoSpeech : SttResult
    data class Error(val code: Int) : SttResult
}

/** Riconoscimento vocale: preferisce il riconoscitore ON-DEVICE (Android 13+) o chiede modalità offline. */
class SpeechController(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var current: SpeechRecognizer? = null

    private fun create(): SpeechRecognizer =
        if (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx))
            SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else SpeechRecognizer.createSpeechRecognizer(ctx)

    /** Ascolta una frase nella lingua [lang]. Va chiamata dal thread principale. */
    suspend fun listenOnce(lang: Lang, onPartial: (String) -> Unit = {}): SttResult =
        suspendCancellableCoroutine { cont ->
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                cont.resume(SttResult.Error(-1)); return@suspendCancellableCoroutine
            }
            val r = create()
            current = r
            var done = false
            fun finish(res: SttResult) {
                if (done) return
                done = true
                main.post { runCatching { r.destroy() }; if (current === r) current = null }
                if (cont.isActive) cont.resume(res)
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
                override fun onPartialResults(partialResults: android.os.Bundle?) {
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onPartial)
                }
                override fun onResults(results: android.os.Bundle?) {
                    val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    finish(if (t.isNullOrBlank()) SttResult.NoSpeech else SttResult.Text(t))
                }
                override fun onError(error: Int) {
                    // 5 client, 6 timeout, 7 no match, 8 busy -> si riprova
                    finish(if (error in 5..8) SttResult.NoSpeech else SttResult.Error(error))
                }
            })
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.sttTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            r.startListening(i)
            cont.invokeOnCancellation {
                done = true
                main.post { runCatching { r.cancel(); r.destroy() }; if (current === r) current = null }
            }
        }

    fun cancel() { current?.let { c -> runCatching { c.cancel(); c.destroy() } }; current = null }
    fun destroy() = cancel()

    /** Android 13+: lingue con modello vocale offline già installato (codici a 2 lettere). */
    @RequiresApi(33)
    fun installedOffline(cb: (Set<String>?) -> Unit) {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) { cb(null); return }
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        r.checkRecognitionSupport(i, ContextCompat.getMainExecutor(ctx), object : RecognitionSupportCallback {
            override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                cb(recognitionSupport.installedOnDeviceLanguages.map { it.substringBefore('-') }.toSet())
                r.destroy()
            }
            override fun onError(error: Int) { cb(null); r.destroy() }
        })
    }

    /** Android 13+: chiede al sistema di scaricare il modello vocale offline per [lang]. */
    @RequiresApi(33)
    fun downloadOffline(lang: Lang) {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) return
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        r.triggerModelDownload(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.sttTag)
        )
        main.postDelayed({ runCatching { r.destroy() } }, 10_000)
    }

    companion object {
        fun message(code: Int): String = when (code) {
            -1 -> "Il riconoscimento vocale non è disponibile su questo dispositivo."
            9 -> "Permesso microfono mancante."
            1, 2, 4, 12, 13 ->
                "Modello vocale offline mancante per questa lingua. Scaricalo da AGGIUNGI LINGUE → Pacchetti vocali."
            3 -> "Errore audio del microfono."
            else -> "Errore di riconoscimento vocale ($code)."
        }
    }
}
