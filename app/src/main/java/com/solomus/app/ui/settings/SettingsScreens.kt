package com.solomus.app.ui.settings

import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.ui.text.style.TextAlign
import android.net.Uri
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.BuildConfig
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.settings.AppSettings
import com.solomus.app.data.settings.CardStyle
import com.solomus.app.data.settings.DarkMode
import com.solomus.app.data.settings.FontChoice
import com.solomus.app.data.settings.LibraryView
import com.solomus.app.data.settings.PageStyle
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.intervalLabel
import com.solomus.app.domain.LibrarySort
import com.solomus.app.tts.EngineInfo
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.FolioHeader
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.OrnamentDivider
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.theme.Fonts
import com.solomus.app.ui.theme.Palettes
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.ui.widgetconfig.WidgetConfigForm
import com.solomus.app.ui.widgetconfig.WidgetForm
import com.solomus.app.widget.BotanicalWordWidget
import com.solomus.app.widget.EditorialWordWidget
import com.solomus.app.widget.IsolatedWordWidget
import com.solomus.app.widget.RotatingWordWidget
import com.solomus.app.widget.WidgetConfigActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class SettingsPage(val route: String, val title: String, val subtitle: String, val icon: ImageVector) {
    APPEARANCE("settings/appearance", "Aparência", "Tema, paleta, tipografia, cartões", Icons.Outlined.Palette),
    WIDGET("settings/widget", "Widget", "Modelo, intervalo, filtros, aparência", Icons.Outlined.Widgets),
    LIBRARY("settings/library", "Biblioteca", "Ordenação, visualização, favoritas", Icons.AutoMirrored.Outlined.MenuBook),
    ORGANIZE("settings/organize", "Organizar a biblioteca", "Idiomas, categorias, capítulos e tipos de relação", Icons.Outlined.Category),
    AUDIO("settings/audio", "Áudio", "Pronúncia e síntese de voz", Icons.AutoMirrored.Outlined.VolumeUp),
    DATA("settings/data", "Dados", "Backup, exportação, importação, restauração", Icons.Outlined.Inventory2),
    ABOUT("settings/about", "Sobre o Solomus", "A origem do nome, créditos e versão", Icons.Outlined.Info),
}

@Composable
fun SettingsScreen(contentPadding: PaddingValues, open: (String) -> Unit, openStats: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
            .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
    ) {
        Spacer(Modifier.statusBarsPadding().height(18.dp))
        FolioHeader("Ajustes", "Configurações", subtitle = "Como o caderno se apresenta e se comporta.", art = Botanical.COMPASS)
        Spacer(Modifier.height(20.dp))
        HairLine(Modifier.fillMaxWidth(), color = p.ink.copy(alpha = 0.5f))
        SettingsPage.entries.forEach { page -> NavRow(page.icon, page.title, page.subtitle) { open(page.route) } }
        NavRow(Icons.Outlined.BarChart, "Estatísticas", "Um retrato discreto da coleção", openStats)
        Spacer(Modifier.height(30.dp))
        Text("Solomus ${BuildConfig.VERSION_NAME}", style = t.metaSmall, color = p.inkFaint)
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Solomus.type.wordSmall, color = p.ink)
            Text(subtitle, style = Solomus.type.metaSmall, color = p.inkFaint)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = p.inkFaint)
    }
    HairLine(Modifier.fillMaxWidth())
}

/** Moldura das subpáginas de configuração. */
@Composable
fun SettingsSubpage(title: String, eyebrow: String = "Ajustes", onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().notebookPage()) {
        Row(Modifier.statusBarsPadding().padding(8.dp)) { RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onBack) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding()) {
            FolioHeader(eyebrow, title)
            Spacer(Modifier.height(22.dp))
            content()
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
fun ToggleSetting(title: String, value: Boolean, description: String? = null, onChange: (Boolean) -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!value) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Solomus.type.meta, color = p.ink)
            description?.let { Text(it, style = Solomus.type.metaSmall, color = p.inkFaint) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(value, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
    }
}

@Composable
private fun rememberSettings(): AppSettings {
    val container = LocalActions.current.container
    val s by container.settings.settings.collectAsState(initial = null)
    return s ?: AppSettings()
}

