package com.solomus.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.solomus.app.data.backup.SettingsPort
import com.solomus.app.domain.LibrarySort
import com.solomus.app.domain.WordOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "solomus_settings")

enum class ThemeKey(val key: String, val label: String, val description: String) {
    CADERNO("caderno", "Caderno", "Marfim e tinta ferro-gálica, com margem de lápis vermelho"),
    HERBARIO("herbario", "Herbário", "Verde-sálvia, creme e ilustrações botânicas"),
    PAPEL("papel", "Papel antigo", "Bege, marrom e tons de pergaminho"),
    OLIVA("oliva", "Oliva", "Verde-oliva, areia e marfim"),
    TERRACOTA("terracota", "Terracota", "Terracota, creme e marrom"),
    EDITORIAL("editorial", "Editorial", "Fundo neutro, tipografia expressiva e poucos ornamentos"),
    KRAFT("kraft", "Kraft", "Papel pardo de caderno de campo, verde-musgo e tinta escura"),
    VIAGEM("viagem", "Viagem", "Diário de viagem: papel claro, azul de mapa antigo e ocre"),
    NOTURNO("noturno", "Noturno", "Verde profundo e papel escuro"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CADERNO
    }
}

/** Fundo das páginas, como os tipos de folha de um caderno. */
enum class PageStyle(val key: String, val label: String) {
    PLAIN("plain", "Lisa"),
    DOTTED("dotted", "Pontilhada"),
    RULED("ruled", "Pautada"),
    GRID("grid", "Quadriculada"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: DOTTED
    }
}

enum class DarkMode(val key: String, val label: String) {
    SYSTEM("system", "Seguir o sistema"),
    LIGHT("light", "Sempre claro"),
    DARK("dark", "Sempre escuro"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class FontChoice(val key: String, val label: String, val description: String) {
    CORMORANT("cormorant", "Cormorant Garamond", "Delicada, de alto contraste — a escolha do herbário"),
    GARAMOND("garamond", "EB Garamond", "Clássica, sólida, ótima para leitura longa"),
    SYSTEM_SERIF("system", "Serifa do sistema", "A fonte serifada nativa do aparelho"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CORMORANT
    }
}

enum class CardStyle(val key: String, val label: String, val description: String) {
    INDEX("index", "Ficha", "Fichas de arquivo com filete colorido no topo"),
    PAPER("paper", "Folha", "Cartões de papel com filete fino"),
    SOLID("solid", "Cartão", "Superfícies preenchidas, sem contorno"),
    MINIMAL("minimal", "Mínimo", "Apenas tipografia e divisórias"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: INDEX
    }
}

enum class LibraryView(val key: String) {
    LIST("list"), GRID("grid");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: LIST
    }
}

/** Estilos de widget. */
enum class WidgetStyle(val key: String, val label: String, val description: String) {
    ISOLATED("isolated", "Palavra isolada", "Apenas a palavra, em tipografia serifada"),
    EDITORIAL("editorial", "Palavra editorial", "Palavra, idioma e grafia original"),
    ROTATING("rotating", "Coleção rotativa", "Palavras que se alternam, com numeração"),
    BOTANICAL("botanical", "Orgânico ilustrado", "Palavra com um ramo botânico de catálogo"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: ISOLATED
    }
}

/** Temas de widget: os seis temas do app e dois fundos transparentes sobre o papel de parede. */
enum class WidgetTheme(val key: String, val label: String) {
    CADERNO("caderno", "Caderno"),
    HERBARIO("herbario", "Herbário"),
    PAPEL("papel", "Papel antigo"),
    OLIVA("oliva", "Oliva"),
    TERRACOTA("terracota", "Terracota"),
    EDITORIAL("editorial", "Editorial"),
    KRAFT("kraft", "Kraft"),
    VIAGEM("viagem", "Viagem"),
    NOTURNO("noturno", "Noturno"),
    CLEAR_LIGHT("clear_light", "Transparente · tinta clara"),
    CLEAR_DARK("clear_dark", "Transparente · tinta escura"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CADERNO
    }
}

val WIDGET_INTERVALS = listOf(30, 60, 180, 360, 720, 1440)

fun intervalLabel(minutes: Int): String = when (minutes) {
    30 -> "30 minutos"
    60 -> "1 hora"
    1440 -> "24 horas"
    else -> "${minutes / 60} horas"
}

data class WidgetDefaults(
    val style: WidgetStyle = WidgetStyle.ISOLATED,
    val theme: WidgetTheme = WidgetTheme.CADERNO,
    val intervalMinutes: Int = 60,
    val order: WordOrder = WordOrder.RANDOM,
    val favoritesOnly: Boolean = false,
    val collectionId: Long? = null,
    val languageId: Long? = null,
    val showNumber: Boolean = true,
    val showNextButton: Boolean = true,
)

/** Preferências do livro em PDF (lembradas entre exportações). */
data class BookPrefs(
    val title: String = "Caderno de palavras",
    val subtitle: String = "",
    val signature: String = "",
    val theme: ThemeKey = ThemeKey.CADERNO,
    val cover: Boolean = true,
    val toc: Boolean = true,
    val onePerPage: Boolean = false,
    val gallery: Boolean = true,
    val loose: Boolean = true,
)

data class AppSettings(
    val theme: ThemeKey = ThemeKey.CADERNO,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val font: FontChoice = FontChoice.CORMORANT,
    val cardStyle: CardStyle = CardStyle.INDEX,
    val paperTexture: Boolean = true,
    val ornaments: Boolean = true,
    val pageStyle: PageStyle = PageStyle.DOTTED,
    val marginLine: Boolean = true,
    val handwriting: Boolean = true,
    val libraryView: LibraryView = LibraryView.LIST,
    val librarySort: LibrarySort = LibrarySort.RECENT,
    val favoritesFirst: Boolean = false,
    val dailyPrefersFavorites: Boolean = false,
    val speechRate: Float = 0.9f,
    val speechPitch: Float = 1.0f,
    val ttsEngine: String? = null,
    val speakOriginalScript: Boolean = true,
    val widgetDefaults: WidgetDefaults = WidgetDefaults(),
    val contemplativeShowDefinition: Boolean = false,
    val book: BookPrefs = BookPrefs(),
)

class SettingsRepository(private val context: Context) : SettingsPort {

