package com.solomus.app.domain

import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull

/**
 * Regra única de apresentação de uma palavra, usada em todas as superfícies
 * (biblioteca, fichas, widgets, cartões e PDFs):
 *
 * - Título ([headword]): a escrita original, quando cadastrada; senão, a palavra como foi escrita.
 * - Linha de identificação ([romanization]): a transliteração, quando houver.
 *   Se não houver transliteração, mas a palavra foi cadastrada em alfabeto latino e a grafia
 *   original em outra escrita (ex.: “metanoia” + “μετάνοια”), essa forma latina faz o papel
 *   de transliteração — nada do que foi cadastrado se perde.
 * - Nunca repete no subtítulo o que já está no título.
 */
object WordDisplay {

    fun headword(text: String, originalScript: String?): String =
        originalScript?.trim()?.takeIf { it.isNotEmpty() } ?: text.trim()

    fun romanization(text: String, originalScript: String?, transliteration: String?): String? {
        val head = headword(text, originalScript)
        val translit = transliteration?.trim()?.takeIf { it.isNotEmpty() }
        val candidate = translit ?: text.trim().takeIf { it.isNotEmpty() && isLatin(it) && !isLatin(head) }
        return candidate?.takeIf { TextNormalizer.fold(it) != TextNormalizer.fold(head) }
    }

    /** Verdadeiro quando todas as letras do texto são do alfabeto latino (com ou sem diacríticos). */
    fun isLatin(text: String): Boolean = text.filter { it.isLetter() }.all { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }

    /** “Grego · metanoia”: idioma e transliteração, omitindo o que não existir. */
    fun identification(language: String?, romanization: String?): String =
        listOfNotNull(language, romanization).joinToString("  ·  ")
}

val WordEntity.headword: String get() = WordDisplay.headword(text, originalScript)
val WordEntity.romanization: String? get() = WordDisplay.romanization(text, originalScript, transliteration)
val WordFull.headword: String get() = word.headword
val WordFull.romanization: String? get() = word.romanization
