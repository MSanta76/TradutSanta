package com.tradutsanta.app.data

import java.util.Locale

data class Lang(val code: String, val name: String, val native: String, val flag: String) {
    val locale: Locale get() = Locale.forLanguageTag(code)
    val rtl: Boolean get() = code in setOf("ar", "fa", "he", "ur")
    val sttTag: String get() = Langs.sttTags[code] ?: code
}

object Langs {
    val defaults = listOf(
        Lang("it", "Italiano", "Italiano", "🇮🇹"),
        Lang("en", "Inglese", "English", "🇬🇧"),
        Lang("fr", "Francese", "Français", "🇫🇷"),
        Lang("es", "Spagnolo", "Español", "🇪🇸"),
        Lang("ar", "Arabo", "العربية", "🇸🇦"),
    )
    val extras = listOf(
        Lang("de", "Tedesco", "Deutsch", "🇩🇪"),
        Lang("pt", "Portoghese", "Português", "🇵🇹"),
        Lang("zh", "Cinese", "中文", "🇨🇳"),
        Lang("ru", "Russo", "Русский", "🇷🇺"),
        Lang("ja", "Giapponese", "日本語", "🇯🇵"),
        Lang("ko", "Coreano", "한국어", "🇰🇷"),
        Lang("hi", "Hindi", "हिन्दी", "🇮🇳"),
        Lang("tr", "Turco", "Türkçe", "🇹🇷"),
        Lang("nl", "Olandese", "Nederlands", "🇳🇱"),
        Lang("pl", "Polacco", "Polski", "🇵🇱"),
        Lang("ro", "Rumeno", "Română", "🇷🇴"),
        Lang("uk", "Ucraino", "Українська", "🇺🇦"),
        Lang("el", "Greco", "Ελληνικά", "🇬🇷"),
        Lang("sv", "Svedese", "Svenska", "🇸🇪"),
        Lang("sq", "Albanese", "Shqip", "🇦🇱"),
        Lang("fa", "Persiano", "فارسی", "🇮🇷"),
        Lang("he", "Ebraico", "עברית", "🇮🇱"),
        Lang("ur", "Urdu", "اردو", "🇵🇰"),
        Lang("vi", "Vietnamita", "Tiếng Việt", "🇻🇳"),
        Lang("id", "Indonesiano", "Bahasa Indonesia", "🇮🇩"),
    )
    val all = defaults + extras
    fun byCode(code: String): Lang? = all.firstOrNull { it.code == code }

    val sttTags = mapOf(
        "it" to "it-IT", "en" to "en-US", "fr" to "fr-FR", "es" to "es-ES", "ar" to "ar-SA",
        "de" to "de-DE", "pt" to "pt-PT", "zh" to "zh-CN", "ru" to "ru-RU", "ja" to "ja-JP",
        "ko" to "ko-KR", "hi" to "hi-IN", "tr" to "tr-TR", "nl" to "nl-NL", "pl" to "pl-PL",
        "ro" to "ro-RO", "uk" to "uk-UA", "el" to "el-GR", "sv" to "sv-SE",
    )
}
