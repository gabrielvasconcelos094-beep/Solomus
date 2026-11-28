package com.solomus.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.data.settings.SettingsRepository
import com.solomus.app.data.settings.ThemeKey
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Simula fechar e reabrir o app: o banco em arquivo e as preferências sobrevivem. */
@RunWith(AndroidJUnit4::class)
class PersistenceTest {
    @Test fun `dados sobrevivem a reabertura`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(SolomusDatabase.NAME)
        val db1 = SolomusDatabase.build(context)
        LibraryRepository(db1).quickAdd("Waldeinsamkeit", null)
        db1.close()

        val db2 = SolomusDatabase.build(context)
        assertEquals(listOf("Waldeinsamkeit"), db2.wordDao().getAll().map { it.text })
        assertEquals(10, db2.languageDao().getAll().size)
        db2.close()
    }

    @Test fun `tema escolhido e persistido`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsRepository(context).setTheme(ThemeKey.TERRACOTA)
        assertEquals(ThemeKey.TERRACOTA, SettingsRepository(context).current().theme)
    }
}
