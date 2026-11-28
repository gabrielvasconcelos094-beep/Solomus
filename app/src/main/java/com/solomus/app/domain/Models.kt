package com.solomus.app.domain

import java.text.Normalizer
import java.util.Locale

/** Tipos de relação entre palavras. A chave é persistida; o rótulo é apresentado. */
enum class RelationType(val key: String, val label: String) {
    MEANING("meaning", "Significado"),
    SOUND("sound", "Sonoridade"),
    ORIGIN("origin", "Origem linguística"),
    THEME("theme", "Tema"),
    PERSONAL("personal", "Associação pessoal"),
    LITERARY("literary", "Contexto literário"),
    ;

    companion object {
        fun fromKey(key: String?): RelationType = entries.firstOrNull { it.key == key } ?: PERSONAL
    }
}

enum class LibrarySort(val key: String, val label: String) {
    RECENT("recent", "Mais recentes"),
    OLDEST("oldest", "Mais antigas"),
    ALPHABETICAL("alpha", "Alfabética"),
    RANDOM("random", "Aleatória"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: RECENT
    }
}

enum class WordOrder(val key: String, val label: String) {
    RANDOM("random", "Aleatória"),
    SEQUENTIAL("sequential", "Sequencial"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: RANDOM
    }
}

/** Dados editáveis de uma palavra. Somente [text] é obrigatório. */
data class WordDraft(
    val id: Long? = null,
    val text: String = "",
    val languageId: Long? = null,
    val originalScript: String = "",
    val transliteration: String = "",
    val ipa: String = "",
    val definition: String = "",
    val translation: String = "",
    val note: String = "",
    val example: String = "",
    val foundSentence: String = "",
    val source: String = "",
    val favorite: Boolean = false,
    val image: WordImage? = null,
    val categories: List<String> = emptyList(),
    val collectionIds: Set<Long> = emptySet(),
)

/** Imagem associada a uma palavra. */
data class WordImage(
    val file: String,
    val width: Int,
    val height: Int,
    val caption: String = "",
    val frame: ImageFrame = ImageFrame.POLAROID,
)

/** Moldura de apresentação da imagem, escolhida pelo tipo de imagem. */
enum class ImageFrame(val key: String, val label: String, val description: String) {
    POLAROID("polaroid", "Polaroid", "Para fotografias: borda clara e legenda à mão"),
    PLATE("plate", "Prancha", "Para ilustrações e gravuras: moldura fina e legenda em versalete"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: POLAROID
    }
}

object TextNormalizer {
    private val marks = "\\p{Mn}+".toRegex()

    /** Minúsculas e sem diacríticos, para busca tolerante (ex.: "saudade" encontra "Saudáde"). */
    fun fold(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)

    /** Limpa texto vindo de compartilhamento: primeira linha útil, sem aspas e pontuação de borda. */
    fun cleanSharedText(raw: String, maxLength: Int = 120): String {
        val firstLine = raw.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return ""
        val trimmed = firstLine.trim { it.isWhitespace() || it in "\"'“”‘’«»„.,;:!?()[]{}" }
        return if (trimmed.length > maxLength) trimmed.take(maxLength).trimEnd() else trimmed
    }

    /** Converte valores opcionais vazios em null para não armazenar campos vazios. */
    fun orNull(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }

    /** Nome de categoria normalizado: sem espaços duplicados. */
    fun categoryName(value: String): String = value.trim().replace("\\s+".toRegex(), " ")
}

object Roman {
    private val numerals = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
        50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
    )

    fun of(number: Int): String {
        if (number <= 0) return "0"
        var n = number
        val sb = StringBuilder()
        for ((value, symbol) in numerals) {
            while (n >= value) {
                sb.append(symbol); n -= value
            }
        }
        return sb.toString()
    }
}

/** Numeração editorial: Nº 007. */
fun catalogNumber(n: Int): String = "Nº " + n.toString().padStart(3, '0')
