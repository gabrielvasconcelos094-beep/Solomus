package com.solomus.app.domain

import com.solomus.app.domain.RichText.Ink
import com.solomus.app.domain.RichText.Kind
import com.solomus.app.domain.RichText.LineKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextTest {
    private fun runs(raw: String) = RichText.blocks(raw).flatMap { it.runs }

    @Test fun `estilos basicos e aninhados`() {
        val r = runs("a **negrito** e *itálico* e __sub__ e ==marca==")
        assertEquals("a negrito e itálico e sub e marca", r.joinToString("") { it.text })
        assertTrue(r.first { it.text == "negrito" }.style.bold)
        assertTrue(r.first { it.text == "itálico" }.style.italic)
        assertTrue(r.first { it.text == "sub" }.style.underline)
        assertTrue(r.first { it.text == "marca" }.style.mark)
        val nested = runs("**forte *e inclinado***")
        assertTrue(nested.first { it.text == "e inclinado" }.style.let { it.bold && it.italic })
    }

    @Test fun `tinta colorida`() {
        val r = runs("luz {terracota:entre as} folhas")
        assertEquals(Ink.TERRACOTA, r.first { it.text == "entre as" }.style.ink)
        assertNull(r.first { it.text == " folhas" }.style.ink)
        // cor desconhecida é texto comum
        assertEquals("{roxo:x}", RichText.plain("{roxo:x}"))
    }

    @Test fun `marcacoes sem par e escapes sao preservados`() {
        assertEquals("2 * 3 = 6", RichText.plain("2 * 3 = 6"))
        assertEquals("**sem fim", RichText.plain("**sem fim"))
        assertEquals("*literal*", RichText.plain("\\*literal\\*"))
        assertEquals("a == b", RichText.plain("a == b"))
    }

    @Test fun `listas numeradas e com marcadores`() {
        val b = RichText.blocks("1. primeira acepção\n2. **segunda**\n- nota")
        assertEquals(LineKind.Numbered(1), b[0].kind)
        assertEquals(LineKind.Numbered(2), b[1].kind)
        assertEquals(LineKind.Bullet, b[2].kind)
        assertEquals("segunda", b[1].plainText)
        assertEquals("1. primeira acepção\n2. segunda\n• nota", RichText.plain("1. primeira acepção\n2. **segunda**\n- nota"))
    }

    @Test fun `texto antigo sem marcacao nao muda`() {
        val old = "A luz do sol que se filtra através das folhas das árvores."
        assertEquals(old, RichText.plain(old))
        assertFalse(RichText.hasMarkup(old))
    }

    @Test fun `alternar negrito liga e desliga`() {
        val on = RichText.toggle("luz entre folhas", 4, 9, Kind.BOLD)
        assertEquals("luz **entre** folhas", on.text)
        assertEquals("entre", on.text.substring(on.selStart, on.selEnd))
        val off = RichText.toggle(on.text, on.selStart, on.selEnd, Kind.BOLD)
        assertEquals("luz entre folhas", off.text)
        assertEquals("entre", off.text.substring(off.selStart, off.selEnd))
    }

    @Test fun `alternar preserva espacos e trata cursor sem selecao`() {
        assertEquals("a **b** c", RichText.toggle("a b c", 1, 4, Kind.BOLD).text)
        val empty = RichText.toggle("ab", 1, 1, Kind.ITALIC)
        assertEquals("a**b", empty.text)
        assertEquals(2, empty.selStart)
        // italico dentro de negrito nao confunde os asteriscos
        val both = RichText.toggle("**forte**", 2, 7, Kind.ITALIC)
        assertTrue(RichText.blocks(both.text).single().runs.single().style.let { it.bold && it.italic })
        val back = RichText.toggle(both.text, both.selStart, both.selEnd, Kind.ITALIC)
        assertEquals("**forte**", back.text)
    }

    @Test fun `tinta aplica, troca e remove`() {
        val a = RichText.applyInk("luz folhas", 0, 3, Ink.AZUL)
        assertEquals("{azul:luz} folhas", a.text)
        val b = RichText.applyInk(a.text, a.selStart, a.selEnd, Ink.VINHO)
        assertEquals("{vinho:luz} folhas", b.text)
        val c = RichText.applyInk(b.text, b.selStart, b.selEnd, null)
        assertEquals("luz folhas", c.text)
    }

    @Test fun `limpar formatacao`() {
        val raw = "**a** *b* {musgo:c} ==d=="
        assertEquals("a b c d", RichText.clear(raw, 0, 0).text)
    }

    @Test fun `listas alternam e continuam ao apertar enter`() {
        val l = RichText.toggleList("um\ndois", 0, 7, ordered = true)
        assertEquals("1. um\n2. dois", l.text)
        assertEquals("um\ndois", RichText.toggleList(l.text, 0, l.text.length, ordered = true).text)
        val prev = "1. sentido"
        val typed = "$prev\n"
        val cont = RichText.continueList(prev, typed, typed.length)!!
        assertEquals("1. sentido\n2. ", cont.text)
        val exit = RichText.continueList(cont.text, cont.text + "\n", cont.text.length + 1)!!
        assertEquals("1. sentido\n", exit.text)
        assertNull(RichText.continueList("texto", "texto\n", 6))
    }

    @Test fun `estilo no cursor`() {
        val raw = "a **forte** b"
        assertTrue(RichText.styleAt(raw, 5, 5).bold)
        assertFalse(RichText.styleAt(raw, 1, 1).bold)
    }
}