// ------------------------------------------------------------------ Aparência

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettings(onBack: () -> Unit) {
    val repo = LocalActions.current.container.settings
    val s = rememberSettings()
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    SettingsSubpage("Aparência", onBack = onBack) {
        SectionLabel("Tema")
        Spacer(Modifier.height(12.dp))
        ThemeKey.entries.forEach { key ->
            val pal = Palettes.of(key)
            val selected = s.theme == key
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                    .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.rule, RoundedCornerShape(14.dp))
                    .background(pal.paper)
                    .clickable(role = Role.RadioButton) { scope.launch { repo.setTheme(key) } }
                    .semantics(mergeDescendants = true) { contentDescription = key.label + if (selected) ", selecionado" else "" }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(key.label, fontFamily = Fonts.Cormorant, fontSize = 24.sp, color = pal.ink)
                    Text(key.description, style = t.metaSmall, color = pal.inkSoft)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(pal.accent, pal.secondary, pal.botanical, pal.paperDeep).forEach {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(it).border(1.dp, pal.rule, CircleShape))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Folha do caderno")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageStyle.entries.forEach { ps -> PageSwatch(ps, s.pageStyle == ps) { scope.launch { repo.setPageStyle(ps) } } }
        }
        Spacer(Modifier.height(8.dp))
        ToggleSetting("Margem de caderno", s.marginLine, "Linha dupla de lápis à esquerda das páginas") { v -> scope.launch { repo.setMarginLine(v) } }
        ToggleSetting("Anotações à mão", s.handwriting, "Datas, números e notas pessoais em letra manuscrita") { v -> scope.launch { repo.setHandwriting(v) } }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Modo claro e escuro")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DarkMode.entries.forEach { m -> FilterPill(m.label, s.darkMode == m, { scope.launch { repo.setDarkMode(m) } }) }
        }
        Spacer(Modifier.height(6.dp))
        Text("No modo escuro, o caderno usa o tema Noturno.", style = t.metaSmall, color = p.inkFaint)
        Spacer(Modifier.height(22.dp))
        SectionLabel("Tipografia das palavras")
        FontChoice.entries.forEach { f ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { scope.launch { repo.setFont(f) } }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Sehnsucht", fontSize = 30.sp, color = if (s.font == f) p.ink else p.inkSoft,
                        fontFamily = when (f) {
                            FontChoice.CORMORANT -> Fonts.Cormorant
                            FontChoice.GARAMOND -> Fonts.Garamond
                            FontChoice.SYSTEM_SERIF -> androidx.compose.ui.text.font.FontFamily.Serif
                        },
                    )
                    Text("${f.label} — ${f.description}", style = t.metaSmall, color = p.inkFaint)
                }
                if (s.font == f) Box(Modifier.size(10.dp).clip(CircleShape).background(p.accent))
            }
            HairLine(Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Aparência dos cartões")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardStyle.entries.forEach { c -> FilterPill(c.label, s.cardStyle == c, { scope.launch { repo.setCardStyle(c) } }) }
        }
        Spacer(Modifier.height(6.dp))
        Text(s.cardStyle.description, style = t.metaSmall, color = p.inkFaint)
        Spacer(Modifier.height(14.dp))
        ToggleSetting("Textura de papel", s.paperTexture, "Grão muito sutil no fundo das páginas") { v -> scope.launch { repo.setPaperTexture(v) } }
        ToggleSetting("Ilustrações botânicas", s.ornaments, "Ramos, folhas e flores ao longo das páginas") { v -> scope.launch { repo.setOrnaments(v) } }
    }
}

/** Amostra de folha: lisa, pontilhada, pautada ou quadriculada. */
@Composable
private fun PageSwatch(style: PageStyle, selected: Boolean, onClick: () -> Unit) {
    val p = Solomus.palette
    Column(
        Modifier.width(72.dp).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Folha ${style.label.lowercase()}" + if (selected) ", selecionada" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Canvas(
            Modifier.size(64.dp, 80.dp).clip(RoundedCornerShape(3.dp)).background(p.surfaceRaised)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.rule, RoundedCornerShape(3.dp)),
        ) {
            val step = 9.dp.toPx()
            val c = p.lines
            when (style) {
                PageStyle.PLAIN -> Unit
                PageStyle.DOTTED -> {
                    var y = step; while (y < size.height) { var x = step * 0.7f; while (x < size.width) { drawCircle(c, 1.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y)); x += step }; y += step }
                }
                PageStyle.RULED -> { var y = step * 1.4f; while (y < size.height) { drawLine(c, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f); y += step * 1.3f } }
                PageStyle.GRID -> {
                    var y = step * 0.5f; while (y < size.height) { drawLine(c, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f); y += step }
                    var x = step * 0.5f; while (x < size.width) { drawLine(c, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1f); x += step }
                }
            }
            drawLine(p.margin.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(12.dp.toPx(), 0f), androidx.compose.ui.geometry.Offset(12.dp.toPx(), size.height), 1.2f)
        }
        Spacer(Modifier.height(4.dp))
        Text(style.label, style = Solomus.type.metaSmall, color = if (selected) p.ink else p.inkFaint)
    }
}

