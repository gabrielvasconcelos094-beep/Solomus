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
}