    private object K {
        val theme = stringPreferencesKey("theme")
        val darkMode = stringPreferencesKey("dark_mode")
        val font = stringPreferencesKey("font")
        val cardStyle = stringPreferencesKey("card_style")
        val paperTexture = booleanPreferencesKey("paper_texture")
        val ornaments = booleanPreferencesKey("ornaments")
        val pageStyle = stringPreferencesKey("page_style")
        val marginLine = booleanPreferencesKey("margin_line")
        val handwriting = booleanPreferencesKey("handwriting")
        val libraryView = stringPreferencesKey("library_view")
        val librarySort = stringPreferencesKey("library_sort")
        val favoritesFirst = booleanPreferencesKey("favorites_first")
        val dailyPrefersFavorites = booleanPreferencesKey("daily_prefers_favorites")
        val speechRate = floatPreferencesKey("speech_rate")
        val speechPitch = floatPreferencesKey("speech_pitch")
        val ttsEngine = stringPreferencesKey("tts_engine")
        val speakOriginal = booleanPreferencesKey("speak_original")
        val wStyle = stringPreferencesKey("w_style")
        val wTheme = stringPreferencesKey("w_theme")
        val wInterval = intPreferencesKey("w_interval")
        val wOrder = stringPreferencesKey("w_order")
        val wFavorites = booleanPreferencesKey("w_favorites")
        val wCollection = longPreferencesKey("w_collection")
        val wLanguage = longPreferencesKey("w_language")
        val wNumber = booleanPreferencesKey("w_number")
        val wNext = booleanPreferencesKey("w_next")
        val contemplativeDefinition = booleanPreferencesKey("contemplative_definition")
        val bookTitle = stringPreferencesKey("book_title")
        val bookSubtitle = stringPreferencesKey("book_subtitle")
        val bookSignature = stringPreferencesKey("book_signature")
        val bookTheme = stringPreferencesKey("book_theme")
        val bookCover = booleanPreferencesKey("book_cover")
        val bookToc = booleanPreferencesKey("book_toc")
        val bookOnePerPage = booleanPreferencesKey("book_one_per_page")
        val bookGallery = booleanPreferencesKey("book_gallery")
        val bookLoose = booleanPreferencesKey("book_loose")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                theme = ThemeKey.fromKey(p[K.theme]),
                darkMode = DarkMode.fromKey(p[K.darkMode]),
                font = FontChoice.fromKey(p[K.font]),
                cardStyle = CardStyle.fromKey(p[K.cardStyle]),
                paperTexture = p[K.paperTexture] ?: true,
                ornaments = p[K.ornaments] ?: true,
                pageStyle = PageStyle.fromKey(p[K.pageStyle]),
                marginLine = p[K.marginLine] ?: true,
                handwriting = p[K.handwriting] ?: true,
                libraryView = LibraryView.fromKey(p[K.libraryView]),
                librarySort = LibrarySort.fromKey(p[K.librarySort]),
                favoritesFirst = p[K.favoritesFirst] ?: false,
                dailyPrefersFavorites = p[K.dailyPrefersFavorites] ?: false,
                speechRate = p[K.speechRate] ?: 0.9f,
                speechPitch = p[K.speechPitch] ?: 1.0f,
                ttsEngine = p[K.ttsEngine],
                speakOriginalScript = p[K.speakOriginal] ?: true,
                widgetDefaults = WidgetDefaults(
                    style = WidgetStyle.fromKey(p[K.wStyle]),
                    theme = WidgetTheme.fromKey(p[K.wTheme]),
                    intervalMinutes = p[K.wInterval]?.takeIf { it in WIDGET_INTERVALS } ?: 60,
                    order = WordOrder.fromKey(p[K.wOrder]),
                    favoritesOnly = p[K.wFavorites] ?: false,
                    collectionId = p[K.wCollection],
                    languageId = p[K.wLanguage],
                    showNumber = p[K.wNumber] ?: true,
                    showNextButton = p[K.wNext] ?: true,
                ),
                contemplativeShowDefinition = p[K.contemplativeDefinition] ?: false,
                book = BookPrefs(
                    title = p[K.bookTitle] ?: "Caderno de palavras",
                    subtitle = p[K.bookSubtitle].orEmpty(),
                    signature = p[K.bookSignature].orEmpty(),
                    theme = ThemeKey.fromKey(p[K.bookTheme]).let { if (it == ThemeKey.NOTURNO) ThemeKey.CADERNO else it },
                    cover = p[K.bookCover] ?: true,
                    toc = p[K.bookToc] ?: true,
                    onePerPage = p[K.bookOnePerPage] ?: false,
                    gallery = p[K.bookGallery] ?: true,
                    loose = p[K.bookLoose] ?: true,
                ),
            )
        }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(v: ThemeKey) = edit { it[K.theme] = v.key }
    suspend fun setDarkMode(v: DarkMode) = edit { it[K.darkMode] = v.key }
    suspend fun setFont(v: FontChoice) = edit { it[K.font] = v.key }
    suspend fun setCardStyle(v: CardStyle) = edit { it[K.cardStyle] = v.key }
    suspend fun setPaperTexture(v: Boolean) = edit { it[K.paperTexture] = v }
    suspend fun setOrnaments(v: Boolean) = edit { it[K.ornaments] = v }
    suspend fun setPageStyle(v: PageStyle) = edit { it[K.pageStyle] = v.key }
    suspend fun setMarginLine(v: Boolean) = edit { it[K.marginLine] = v }
    suspend fun setHandwriting(v: Boolean) = edit { it[K.handwriting] = v }
    suspend fun setLibraryView(v: LibraryView) = edit { it[K.libraryView] = v.key }
    suspend fun setLibrarySort(v: LibrarySort) = edit { it[K.librarySort] = v.key }
    suspend fun setFavoritesFirst(v: Boolean) = edit { it[K.favoritesFirst] = v }
    suspend fun setDailyPrefersFavorites(v: Boolean) = edit { it[K.dailyPrefersFavorites] = v }
    suspend fun setSpeechRate(v: Float) = edit { it[K.speechRate] = v }
    suspend fun setSpeechPitch(v: Float) = edit { it[K.speechPitch] = v }
    suspend fun setTtsEngine(v: String?) = edit { if (v == null) it.remove(K.ttsEngine) else it[K.ttsEngine] = v }
    suspend fun setSpeakOriginalScript(v: Boolean) = edit { it[K.speakOriginal] = v }
    suspend fun setContemplativeShowDefinition(v: Boolean) = edit { it[K.contemplativeDefinition] = v }

