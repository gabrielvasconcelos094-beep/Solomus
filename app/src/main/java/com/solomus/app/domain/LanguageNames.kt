package com.solomus.app.domain

import java.util.Locale

/**
 * Identificação visual dos idiomas sem bandeiras: código ISO 639 e endônimo
 * (o nome da língua na própria língua). Bandeiras representam Estados, não línguas —
 * não servem para latim, grego antigo, línguas indígenas ou línguas faladas em muitos países.
 */
object LanguageNames {
    private val endonyms = mapOf(
        "pt" to "Português", "en" to "English", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano",
        "es" to "Español", "ja" to "日本語", "el" to "Ελληνικά", "la" to "Latina", "grc" to "Ἑλληνική",
        "ru" to "Русский", "zh" to "中文", "ko" to "한국어", "ar" to "العربية", "he" to "עברית", "hi" to "हिन्दी",
        "sa" to "संस्कृतम्", "cy" to "Cymraeg", "ga" to "Gaeilge", "gd" to "Gàidhlig", "nl" to "Nederlands",
        "sv" to "Svenska", "da" to "Dansk", "no" to "Norsk", "nb" to "Norsk", "fi" to "Suomi", "is" to "Íslenska",
        "pl" to "Polski", "cs" to "Čeština", "hu" to "Magyar", "tr" to "Türkçe", "fa" to "فارسی", "uk" to "Українська",
        "ro" to "Română", "ka" to "ქართული", "hy" to "Հայերեն", "vi" to "Tiếng Việt", "th" to "ไทย",
        "id" to "Bahasa Indonesia", "eo" to "Esperanto", "eu" to "Euskara", "ca" to "Català", "gl" to "Galego",
        "sw" to "Kiswahili", "yo" to "Yorùbá", "zu" to "isiZulu", "xh" to "isiXhosa", "am" to "አማርኛ",
        "gn" to "Avañe'ẽ", "qu" to "Runa Simi", "nah" to "Nāhuatl", "tpw" to "Nheengatu antigo", "yrl" to "Nheengatu",
        "ang" to "Englisc", "non" to "Norrǿnt", "sq" to "Shqip", "bg" to "Български", "sr" to "Српски",
        "hr" to "Hrvatski", "sl" to "Slovenščina", "sk" to "Slovenčina", "lt" to "Lietuvių", "lv" to "Latviešu",
        "et" to "Eesti", "mt" to "Malti", "bn" to "বাংলা", "ta" to "தமிழ்", "ur" to "اردو", "yi" to "ייִדיש",
        "lad" to "Djudeo-espanyol", "oc" to "Occitan", "br" to "Brezhoneg", "haw" to "ʻŌlelo Hawaiʻi", "mi" to "Te Reo Māori",
    )

    private fun base(code: String?): String? = code?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)?.substringBefore('-')

    /** Nome da língua nela mesma, quando conhecido. */
    fun endonym(code: String?): String? {
        val b = base(code) ?: return null
        return endonyms[b] ?: Locale.forLanguageTag(b).let { l ->
            l.getDisplayLanguage(l).takeIf { it.isNotBlank() && !it.equals(b, ignoreCase = true) }
                ?.replaceFirstChar { it.titlecase(l) }
        }
    }

    /** Sigla do selo: código ISO em maiúsculas, ou iniciais do nome quando não há código. */
    fun mark(code: String?, name: String?): String {
        base(code)?.let { return it.uppercase(Locale.ROOT) }
        val n = name?.let { TextNormalizer.fold(it) }?.filter { it.isLetter() }.orEmpty()
        return if (n.length >= 2) n.take(2).uppercase(Locale.ROOT) else "—"
    }
}