// ------------------------------------------------------------------ Widget

@Composable
fun WidgetSettings(onBack: () -> Unit) {
    val actions = LocalActions.current
    val c = actions.container
    val s = rememberSettings()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val p = Solomus.palette
    val t = Solomus.type
    val languages by c.library.observeLanguages().collectAsState(initial = emptyList())
    val collections by c.library.observeCollections().collectAsState(initial = emptyList())
    val configs by c.database.widgetConfigDao().observeAll().collectAsState(initial = emptyList())
    val words by c.library.observeWords().collectAsState(initial = emptyList())
    var placed by remember { mutableStateOf(listOf<Int>()) }
    LaunchedEffect(configs) { placed = c.widgetUpdater.allWidgetIds() }

    SettingsSubpage("Widget", onBack = onBack) {
        Text(
            "O Solomus oferece quatro widgets para a tela inicial. Toque e segure um espaço vazio da tela inicial, " +
                "escolha “Widgets” e procure por Solomus — ou use os botões abaixo.",
            style = t.bodySmall, color = p.inkSoft,
        )
        Spacer(Modifier.height(16.dp))
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    WidgetStyle.ISOLATED to IsolatedWordWidget::class.java,
                    WidgetStyle.EDITORIAL to EditorialWordWidget::class.java,
                    WidgetStyle.ROTATING to RotatingWordWidget::class.java,
                    WidgetStyle.BOTANICAL to BotanicalWordWidget::class.java,
                ).forEach { (style, cls) ->
                    GhostButton("+ ${style.label}", {
                        manager.requestPinAppWidget(ComponentName(context, cls), null, null)
                    })
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (placed.isNotEmpty()) {
            SectionLabel("Na sua tela inicial")
            placed.forEach { id ->
                val cfg = configs.firstOrNull { it.widgetId == id }
                val style = WidgetStyle.fromKey(cfg?.style)
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        context.startActivity(
                            Intent(context, WidgetConfigActivity::class.java)
                                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE),
                        )
                    }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(style.label, style = t.wordSmall, color = p.ink)
                        Text(
                            listOfNotNull(cfg?.let { intervalLabel(it.intervalMinutes) }, words.firstOrNull { it.word.id == cfg?.currentWordId }?.word?.text?.let { "mostrando “$it”" })
                                .joinToString(" · "),
                            style = t.metaSmall, color = p.inkFaint,
                        )
                    }
                    Text("ajustar", style = t.metaSmall, color = p.accent)
                }
                HairLine(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(26.dp))
        }

        SectionLabel("Padrão para novos widgets")
        Spacer(Modifier.height(14.dp))
        val sample = words.firstOrNull()
        WidgetConfigForm(
            form = WidgetForm.from(s.widgetDefaults),
            onChange = { f -> scope.launch { c.settings.setWidgetDefaults(f.toDefaults()) } },
            languages = languages, collections = collections,
            sampleWord = sample?.word?.text ?: "Komorebi", sampleLanguage = sample?.language?.name ?: "Japonês",
        )
    }
}

// ------------------------------------------------------------------ Biblioteca

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibrarySettings(onBack: () -> Unit, openOrganizer: () -> Unit = {}) {
    val actions = LocalActions.current
    val repo = actions.container.settings
    val lib = actions.container.library
    val s = rememberSettings()
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    SettingsSubpage("Biblioteca", onBack = onBack) {
        SectionLabel("Ordenação padrão")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LibrarySort.entries.forEach { o -> FilterPill(o.label, s.librarySort == o, { scope.launch { repo.setLibrarySort(o) } }) }
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Visualização")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Lista editorial", s.libraryView == LibraryView.LIST, { scope.launch { repo.setLibraryView(LibraryView.LIST) } })
            FilterPill("Grade de cartões", s.libraryView == LibraryView.GRID, { scope.launch { repo.setLibraryView(LibraryView.GRID) } })
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Favoritas")
        ToggleSetting("Favoritas primeiro", s.favoritesFirst, "Na biblioteca, as favoritas aparecem antes das demais") { v -> scope.launch { repo.setFavoritesFirst(v) } }
        ToggleSetting("Palavra do dia prefere favoritas", s.dailyPrefersFavorites, "Ainda assim sem repetições frequentes") { v -> scope.launch { repo.setDailyPrefersFavorites(v) } }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Idiomas, categorias e relações")
        Spacer(Modifier.height(8.dp))
        Text("Renomeie, reordene, crie ou exclua — sem perder nenhuma palavra.", style = t.bodySmall, color = p.inkSoft)
        Spacer(Modifier.height(10.dp))
        GhostButton("Organizar a biblioteca", { openOrganizer() }, icon = Icons.Outlined.Category)
    }
}