    suspend fun setBookPrefs(b: BookPrefs) = edit {
        it[K.bookTitle] = b.title
        it[K.bookSubtitle] = b.subtitle
        it[K.bookSignature] = b.signature
        it[K.bookTheme] = b.theme.key
        it[K.bookCover] = b.cover
        it[K.bookToc] = b.toc
        it[K.bookOnePerPage] = b.onePerPage
        it[K.bookGallery] = b.gallery
        it[K.bookLoose] = b.loose
    }

    suspend fun setWidgetDefaults(d: WidgetDefaults) = edit {
        it[K.wStyle] = d.style.key
        it[K.wTheme] = d.theme.key
        it[K.wInterval] = d.intervalMinutes
        it[K.wOrder] = d.order.key
        it[K.wFavorites] = d.favoritesOnly
        if (d.collectionId == null) it.remove(K.wCollection) else it[K.wCollection] = d.collectionId
        if (d.languageId == null) it.remove(K.wLanguage) else it[K.wLanguage] = d.languageId
        it[K.wNumber] = d.showNumber
        it[K.wNext] = d.showNextButton
    }

    /**
     * Preferências portáveis para o backup. Ficam de fora as que só fazem sentido neste aparelho:
     * o motor de voz instalado e os filtros de widget que apontam para ids internos do banco.
     */
    override suspend fun exportPortable(): Map<String, String> {
        val p = context.dataStore.data.catch { emit(emptyPreferences()) }.first()
        return p.asMap().mapNotNull { (k, v) ->
            if (k.name in DEVICE_LOCAL) null else k.name to v.toString()
        }.toMap()
    }

