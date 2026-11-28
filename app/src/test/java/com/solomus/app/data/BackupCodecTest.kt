package com.solomus.app.data

import com.solomus.app.data.backup.BackupCodec
import com.solomus.app.data.backup.BackupCollection
import com.solomus.app.data.backup.BackupFile
import com.solomus.app.data.backup.BackupRelation
import com.solomus.app.data.backup.BackupWord
import com.solomus.app.data.backup.CsvExporter
import com.solomus.app.data.backup.DecodeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    @Test fun `ida e volta preserva unicode`() {
        val file = BackupFile(
            exportedAt = 1,
            collections = listOf(BackupCollection("c1", "Natureza", color = "moss")),
            words = listOf(
                BackupWord("w1", "Komorebi", "Japonês", originalScript = "木漏れ日", ipa = "ko̞mo̞ɾe̞bi", collections = listOf("c1"), createdAt = 5, updatedAt = 5),
                BackupWord("w2", "Meraki", "Grego", originalScript = "μεράκι", createdAt = 6, updatedAt = 6),
            ),
            relations = listOf(BackupRelation("w1", "w2", "theme")),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(file)) as DecodeResult.Success
        assertEquals(file.words, decoded.backup.words)
        assertEquals(1, decoded.backup.relations.size)
        assertTrue(decoded.warnings.isEmpty())
    }

    @Test fun `arquivo invalido e recusado`() {
        assertTrue(BackupCodec.decode("") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("{ isto não é json") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("""{"format":"outro-app","words":[]}""") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("""{"format":"solomus-backup","version":99}""") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("""[1,2,3]""") is DecodeResult.Failure)
    }

    @Test fun `entradas problematicas sao saneadas com avisos`() {
        val json = """
            {"format":"solomus-backup","version":1,
             "words":[{"uid":"a","text":"  Saudade "},{"uid":"a","text":"Hiraeth"},{"text":"   "}],
             "relations":[{"a":"a","b":"zzz","type":"theme"}],
             "dailyHistory":[{"day":"não-é-data","word":"a"}]}
        """.trimIndent()
        val r = BackupCodec.decode(json, now = 99) as DecodeResult.Success
        assertEquals(listOf("Saudade", "Hiraeth"), r.backup.words.map { it.text })
        assertEquals(2, r.backup.words.map { it.uid }.toSet().size)
        assertTrue(r.backup.relations.isEmpty())
        assertTrue(r.backup.dailyHistory.isEmpty())
        assertEquals(2, r.warnings.size)
        assertEquals(99L, r.backup.words.first().createdAt)
    }

    @Test fun `csv escapa virgulas aspas e quebras`() {
        assertEquals("simples", CsvExporter.escape("simples"))
        assertEquals("\"a, b\"", CsvExporter.escape("a, b"))
        assertEquals("\"diz \"\"oi\"\"\"", CsvExporter.escape("diz \"oi\""))
        assertEquals("\"linha\num\"", CsvExporter.escape("linha\num"))
    }
}
