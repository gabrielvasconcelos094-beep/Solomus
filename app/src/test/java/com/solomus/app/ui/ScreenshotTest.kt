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
import com.solomus.app.ui.components.paper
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
                Box(Modifier.fillMaxSize().paper()) { content() }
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
    @Test fun library() { seed(); shoot("02_biblioteca_lista", "Komorebi") { LibraryScreen(pad, {}, {}) } }
    @Test fun libraryGrid() {
        seed(); runBlocking { app.container.settings.setLibraryView(LibraryView.GRID) }
        shoot("03_biblioteca_grade", "Komorebi") { LibraryScreen(pad, {}, {}) }
    }
    @Test fun word() {
        val ids = seed()
        shoot("04_ficha", "HERBARIUM") { WordDetailScreen(ids.getValue("Komorebi"), {}, {}, {}, {}) }
    }
    @Test fun wordTerracota() {
        val ids = seed()
        shoot("04b_ficha_terracota", "HERBARIUM", AppSettings(theme = ThemeKey.TERRACOTA)) { WordDetailScreen(ids.getValue("Sehnsucht"), {}, {}, {}, {}) }
    }
    @Test fun collections() { seed(); shoot("05_colecoes", "natureza") { CollectionsScreen(pad) {} } }
    @Test fun collectionDetail() {
        seed()
        val id = runBlocking { app.container.database.collectionDao().getAll().first().id }
        shoot("06_colecao", "Waldeinsamkeit") { CollectionDetailScreen(id, {}, {}, {}) }
    }
    @Test fun daily() { seed(); shoot("07_palavra_do_dia", "abrir a ficha") { DailyWordScreen(pad, {}, {}) } }
    @Test fun contemplative() { seed(); shoot("08_contemplativo", "/") { ContemplativeScreen(null, {}, {}) } }
    @Test fun stats() { seed(); shoot("09_estatisticas", "Por idioma") { StatsScreen({}, {}) } }
    @Test fun settings() = shoot("10_ajustes", "Aparência") { SettingsScreen(pad, {}, {}) }
    @Test fun appearance() = shoot("11_aparencia", "Papel antigo") { AppearanceSettings {} }
    @Test fun widgetSettings() { seed(); shoot("12_widget_ajustes", "Modelo") { WidgetSettings {} } }
    @Test fun about() = shoot("13_sobre", "Angelopoulos") { AboutScreen {} }
    @Test fun editor() = shoot("14_editor", "Palavra") { WordEditorScreen(null, "Hiraeth", null, {}, {}) }

    /** Renderiza os RemoteViews reais dos widgets lado a lado, sobre um "papel de parede". */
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
            Triple(WidgetStyle.ISOLATED, WidgetTheme.HERBARIO, ko),
            Triple(WidgetStyle.ISOLATED, WidgetTheme.CLEAR_LIGHT, word),
            Triple(WidgetStyle.EDITORIAL, WidgetTheme.PAPEL, ko),
            Triple(WidgetStyle.ROTATING, WidgetTheme.NOTURNO, word),
            Triple(WidgetStyle.BOTANICAL, WidgetTheme.TERRACOTA, ko),
        )
        val density = context.resources.displayMetrics.density
        combos.forEach { (style, theme, content) ->
            val spec = WidgetRenderSpec(1, style, theme, showNumber = true, showNextButton = true, provider = provider)
            val holder = FrameLayout(context)
            val v: View = WidgetRenderer.build(context, spec, content, compactHint = false).apply(context, holder)
            holder.addView(v)
            val h = if (style == WidgetStyle.ISOLATED) 90 else 150
            root.addView(holder, android.widget.LinearLayout.LayoutParams((330 * density).toInt(), (h * density).toInt()).apply { bottomMargin = (14 * density).toInt() })
        }
        activity.setContentView(root)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        root.captureRoboImage("build/outputs/roborazzi/15_widgets.png")
    }
}
