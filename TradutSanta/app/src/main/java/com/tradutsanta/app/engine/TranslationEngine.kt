package com.tradutsanta.app.engine

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/** Traduzione + identificazione lingua, 100% on-device. */
class TranslationEngine {
    private val translators = HashMap<String, Translator>()
    private val identifier = LanguageIdentification.getClient(
        LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.4f).build()
    )

    private fun ml(code: String): String =
        TranslateLanguage.fromLanguageTag(code) ?: throw IllegalArgumentException("Lingua non supportata: $code")

    suspend fun translate(text: String, from: String, to: String): String {
        if (from == to || text.isBlank()) return text
        val t = synchronized(translators) {
            translators.getOrPut("$from>$to") {
                Translation.getClient(
                    TranslatorOptions.Builder().setSourceLanguage(ml(from)).setTargetLanguage(ml(to)).build()
                )
            }
        }
        // Se il pacchetto è già sul dispositivo non usa la rete.
        t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return t.translate(text).await()
    }

    /** Restituisce il codice lingua più probabile (opzionalmente limitato a [candidates]) o null. */
    suspend fun detect(text: String, candidates: Collection<String>? = null): String? {
        if (text.isBlank()) return null
        val list = identifier.identifyPossibleLanguages(text).await()
        return list
            .map { it.languageTag.substringBefore('-') to it.confidence }
            .filter { it.first != "und" && (candidates == null || it.first in candidates) }
            .maxByOrNull { it.second }
            ?.first
    }

    fun close() {
        synchronized(translators) { translators.values.forEach { it.close() }; translators.clear() }
        identifier.close()
    }
}