// ------------------------------------------------------------------ Áudio

@Composable
fun AudioSettings(onBack: () -> Unit) {
    val actions = LocalActions.current
    val c = actions.container
    val s = rememberSettings()
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    var engines by remember { mutableStateOf<List<EngineInfo>?>(null) }
    LaunchedEffect(Unit) { engines = c.pronunciation.engines() }
    SettingsSubpage("Áudio", onBack = onBack) {
        Text(
            "A pronúncia usa o mecanismo de síntese de voz do Android. Para funcionar sem internet, " +
                "as vozes de cada idioma precisam estar instaladas no aparelho. Algumas vozes dependem de conexão — nesses casos, o Solomus avisa.",
            style = t.bodySmall, color = p.inkSoft,
        )
        Spacer(Modifier.height(22.dp))
        SectionLabel("Velocidade da fala")
        Slider(
            s.speechRate, { v -> scope.launch { c.settings.setSpeechRate(v) } }, valueRange = 0.5f..1.5f, steps = 9,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.rule),
        )
        Text("%.1f×".format(s.speechRate), style = t.mono, color = p.inkFaint)
        Spacer(Modifier.height(16.dp))
        SectionLabel("Tom")
        Slider(
            s.speechPitch, { v -> scope.launch { c.settings.setSpeechPitch(v) } }, valueRange = 0.6f..1.4f, steps = 7,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.rule),
        )
        Text("%.1f".format(s.speechPitch), style = t.mono, color = p.inkFaint)
        Spacer(Modifier.height(16.dp))
        ToggleSetting("Pronunciar a grafia original", s.speakOriginalScript, "Quando houver (ex.: 木漏れ日 em vez de “komorebi”)") { v -> scope.launch { c.settings.setSpeakOriginalScript(v) } }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Mecanismo de síntese de voz")
        Spacer(Modifier.height(8.dp))
        val list = engines
        when {
            list == null -> Text("Consultando mecanismos…", style = t.metaSmall, color = p.inkFaint)
            list.isEmpty() -> Text("Nenhum mecanismo de voz encontrado neste aparelho. A pronúncia ficará indisponível, mas o restante do app funciona normalmente.", style = t.bodySmall, color = p.inkSoft)
            else -> {
                EngineRow("Padrão do sistema", s.ttsEngine == null) { scope.launch { c.settings.setTtsEngine(null) } }
                list.forEach { e -> EngineRow(e.label, s.ttsEngine == e.packageName) { scope.launch { c.settings.setTtsEngine(e.packageName) } } }
            }
        }
        Spacer(Modifier.height(20.dp))
        GhostButton("Testar: “Sehnsucht”", {
            scope.launch {
                val german = c.library.observeLanguages().first().firstOrNull { it.code == "de" }
                actions.speak(
                    com.solomus.app.data.db.WordEntity(uid = "test", text = "Sehnsucht", createdAt = 0, updatedAt = 0),
                    german,
                )
            }
        }, icon = Icons.AutoMirrored.Outlined.VolumeUp)
    }
}

@Composable
private fun EngineRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Solomus.type.meta, color = p.ink, modifier = Modifier.weight(1f))
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(p.accent))
    }
    HairLine(Modifier.fillMaxWidth())
}

