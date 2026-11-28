package com.solomus.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordDisplayTest {
    private fun h(t: String, o: String?) = WordDisplay.headword(t, o)
    private fun r(t: String, o: String?, tr: String?) = WordDisplay.romanization(t, o, tr)

    @Test fun `titulo e a escrita original e a linha e a transliteracao`() {
        assertEquals("μετάνοια", h("metanoia", "μετάνοια"))
        assertEquals("metanoia", r("metanoia", "μετάνοια", "metanoia"))
        assertEquals("Grego  ·  metanoia", WordDisplay.identification("Grego", r("μετάνοια", "μετάνοια", "metanoia")))
    }

    @Test fun `escrita original repetida nao aparece duas vezes`() {
        // a palavra e a grafia original cadastradas iguais, transliteração igual ao título
        assertEquals("μετάνοια", h("μετάνοια", "μετάνοια"))
        assertNull(r("μετάνοια", "μετάνοια", "μετάνοια"))
        assertNull(r("μετάνοια", "μετάνοια", null))
        assertNull(r("Komorebi", null, "komorebi"))
    }

    @Test fun `sem transliteracao a forma latina cadastrada assume o papel`() {
        assertEquals("komorebi", r("komorebi", "木漏れ日", null))
        assertNull(r("Saudade", null, null))
        assertEquals("Saudade", h("Saudade", "  "))
    }

    @Test fun `deteccao de alfabeto`() {
        assertEquals(true, WordDisplay.isLatin("Sehnsüchte"))
        assertEquals(false, WordDisplay.isLatin("μεράκι"))
        assertEquals(false, WordDisplay.isLatin("木漏れ日"))
    }
}
