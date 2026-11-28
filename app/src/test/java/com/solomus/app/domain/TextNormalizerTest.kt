package com.solomus.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextNormalizerTest {
    @Test fun fold() {
        assertEquals("saudade", TextNormalizer.fold("SAUDÁDE"))
        assertEquals("ελπιδα", TextNormalizer.fold("Ελπίδα"))
    }

    @Test fun `texto compartilhado vira uma palavra limpa`() {
        assertEquals("Petrichor", TextNormalizer.cleanSharedText("  “Petrichor,”\nhttps://exemplo"))
        assertEquals("mono no aware", TextNormalizer.cleanSharedText("\n\n mono no aware. "))
        assertEquals("", TextNormalizer.cleanSharedText("   \n  "))
    }

    @Test fun orNull() {
        assertNull(TextNormalizer.orNull("   "))
        assertEquals("x", TextNormalizer.orNull(" x "))
    }

    @Test fun roman() {
        assertEquals("XIV", Roman.of(14))
        assertEquals("MMXXVI", Roman.of(2026))
        assertEquals("Nº 007", catalogNumber(7))
    }
}
