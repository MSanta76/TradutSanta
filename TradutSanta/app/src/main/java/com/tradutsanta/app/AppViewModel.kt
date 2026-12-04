package com.tradutsanta.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tradutsanta.app.data.Lang
import com.tradutsanta.app.data.LanguageManager
import com.tradutsanta.app.data.Langs
import com.tradutsanta.app.engine.HeadsetMonitor
import com.tradutsanta.app.engine.SpeechController
import com.tradutsanta.app.engine.TranslationEngine
import com.tradutsanta.app.engine.TtsEngine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Translated(val source: String, val text: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val langs = LanguageManager()
    val engine = TranslationEngine()
    val headset = HeadsetMonitor(app)
    val tts = TtsEngine(app, headset)
    val stt = SpeechController(app)

    /** Lingue con pacchetto di traduzione disponibile offline. */
    val readyLangs: StateFlow<List<Lang>> = langs.states
        .map { st -> Langs.all.filter { st[it.code] == LanguageManager.State.READY } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf(Langs.byCode("en")!!))

    init { viewModelScope.launch { langs.refresh() } }

    fun download(code: String) { viewModelScope.launch { langs.download(code) } }
    fun downloadAll(codes: List<String>) {
        viewModelScope.launch { codes.forEach { if (langs.states.value[it] != LanguageManager.State.READY) langs.download(it) } }
    }
    fun delete(code: String) { viewModelScope.launch { langs.delete(code) } }

    /** Traduce; con source="auto" rileva la lingua (tra quelle installate). */
    suspend fun translate(text: String, source: String, target: String, candidates: Collection<String>? = null): Translated {
        val cand = candidates ?: readyLangs.value.map { it.code }
        val src = if (source == "auto") (engine.detect(text, cand) ?: "it") else source
        return Translated(src, engine.translate(text, src, target))
    }

    override fun onCleared() {
        engine.close(); headset.release(); tts.shutdown(); stt.destroy()
    }

    companion object {
        fun friendlyError(e: Throwable) =
            "Traduzione non disponibile: controlla di aver scaricato i pacchetti delle lingue (tasto AGGIUNGI LINGUE)."
    }
}
