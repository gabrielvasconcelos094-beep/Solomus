package com.solomus.app.ui

import android.content.ComponentName
import android.view.View
import android.widget.FrameLayout
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.solomus.app.SolomusApp
import com.solomus.app.data.repo.SampleLibrary
import com.solomus.app.data.settings.AppSettings
import com.solomus.app.data.settings.LibraryView
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.WidgetTheme
import com.solomus.app.ui.collections.CollectionDetailScreen
import com.solomus.app.ui.collections.CollectionsScreen
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.contemplative.ContemplativeScreen
import com.solomus.app.ui.daily.DailyWordScreen
import com.solomus.app.ui.editor.WordEditorScreen
import com.solomus.app.ui.home.HomeScreen
import com.solomus.app.ui.library.LibraryScreen
import com.solomus.app.ui.settings.AboutScreen
import com.solomus.app.ui.settings.AppearanceSettings
import com.solomus.app.ui.settings.SettingsScreen
import com.solomus.app.ui.settings.WidgetSettings
import com.solomus.app.ui.stats.StatsScreen
import com.solomus.app.ui.theme.SolomusTheme
import com.solomus.app.ui.word.WordDetailScreen
import com.solomus.app.widget.IsolatedWordWidget
import com.solomus.app.widget.WidgetContent
import com.solomus.app.widget.WidgetRenderSpec
import com.solomus.app.widget.WidgetRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Capturas das telas com dados reais (as palavras de exemplo). Geradas com
 * `./gradlew recordRoborazziDebug` em app/build/outputs/roborazzi; servem para revisão visual.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<SolomusApp>()

    private fun seed(): Map<String, Long> = runBlocking {
        val repo = app.container.library
        if (app.container.database.wordDao().count() == 0) SampleLibrary.install(repo)
        app.container.database.wordDao().getAll().associate { it.text to it.id }
    }

    @Composable
    private fun Frame(settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
        SolomusTheme(settings) {
            val scope = rememberCoroutineScope()
            val actions = remember { AppActions(app.container, SnackbarHostState(), scope) {} }
            CompositionLocalProvider(LocalActions provides actions) {
                Box(Modifier.fillMaxSize().notebookPage()) { content() }
            }
        }
    }

    private fun shoot(name: String, waitFor: String? = null, settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
        compose.setContent { Frame(settings, content) }
        if (waitFor != null) {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(waitFor, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val pad = PaddingValues()

    @Test fun home() { seed(); shoot("01_home", "Em destaque") { HomeScreen(pad, {}, {}, {}, {}, {}, {}) } }
    @Test fun homeEmpty() = shoot("01b_home_vazia", "caderno está em branco") { HomeScreen(pad, {}, {}, {}, {}, {}, {}) }
    @Test fun homeDark() {
        seed(); shoot("01c_home_noturno", "Em destaque", AppSettings(theme = ThemeKey.NOTURNO)) { HomeScreen(pad, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun library() {
        seed(); runBlocking { app.container.settings.setLibraryView(LibraryView.LIST) }
        shoot("02_biblioteca_lista", "Komorebi") { LibraryScreen(pad, {}, {}) }
    }
    @Test fun libraryGrid() {
        seed(); runBlocking { app.container.settings.setLibraryView(LibraryView.GRID) }
        shoot("03_biblioteca_grade", "Komorebi") { LibraryScreen(pad, {}, {}) }
    }
    @Test fun word() {
        val ids = seed()
        shoot("04_ficha", "REGISTRO") { WordDetailScreen(ids.getValue("Komorebi"), {}, {}, {}, {}) }
    }
    @Test fun wordTerracota() {
        val ids = seed()
        shoot("04b_ficha_terracota", "REGISTRO", AppSettings(theme = ThemeKey.TERRACOTA)) { WordDetailScreen(ids.getValue("Sehnsucht"), {}, {}, {}, {}) }
    }
    @Test fun collections() { seed(); shoot("05_colecoes", "natureza") { CollectionsScreen(pad) {} } }
    @Test fun collectionDetail() {
        seed()
        val id = runBlocking { app.container.database.collectionDao().getAll().first().id }
        shoot("06_colecao", "Waldeinsamkeit") { CollectionDetailScreen(id, {}, {}, {}) }
    }
    @Test fun daily() { seed(); shoot("07_palavra_do_dia", "abrir a ficha") { DailyWordScreen(pad, {}, {}) } }
    @Test fun contemplative() { seed(); shoot("08_contemplativo", "—") { ContemplativeScreen(null, {}, {}) } }
    @Test fun stats() { seed(); shoot("09_estatisticas", "Por idioma") { StatsScreen({}, {}) } }
    @Test fun settings() = shoot("10_ajustes", "Aparência") { SettingsScreen(pad, {}, {}) }
    @Test fun appearance() = shoot("11_aparencia", "Papel antigo") { AppearanceSettings {} }
    @Test fun widgetSettings() { seed(); shoot("12_widget_ajustes", "Modelo") { WidgetSettings {} } }
    @Test fun about() = shoot("13_sobre", "Angelopoulos") { AboutScreen {} }
    @Test fun editor() = shoot("14_editor", "Palavra") { WordEditorScreen(null, "Hiraeth", null, {}, {}) }

    @Test fun homeKraft() { seed(); shoot("01d_home_kraft", "Em destaque", AppSettings(theme = ThemeKey.KRAFT, pageStyle = com.solomus.app.data.settings.PageStyle.GRID)) { HomeScreen(pad, {}, {}, {}, {}, {}, {}) } }
    @Test fun wordViagem() {
        val ids = seed()
        shoot("04c_ficha_viagem", "REGISTRO", AppSettings(theme = ThemeKey.VIAGEM, pageStyle = com.solomus.app.data.settings.PageStyle.RULED)) {
            WordDetailScreen(ids.getValue("Meraki"), {}, {}, {}, {})
        }
    }

    private val richDefinition = "Anseio **profundo** e melancólico por algo ==distante ou inalcançável==.\n" +
        "1. Saudade de um lugar que talvez {terracota:nunca tenha existido}.\n" +
        "2. Desejo *indefinido* de outra vida possível.\n" +
        "- Em __Goethe__ e nos românticos, o anseio é quase uma {azul:vocação}."

    private fun formatSehnsucht(ids: Map<String, Long>) = runBlocking {
        val repo = app.container.library
        repo.saveWord(repo.draftFor(ids.getValue("Sehnsucht"))!!.copy(definition = richDefinition))
    }

    @Test fun richDetail() {
        val ids = seed(); formatSehnsucht(ids)
        shoot("19_definicao_formatada", "REGISTRO") { WordDetailScreen(ids.getValue("Sehnsucht"), {}, {}, {}, {}) }
    }

    @Config(qualifiers = "w393dp-h1500dp-xxhdpi")
    @Test fun richEditor() {
        val ids = seed(); formatSehnsucht(ids)
        shoot("20_editor_formatacao", "Selecione um trecho") { WordEditorScreen(ids.getValue("Sehnsucht"), null, null, {}, {}) }
    }

    /** Cartão de compartilhamento e PDF, gravados como arquivos para revisão. */
    @Test fun shareOutputs() {
        val ids = seed()
        runBlocking {
            val repo = app.container.library
            val w = repo.getWordFull(ids.getValue("Komorebi"))!!
            repo.saveWord(repo.draftFor(w.word.id)!!.copy(
                definition = "A **luz do sol** que se filtra através das ==folhas das árvores==.\n1. Os feixes que atravessam a copa.\n2. As {musgo:manchas de luz} no chão da floresta.",
                note = "Lembrar da tarde no parque, com a luz atravessando os bordos.",
                example = "O komorebi desenhava manchas de luz no caminho.",
                foundSentence = "木漏れ日が美しい。", source = "conversa em Kyoto",
            ))
            val full = repo.getWordFull(w.word.id)!!
            val relations = app.container.library.observeRelations(w.word.id).first()
            val card = app.container.shareCards.render(
                com.solomus.app.share.ShareCardContent(
                    full.word.text, full.language?.name, full.word.originalScript, full.word.ipa, full.word.definition,
                    full.word.translation, "Nº 001", true, full.language?.code, full.word.createdAt, full.word.id,
                ),
                ThemeKey.CADERNO,
            )
            java.io.File("build/outputs/roborazzi").mkdirs()
            java.io.FileOutputStream("build/outputs/roborazzi/16_cartao.png").use { card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            // Páginas do PDF desenhadas em bitmaps (o Robolectric não tem PdfDocument nativo).
            fun bitmapSink(prefix: String) = object : com.solomus.app.share.WordPdfRenderer.PageSink {
                var bmp: android.graphics.Bitmap? = null
                var n = 0
                override fun begin(number: Int, width: Int, height: Int): android.graphics.Canvas {
                    n = number
                    bmp = android.graphics.Bitmap.createBitmap(width * 3, height * 3, android.graphics.Bitmap.Config.ARGB_8888)
                    return android.graphics.Canvas(bmp!!).apply { scale(3f, 3f) }
                }
                override fun end() {
                    java.io.FileOutputStream("build/outputs/roborazzi/${prefix}_p$n.png").use { bmp!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                override fun finish(file: java.io.File) = file
            }
            app.container.pdf.sinkFactory = { bitmapSink("17_ficha") }
            val pdf = app.container.pdf.renderWord(full, relations, 1, ThemeKey.CADERNO)
            val col = app.container.database.collectionDao().getAll().first()
            val words = app.container.database.wordDao().getAllFull().filter { f -> f.collections.any { it.id == col.id } }
            app.container.pdf.sinkFactory = { bitmapSink("18_colecao") }
            app.container.pdf.renderCollection(col, 1, words, emptyMap(), ThemeKey.CADERNO)
        }
    }

    /** Renderiza os RemoteViews reais dos widgets, nos tamanhos típicos da tela inicial. */
    @Config(sdk = [30])
    @Test fun widgets() {
        val activity = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        val context = activity
        val provider = ComponentName(context, IsolatedWordWidget::class.java)
        val word = WidgetContent.Word(1, "Waldeinsamkeit", "Alemão", null, null, "Nº 002", "2 / 6", "Palavras da natureza")
        val ko = WidgetContent.Word(2, "Komorebi", "Japonês", "木漏れ日", "komorebi", "Nº 001", "1 / 6", "Palavras da natureza")
        val root = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(0xFF6F7F64.toInt())
            setPadding(24, 24, 24, 24)
        }
        val combos = listOf(
            Triple(WidgetStyle.ISOLATED, WidgetTheme.CADERNO, ko),
            Triple(WidgetStyle.ISOLATED, WidgetTheme.CLEAR_LIGHT, word),
            Triple(WidgetStyle.EDITORIAL, WidgetTheme.CADERNO, ko),
            Triple(WidgetStyle.EDITORIAL, WidgetTheme.KRAFT, word),
            Triple(WidgetStyle.ROTATING, WidgetTheme.NOTURNO, word),
            Triple(WidgetStyle.BOTANICAL, WidgetTheme.VIAGEM, ko),
        )
        val density = context.resources.displayMetrics.density
        combos.forEach { (style, theme, content) ->
            val spec = WidgetRenderSpec(1, style, theme, showNumber = true, showNextButton = true, provider = provider)
            val holder = FrameLayout(context)
            val v: View = WidgetRenderer.build(context, spec, content, compactHint = false).apply(context, holder)
            holder.addView(v)
            val (w, h) = when (style) {
                WidgetStyle.ISOLATED -> 200 to 64
                WidgetStyle.EDITORIAL, WidgetStyle.ROTATING -> 290 to 80
                WidgetStyle.BOTANICAL -> 150 to 150
            }
            root.addView(holder, android.widget.LinearLayout.LayoutParams((w * density).toInt(), (h * density).toInt()).apply { bottomMargin = (14 * density).toInt() })
        }
        activity.setContentView(root)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        root.captureRoboImage("build/outputs/roborazzi/15_widgets.png")
    }
}