// ------------------------------------------------------------------ Sobre

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(Modifier.fillMaxSize().notebookPage()) {
        Row(Modifier.statusBarsPadding().padding(8.dp)) { RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onBack) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BotanicalArt(Botanical.QUILL, 150.dp, alpha = 0.9f)
            Spacer(Modifier.height(16.dp))
            Text("Solomus", style = t.wordHero.copy(fontSize = 64.sp, fontStyle = FontStyle.Italic), color = p.ink)
            Text("caderno literário de palavras", style = t.titleItalic, color = p.inkSoft)
            Spacer(Modifier.height(26.dp))
            OrnamentDivider()
            Spacer(Modifier.height(26.dp))
            val body = t.body.copy(fontSize = 18.sp)
            Column(Modifier.fillMaxWidth()) {
                Text("Solomus nasceu da ideia de que as palavras são pequenas preciosidades que merecem ser preservadas.", style = body, color = p.ink)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Seu nome presta homenagem a Dionysios Solomos, poeta grego cuja figura é evocada em Eternidade e Um Dia (1998), " +
                        "de Theo Angelopoulos, cineasta profundamente admirado por quem idealizou este caderno.",
                    style = body, color = p.ink,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "No filme, surge a imagem de um poeta que percorre povoados recolhendo palavras da população, " +
                        "preservando as expressões que encontra pelo caminho e transformando esse trabalho de recolha em matéria poética.",
                    style = body, color = p.ink,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Inspirado por essa imagem, o Solomus propõe transformar a descoberta de palavras em uma forma de coleção pessoal. " +
                        "Como um herbário de palavras, cada registro guarda uma pequena descoberta: sua sonoridade, sua origem, " +
                        "seu significado e a memória de onde foi encontrada.",
                    style = body, color = p.ink,
                )
            }
            Spacer(Modifier.height(30.dp))
            OrnamentDivider()
            Spacer(Modifier.height(24.dp))
            // Assinatura de quem idealizou o caderno, como a dedicatória de um livro.
            val context = LocalContext.current
            SmallCaps("Criação e desenvolvimento")
            Spacer(Modifier.height(10.dp))
            Text(
                ABOUT_CREATOR, style = t.wordSmall.copy(fontSize = 24.sp), color = p.ink,
                textAlign = TextAlign.Center,
            )
            Text("idealizou o Solomus", style = t.hand.copy(fontSize = 20.sp), color = p.accent)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClickLabel = "Escrever um e-mail") {
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$ABOUT_EMAIL"))
                            .putExtra(Intent.EXTRA_SUBJECT, "Solomus")
                        runCatching { context.startActivity(intent) }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.MailOutline, null, tint = p.inkSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(ABOUT_EMAIL, style = t.meta, color = p.accent)
            }
            Text("Sugestões, palavras e impressões são bem-vindas.", style = t.metaSmall, color = p.inkFaint, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            OrnamentDivider()
            Spacer(Modifier.height(24.dp))
            Column(Modifier.fillMaxWidth()) {
                SectionLabel("Créditos")
                Spacer(Modifier.height(12.dp))
                Credit("Dionysios Solomos (1798–1857)", "poeta nacional da Grécia, a quem o nome homenageia")
                Credit("Theo Angelopoulos (1935–2012)", "Eternidade e Um Dia (Mia aioniotita kai mia mera), Palma de Ouro, 1998")
                Credit("Tipografia", "Cormorant Garamond, EB Garamond, Inter, JetBrains Mono e Caveat — SIL Open Font License 1.1")
                Credit("Tipografia manuscrita", "Caveat — SIL Open Font License 1.1")
                Credit("Ilustrações", "Gravuras em tinta e aguada desenhadas para o Solomus: ramos, samambaia, ginkgo, mariposa, pena, rosa dos ventos")
                Credit("Idiomas", "Identificados por selos com o código ISO 639 e pelo nome na própria língua — línguas não são bandeiras")
                Spacer(Modifier.height(18.dp))
                SectionLabel("Privacidade")
                Spacer(Modifier.height(12.dp))
                Text(
                    "Sem contas, sem servidores, sem rastreamento e sem acesso à internet. Tudo fica guardado no seu aparelho; " +
                        "os dados só saem dele quando você exporta ou compartilha — ou pelo backup do próprio Android, se você o mantiver ativado.",
                    style = t.bodySmall, color = p.inkSoft,
                )
                Spacer(Modifier.height(24.dp))
                Text("Versão ${BuildConfig.VERSION_NAME} · banco de dados ${SolomusDatabase.NAME}", style = t.mono.copy(fontSize = 11.sp), color = p.inkFaint)
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun Credit(title: String, detail: String) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(title, style = Solomus.type.wordSmall.copy(fontSize = 19.sp), color = Solomus.palette.ink)
        Text(detail, style = Solomus.type.metaSmall, color = Solomus.palette.inkSoft)
    }
}

private const val ABOUT_CREATOR = "Antonio Gabriel Pereira Vasconcelos"
private const val ABOUT_EMAIL = "gabrielvasconcelos094@gmail.com"
