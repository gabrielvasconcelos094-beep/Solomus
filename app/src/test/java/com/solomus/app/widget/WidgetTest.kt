package com.solomus.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.solomus.app.R
import com.solomus.app.SolomusApp
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.WidgetTheme
import com.solomus.app.domain.WordDraft
import com.solomus.app.domain.WordOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private lateinit var context: Context
    private lateinit var app: SolomusApp
    private val manager get() = AppWidgetManager.getInstance(context)

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        app = context as SolomusApp
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        // Registra os quatro providers como "instalados" no AppWidgetManager simulado.
        listOf(IsolatedWordWidget::class.java, EditorialWordWidget::class.java, RotatingWordWidget::class.java, BotanicalWordWidget::class.java)
            .forEach { cls ->
                shadowOf(manager).addInstalledProvider(
                    android.appwidget.AppWidgetProviderInfo().apply {
                        provider = ComponentName(context, cls)
                        initialLayout = R.layout.widget_loading
                    },
                )
            }
    }

    private fun place(cls: Class<out WordWidgetProvider>): Int {
        val shadow = shadowOf(manager)
        shadow.setAlwaysRecreateViewsDuringUpdate(true)
        val id = shadow.createWidget(cls, R.layout.widget_loading)
        shadow.putWidgetInfo(
            id,
            android.appwidget.AppWidgetProviderInfo().apply {
                provider = ComponentName(context, cls)
                initialLayout = R.layout.widget_loading
            },
        )
        return id
    }

    private fun shownWord(id: Int): String {
        val root = shadowOf(manager).getViewFor(id)
        val single = root.findViewById<TextView>(R.id.word_single)
        val multi = root.findViewById<TextView>(R.id.word_multi)
        return (if (single.visibility == View.VISIBLE) single else multi).text.toString()
    }

    @Test fun `biblioteca vazia mostra convite`() = runBlocking {
        val id = place(IsolatedWordWidget::class.java)
        app.container.widgetUpdater.refresh(id, Advance.FORCE)
        assertEquals(context.getString(R.string.widget_empty_library), shownWord(id))
    }

    @Test fun `modo principal mostra apenas a palavra e avanca`() = runBlocking {
        val repo = app.container.library
        listOf("Sehnsucht", "Komorebi", "Waldeinsamkeit", "Petrichor").forEach {
            repo.saveWord(WordDraft(text = it, definition = "definição de $it", translation = "tradução"))
        }
        val id = place(IsolatedWordWidget::class.java)
        val updater = app.container.widgetUpdater
        updater.refresh(id, Advance.FORCE)
        val first = shownWord(id)
        assertTrue(first in listOf("Sehnsucht", "Komorebi", "Waldeinsamkeit", "Petrichor"))

        // Nenhuma definição/tradução visível no estilo isolado.
        val root = shadowOf(manager).getViewFor(id)
        val texts = mutableListOf<String>()
        fun collect(v: View) {
            if (v is TextView && v.visibility == View.VISIBLE) texts += v.text.toString()
            if (v is android.view.ViewGroup) (0 until v.childCount).forEach { collect(v.getChildAt(it)) }
        }
        collect(root)
        assertEquals(listOf(first), texts)

        updater.refresh(id, Advance.FORCE)
        assertNotEquals(first, shownWord(id))

        // Sem avanço quando o intervalo não venceu.
        val current = shownWord(id)
        updater.refresh(id, Advance.IF_DUE)
        assertEquals(current, shownWord(id))
    }

    @Test fun `configuracao com filtro de favoritas e ordem sequencial`() = runBlocking {
        val repo = app.container.library
        repo.saveWord(WordDraft(text = "Alfa"))
        repo.saveWord(WordDraft(text = "Beta", favorite = true))
        repo.saveWord(WordDraft(text = "Gama", favorite = true))
        val id = place(EditorialWordWidget::class.java)
        val updater = app.container.widgetUpdater
        val cfg = updater.ensureConfig(id)
        assertEquals(WidgetStyle.EDITORIAL.key, cfg.style)
        updater.saveConfig(cfg.copy(favoritesOnly = true, order = WordOrder.SEQUENTIAL.key, theme = WidgetTheme.NOTURNO.key))
        val seen = mutableListOf(shownWord(id))
        updater.refresh(id, Advance.FORCE); seen += shownWord(id)
        updater.refresh(id, Advance.FORCE); seen += shownWord(id)
        assertTrue(seen.all { it == "Beta" || it == "Gama" })
        assertEquals(setOf("Beta", "Gama"), seen.toSet())
        // configuração persistida
        assertTrue(app.container.database.widgetConfigDao().get(id)!!.favoritesOnly)
    }

    @Test fun `trabalho periodico agendado e worker avanca`() = runBlocking {
        app.container.library.saveWord(WordDraft(text = "Um"))
        app.container.library.saveWord(WordDraft(text = "Dois"))
        val id = place(RotatingWordWidget::class.java)
        val updater = app.container.widgetUpdater
        updater.ensureSchedules()
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork("solomus-widget-$id").get()
        assertEquals(WorkInfo.State.ENQUEUED, infos.single().state)

        updater.refresh(id, Advance.FORCE)
        val before = shownWord(id)
        val dao = app.container.database.widgetConfigDao()
        dao.upsert(dao.get(id)!!.copy(lastAdvancedAt = 1))   // intervalo vencido
        val worker = TestListenableWorkerBuilder<WidgetUpdateWorker>(context)
            .setInputData(workDataOf(WidgetUpdateWorker.KEY_WIDGET_ID to id)).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertNotEquals(before, shownWord(id))
    }

    @Test fun `exclusao do widget limpa configuracao`() = runBlocking {
        val id = place(BotanicalWordWidget::class.java)
        val updater = app.container.widgetUpdater
        updater.ensureConfig(id)
        updater.onDeleted(intArrayOf(id))
        assertEquals(null, app.container.database.widgetConfigDao().get(id))
    }

    @Test fun `todos os estilos e temas inflam corretamente`() {
        val provider = ComponentName(context, IsolatedWordWidget::class.java)
        val content = WidgetContent.Word(1, "Waldeinsamkeit", "Alemão", "木漏れ日", "komorebi", "Nº 001", "1 / 3", "Natureza")
        for (style in WidgetStyle.entries) for (theme in WidgetTheme.entries) for (compact in listOf(true, false)) {
            val spec = WidgetRenderSpec(7, style, theme, showNumber = true, showNextButton = true, provider = provider)
            for (c in listOf(content, WidgetContent.EmptyLibrary, WidgetContent.EmptyFilter)) {
                val views = WidgetRenderer.build(context, spec, c, compact)
                val view = views.apply(context, FrameLayout(context))
                assertNotNull(view.findViewById(R.id.word_single))
            }
        }
    }
}
