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
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

    /** “Fotografia” sintética: céu, sol filtrado por folhas e colinas — para testar as molduras. */
    private fun syntheticPhoto(w: Int, h: Int, seed: Int, plate: Boolean = false): java.io.File {
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        if (plate) {
            c.drawColor(0xFFF1EADB.toInt())
            paint.color = 0xFF3B3A30.toInt(); paint.style = android.graphics.Paint.Style.STROKE; paint.strokeWidth = 4f
            for (i in 0 until 30) c.drawLine(w * 0.2f + i * 12f, h * 0.9f, w * 0.5f + i * 6f, h * 0.15f + (i % 5) * 20f, paint)
            paint.style = android.graphics.Paint.Style.FILL; paint.color = 0x55507A8A
            c.drawCircle(w * 0.55f, h * 0.35f, h * 0.22f, paint)
        } else {
            paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFFF3D9A4.toInt(), 0xFF6E8F5A.toInt(), android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
            paint.color = 0xCCFFF6D8.toInt(); c.drawCircle(w * 0.7f, h * 0.3f, h * 0.12f, paint)
            val r = kotlin.random.Random(seed)
            repeat(260) {
                paint.color = listOf(0x993E5A2E, 0x88597A3A, 0x7726401E).random(r).toInt()
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.55f, 6f + r.nextFloat() * 26f, paint)
            }
            paint.color = 0xFF41582F.toInt()
            c.drawOval(-w * 0.2f, h * 0.72f, w * 0.7f, h * 1.3f, paint)
            paint.color = 0xFF55703C.toInt()
            c.drawOval(w * 0.3f, h * 0.78f, w * 1.3f, h * 1.4f, paint)
        }
        val f = java.io.File(app.cacheDir, "synthetic-$seed.jpg")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
        return f
    }

    private fun seed(): Map<String, Long> = runBlocking {
        val repo = app.container.library
        if (app.container.database.wordDao().count() == 0) {
            SampleLibrary.install(repo)
            val ids = app.container.database.wordDao().getAll().associate { it.text to it.id }
            val photo = app.container.images.adopt(syntheticPhoto(1200, 900, 3))
            repo.saveWord(repo.draftFor(ids.getValue("Komorebi"))!!.copy(
                image = com.solomus.app.domain.WordImage(photo.file, photo.width, photo.height, "parque Ueno, outono"),
            ))
            val photo2 = app.container.images.adopt(syntheticPhoto(900, 1100, 5))
            repo.saveWord(repo.draftFor(ids.getValue("Waldeinsamkeit"))!!.copy(
                image = com.solomus.app.domain.WordImage(photo2.file, photo2.width, photo2.height, "Floresta Negra"),
            ))
            val plate = app.container.images.adopt(syntheticPhoto(1000, 800, 7, plate = true))
            repo.saveWord(repo.draftFor(ids.getValue("Petrichor"))!!.copy(
                image = com.solomus.app.domain.WordImage(plate.file, plate.width, plate.height, "chuva sobre a terra", com.solomus.app.domain.ImageFrame.PLATE),
            ))
        }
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
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    @Test fun about() = shoot("13_sobre", "Antonio Gabriel") { AboutScreen {} }

    // ---------------------------------------------------------------- 1.4: organização, árabe, imagem ausente

    private fun organizer(name: String, tab: String?, waitFor: String) {
        seed()
        runBlocking {
            val org = app.container.organizer
            org.saveCategory(app.container.database.categoryDao().findByName("natureza")?.id, "natureza", "moss", "fern")
            org.saveCategory(null, "Sons", "rose", "moon")
            org.saveRelationType(null, "Rima")
        }
        compose.setContent { Frame { com.solomus.app.ui.settings.OrganizerScreen {} } }
        if (tab != null) {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(tab)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasText(tab)).performClick()
        }
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(waitFor, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    @Test fun organizerLanguages() = organizer("30_organizar_idiomas", null, "Japonês")
    @Test fun organizerCategories() = organizer("31_organizar_categorias", "Categorias", "Sons")
    @Test fun organizerChapters() = organizer("32_organizar_capitulos", "Capítulos", "natureza")
    @Test fun organizerRelations() = organizer("33_organizar_relacoes", "Relações", "Rima")

    @Test fun arabicWord() {
        seed()
        val id = runBlocking {
            val lib = app.container.library
            val ar = app.container.database.languageDao().findByName("Árabe")?.id ?: lib.addLanguage("Árabe", "ar")
            lib.saveWord(
                com.solomus.app.domain.WordDraft(
                    text = "kitāb", languageId = ar, originalScript = "كِتَاب", transliteration = "kitāb", ipa = "kiˈtaːb",
                    translation = "livro", definition = "Conjunto de folhas escritas, reunidas e encadernadas. Da raiz **ك ت ب** (k-t-b), *escrever*.",
                    example = "قرأتُ الكتابَ في ليلة واحدة.",
                ),
            )
        }
        shoot("34_ficha_arabe", "REGISTRO") { WordDetailScreen(id, {}, {}, {}, {}) }
    }

    @Config(qualifiers = "w393dp-h1300dp-xxhdpi")
    @Test fun missingImage() {
        val ids = seed()
        runBlocking {
            val w = app.container.database.wordDao().getById(ids.getValue("Komorebi"))!!
            app.container.images.file(w.imageFile!!).delete()
        }
        shoot("35_imagem_ausente", "não encontrada") { WordDetailScreen(ids.getValue("Komorebi"), {}, {}, {}, {}) }
    }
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

    @Config(qualifiers = "w393dp-h1300dp-xxhdpi")
    @Test fun wordWithImage() {
        val ids = seed()
        shoot("21_ficha_com_imagem", "REGISTRO") { WordDetailScreen(ids.getValue("Komorebi"), {}, {}, {}, {}) }
    }

    @Test fun chapterCovers() = shoot("22_capas") {
        androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
            com.solomus.app.ui.components.ChapterCover("Palavras do tempo", "Horas, estações e esperas.", "peach", "hourglass", 3, compact = true, footer = "12 palavras")
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                com.solomus.app.ui.components.ChapterCover("Mar", null, "sea", "shell", 4, Modifier.weight(1f), compact = true, footer = "7 palavras")
                com.solomus.app.ui.components.ChapterCover("Cartas", null, "rust", "envelope", 5, Modifier.weight(1f), compact = true, footer = "3 palavras")
            }
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                com.solomus.app.ui.components.ChapterCover("Noites", null, "lilac", "lantern", 6, Modifier.weight(1f), compact = true, footer = "5 palavras")
                com.solomus.app.ui.components.ChapterCover("Bosque", null, "pine", "mushroom", 7, Modifier.weight(1f), compact = true, footer = "9 palavras")
            }
        }
    }

    @Config(qualifiers = "w393dp-h2400dp-xxhdpi")
    @Test fun editorImage() {
        val ids = seed()
        shoot("23_editor_imagem", "Moldura") { WordEditorScreen(ids.getValue("Komorebi"), null, null, {}, {}) }
    }

    @Test fun bookPages() {
        seed()
        runBlocking {
            val c = app.container
            fun sink(prefix: String) = object : com.solomus.app.share.WordPdfRenderer.PageSink {
                var bmp: android.graphics.Bitmap? = null
                var n = 0
                override fun begin(number: Int, width: Int, height: Int): android.graphics.Canvas {
                    n = number
                    bmp = android.graphics.Bitmap.createBitmap(width * 2, height * 2, android.graphics.Bitmap.Config.ARGB_8888)
                    return android.graphics.Canvas(bmp!!).apply { scale(2f, 2f) }
                }
                override fun end() {
                    java.io.FileOutputStream("build/outputs/roborazzi/${prefix}_p$n.png").use { bmp!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                override fun finish(file: java.io.File) = file
            }
            c.pdf.sinkFactory = { sink("24_livro") }
            val chapters = com.solomus.app.share.BookAssembler.chapters(c.database.collectionDao().getAll(), c.database.wordDao().getAllFull(), true)
            c.pdf.renderBook(
                com.solomus.app.share.BookSpec("Caderno de palavras", "recolhidas pelo caminho", "Gabriel"),
                chapters, c.library.observeCatalogNumbers().first(),
            )
        }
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
                    com.solomus.app.domain.WordDisplay.headword(full.word.text, full.word.originalScript), full.language?.name,
                    com.solomus.app.domain.WordDisplay.romanization(full.word.text, full.word.originalScript, full.word.transliteration),
                    full.word.ipa, full.word.definition,
                    full.word.translation, "Nº 001", true, full.language?.code, full.word.createdAt, full.word.id,
                    full.word.imageFile, full.word.imageCaption,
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