    /** Restaura só chaves conhecidas, convertendo cada valor ao tipo esperado; ignora o resto. */
    override suspend fun importPortable(values: Map<String, String>): Int {
        var applied = 0
        edit { prefs ->
            for ((name, raw) in values) {
                if (name in DEVICE_LOCAL) continue
                when (val key = PORTABLE[name] ?: continue) {
                    is StringKey -> prefs[key.k] = raw
                    is BoolKey -> prefs[key.k] = raw.toBooleanStrictOrNull() ?: continue
                    is IntKey -> prefs[key.k] = raw.toIntOrNull() ?: continue
                    is FloatKey -> prefs[key.k] = raw.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
                }
                applied++
            }
        }
        return applied
    }

    private sealed interface TypedKey
    private class StringKey(val k: Preferences.Key<String>) : TypedKey
    private class BoolKey(val k: Preferences.Key<Boolean>) : TypedKey
    private class IntKey(val k: Preferences.Key<Int>) : TypedKey
    private class FloatKey(val k: Preferences.Key<Float>) : TypedKey

    private companion object {
        val DEVICE_LOCAL = setOf("tts_engine", "w_collection", "w_language")
        val PORTABLE: Map<String, TypedKey> = listOf(
            StringKey(K.theme), StringKey(K.darkMode), StringKey(K.font), StringKey(K.cardStyle),
            BoolKey(K.paperTexture), BoolKey(K.ornaments), StringKey(K.pageStyle), BoolKey(K.marginLine),
            BoolKey(K.handwriting), StringKey(K.libraryView), StringKey(K.librarySort), BoolKey(K.favoritesFirst),
            BoolKey(K.dailyPrefersFavorites), FloatKey(K.speechRate), FloatKey(K.speechPitch), BoolKey(K.speakOriginal),
            StringKey(K.wStyle), StringKey(K.wTheme), IntKey(K.wInterval), StringKey(K.wOrder), BoolKey(K.wFavorites),
            BoolKey(K.wNumber), BoolKey(K.wNext), BoolKey(K.contemplativeDefinition),
            StringKey(K.bookTitle), StringKey(K.bookSubtitle), StringKey(K.bookSignature), StringKey(K.bookTheme),
            BoolKey(K.bookCover), BoolKey(K.bookToc), BoolKey(K.bookOnePerPage), BoolKey(K.bookGallery), BoolKey(K.bookLoose),
        ).associateBy { (it as? StringKey)?.k?.name ?: (it as? BoolKey)?.k?.name ?: (it as? IntKey)?.k?.name ?: (it as FloatKey).k.name }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
