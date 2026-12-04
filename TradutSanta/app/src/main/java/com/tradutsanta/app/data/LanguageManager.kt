package com.tradutsanta.app.data

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await

/** Gestisce i pacchetti di traduzione offline (scarica / elimina / stato). */
class LanguageManager {
    enum class State { MISSING, DOWNLOADING, READY }

    private val mgr = RemoteModelManager.getInstance()
    private val _states = MutableStateFlow(
        Langs.all.associate { it.code to if (it.code == "en") State.READY else State.MISSING }
    )
    val states: StateFlow<Map<String, State>> = _states.asStateFlow()
    val error = MutableStateFlow<String?>(null)

    private fun model(code: String) =
        TranslateRemoteModel.Builder(TranslateLanguage.fromLanguageTag(code) ?: code).build()

    suspend fun refresh() {
        val have = try {
            mgr.getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
        _states.update { old ->
            Langs.all.associate { l ->
                l.code to when {
                    l.code == "en" || l.code in have -> State.READY
                    old[l.code] == State.DOWNLOADING -> State.DOWNLOADING
                    else -> State.MISSING
                }
            }
        }
    }

    suspend fun download(code: String) {
        _states.update { it + (code to State.DOWNLOADING) }
        error.value = null
        try {
            mgr.download(model(code), DownloadConditions.Builder().build()).await()
        } catch (e: Exception) {
            error.value = "Download non riuscito (${Langs.byCode(code)?.name}): serve internet solo per il primo scaricamento."
        }
        _states.update { it + (code to State.MISSING) }
        refresh()
    }

    suspend fun delete(code: String) {
        if (code == "en") return // l'inglese è integrato in ML Kit
        try { mgr.deleteDownloadedModel(model(code)).await() } catch (_: Exception) {}
        refresh()
    }
}
