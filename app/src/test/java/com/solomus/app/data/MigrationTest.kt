package com.solomus.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.solomus.app.data.db.SolomusDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A migração v1 → v2 (imagens) preserva todos os dados existentes. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SolomusDatabase::class.java)

    @Test fun `v1 para v2 preserva palavras`() {
        helper.createDatabase("mig.db", 1).apply {
            execSQL("INSERT INTO languages (id, name, code, builtin, sortOrder) VALUES (8, 'Grego', 'el', 1, 7)")
            execSQL(
                "INSERT INTO words (id, uid, text, languageId, originalScript, transliteration, definition, createdAt, updatedAt, favorite) " +
                    "VALUES (1, 'u1', 'metanoia', 8, 'μετάνοια', 'metanoia', '**mudança** de mente', 10, 10, 1)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("mig.db", 2, true, SolomusDatabase.MIGRATION_1_2)
        db.query("SELECT text, originalScript, definition, favorite, imageFile FROM words").use { c ->
            c.moveToFirst()
            assertEquals("metanoia", c.getString(0))
            assertEquals("μετάνοια", c.getString(1))
            assertEquals("**mudança** de mente", c.getString(2))
            assertEquals(1, c.getInt(3))
            assertEquals(true, c.isNull(4))
        }
    }

    @Test fun `v2 para v3 preserva dados e acrescenta organizacao`() {
        helper.createDatabase("mig3.db", 2).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Zeta'), (2, 'alfa')")
            execSQL("INSERT INTO collections (id, uid, name, colorKey, createdAt) VALUES (1, 'c1', 'Antiga', 'moss', 10), (2, 'c2', 'Nova', 'sea', 20)")
            execSQL(
                "INSERT INTO words (id, uid, text, createdAt, updatedAt, favorite, imageFile) VALUES (1, 'u1', 'كتاب', 1, 1, 0, 'img.jpg')",
            )
            execSQL("INSERT INTO word_categories (wordId, categoryId) VALUES (1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig3.db", 3, true, SolomusDatabase.MIGRATION_2_3)
        db.query("SELECT name, sortOrder, colorKey FROM categories ORDER BY sortOrder").use { c ->
            c.moveToFirst(); assertEquals("alfa", c.getString(0)); assertEquals(true, c.isNull(2))
            c.moveToNext(); assertEquals("Zeta", c.getString(0))
        }
        db.query("SELECT name FROM collections ORDER BY sortOrder").use { c ->
            c.moveToFirst(); assertEquals("Antiga", c.getString(0))
            c.moveToNext(); assertEquals("Nova", c.getString(0))
        }
        db.query("SELECT COUNT(*) FROM relation_types WHERE builtin = 1").use { c ->
            c.moveToFirst(); assertEquals(com.solomus.app.domain.RelationType.entries.size, c.getInt(0))
        }
        db.query("SELECT text, imageFile FROM words").use { c ->
            c.moveToFirst(); assertEquals("كتاب", c.getString(0)); assertEquals("img.jpg", c.getString(1))
        }
        db.query("SELECT COUNT(*) FROM word_categories").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
    }

    @Test fun `v1 direto para v3`() {
        helper.createDatabase("mig13.db", 1).apply {
            execSQL("INSERT INTO words (id, uid, text, createdAt, updatedAt, favorite) VALUES (1, 'u1', 'saudade', 1, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig13.db", 3, true, SolomusDatabase.MIGRATION_1_2, SolomusDatabase.MIGRATION_2_3)
        db.query("SELECT text, favorite FROM words").use { c ->
            c.moveToFirst(); assertEquals("saudade", c.getString(0)); assertEquals(1, c.getInt(1))
        }
    }
}
