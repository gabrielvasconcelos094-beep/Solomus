package com.solomus.app.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.solomus.app.AppContainer
import com.solomus.app.domain.TextNormalizer
import com.solomus.app.ui.collections.CollectionDetailScreen
import com.solomus.app.ui.collections.CollectionsScreen
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.contemplative.ContemplativeScreen
import com.solomus.app.ui.daily.DailyWordScreen
import com.solomus.app.ui.editor.QuickAddSheet
import com.solomus.app.ui.editor.WordEditorScreen
import com.solomus.app.ui.home.HomeScreen
import com.solomus.app.ui.library.LibraryScreen
import com.solomus.app.ui.settings.AboutScreen
import com.solomus.app.ui.settings.AppearanceSettings
import com.solomus.app.ui.settings.AudioSettings
import com.solomus.app.ui.settings.DataSettings
import com.solomus.app.ui.settings.LibrarySettings
import com.solomus.app.ui.settings.SettingsPage
import com.solomus.app.ui.settings.SettingsScreen
import com.solomus.app.ui.settings.WidgetSettings
import com.solomus.app.ui.stats.StatsScreen
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.ui.word.WordDetailScreen
import android.net.Uri as AndroidUri

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Outlined.Spa),
    LIBRARY("library", "Biblioteca", Icons.AutoMirrored.Outlined.MenuBook),
    COLLECTIONS("collections", "Coleções", Icons.Outlined.CollectionsBookmark),
    DAILY("daily", "Do dia", Icons.Outlined.WbSunny),
    SETTINGS("settings", "Ajustes", Icons.Outlined.Tune),
}

object Routes {
    fun word(id: Long) = "word/$id"
    fun collection(id: Long) = "collection/$id"
    fun edit(id: Long? = null, text: String? = null, language: Long? = null): String {
        val params = buildList {
            id?.let { add("id=$it") }
            text?.let { add("text=" + AndroidUri.encode(it)) }
            language?.let { add("lang=$it") }
        }
        return "edit" + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }
    fun contemplate(collection: Long? = null) = "contemplate" + (collection?.let { "?collection=$it" } ?: "")
    const val STATS = "stats"
}

@Composable
fun SolomusRoot(container: AppContainer, incomingIntent: Intent?, onIntentHandled: () -> Unit) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var quickAdd by rememberSaveable { mutableStateOf<String?>(null) }
    var quickAddOpen by rememberSaveable { mutableStateOf(false) }
    val actions = remember(container) {
        AppActions(container, snackbar, scope) { prefill -> quickAdd = prefill; quickAddOpen = true }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val currentTab = Tab.entries.firstOrNull { it.route == route }
    val p = Solomus.palette

    LaunchedEffect(incomingIntent) {
        val intent = incomingIntent ?: return@LaunchedEffect
        handleIntent(intent, nav, actions)
        onIntentHandled()
    }

    CompositionLocalProvider(LocalActions provides actions) {
        Scaffold(
            containerColor = p.paper,
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(data, containerColor = p.ink, contentColor = p.paper, shape = RoundedCornerShape(12.dp))
                }
            },
            bottomBar = {
                AnimatedVisibility(currentTab != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomBar(currentTab) { tab ->
                        nav.navigate(tab.route) {
                            popUpTo(Tab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    currentTab != null && currentTab != Tab.SETTINGS,
                    enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(),
                ) { AddButton { actions.openQuickAdd(null) } }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().notebookPage()) {
                SolomusNavHost(nav, PaddingValues(bottom = padding.calculateBottomPadding()))
            }
        }

        if (quickAddOpen) {
            QuickAddSheet(
                prefill = quickAdd,
                onDismiss = { quickAddOpen = false },
                onSaved = { quickAddOpen = false },
                onOpenFullEditor = { text, lang ->
                    quickAddOpen = false
                    nav.navigate(Routes.edit(text = text.ifBlank { null }, language = lang))
                },
            )
        }
    }
}

private fun handleIntent(intent: Intent, nav: NavHostController, actions: AppActions) {
    when (intent.action) {
        Intent.ACTION_SEND -> {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            if (text != null) actions.openQuickAdd(TextNormalizer.cleanSharedText(text))
        }
        Intent.ACTION_PROCESS_TEXT -> {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            if (text != null) actions.openQuickAdd(TextNormalizer.cleanSharedText(text))
        }
        Intent.ACTION_VIEW -> {
            val data = intent.data ?: return
            if (data.scheme != "solomus") return
            when (data.host) {
                // Sem launchSingleTop: a rota "word/{id}" é a mesma para todas as palavras,
                // e reaproveitá-la manteria a ficha anterior na tela.
                "word" -> data.lastPathSegment?.toLongOrNull()?.let { id -> nav.navigate(Routes.word(id)) }
                "add" -> actions.openQuickAdd(null)
                "daily" -> nav.navigate(Tab.DAILY.route) { launchSingleTop = true }
            }
        }
    }
}

@Composable
private fun SolomusNavHost(nav: NavHostController, padding: PaddingValues) {
    val openWord: (Long) -> Unit = { nav.navigate(Routes.word(it)) }
    val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate(Tab.HOME.route) }
    NavHost(
        navController = nav,
        startDestination = Tab.HOME.route,
        // Virar a página: a nova folha desliza levemente da direita; ao voltar, sai pela direita.
        enterTransition = { fadeIn(tween(280)) + slideInHorizontally(tween(320)) { it / 10 } },
        exitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(320)) { -it / 20 } },
        popEnterTransition = { fadeIn(tween(260)) + slideInHorizontally(tween(320)) { -it / 20 } },
        popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(320)) { it / 10 } },
    ) {
        composable(Tab.HOME.route) {
            HomeScreen(
                contentPadding = padding,
                openWord = openWord,
                openLibrary = { nav.navigate(Tab.LIBRARY.route) { launchSingleTop = true } },
                openCollection = { nav.navigate(Routes.collection(it)) },
                openCollections = { nav.navigate(Tab.COLLECTIONS.route) { launchSingleTop = true } },
                openContemplative = { nav.navigate(Routes.contemplate()) },
                openStats = { nav.navigate(Routes.STATS) },
            )
        }
        composable(Tab.LIBRARY.route) { LibraryScreen(padding, openWord, onAdd = { nav.navigate(Routes.edit()) }) }
        composable(Tab.COLLECTIONS.route) { CollectionsScreen(padding) { nav.navigate(Routes.collection(it)) } }
        composable(Tab.DAILY.route) { DailyWordScreen(padding, openWord, onAdd = { nav.navigate(Routes.edit()) }) }
        composable(Tab.SETTINGS.route) { SettingsScreen(padding, open = { nav.navigate(it) }, openStats = { nav.navigate(Routes.STATS) }) }

        composable("word/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: return@composable
            WordDetailScreen(
                wordId = id, onBack = back, openWord = openWord,
                openEdit = { nav.navigate(Routes.edit(id = it)) },
                openCollection = { nav.navigate(Routes.collection(it)) },
            )
        }
        composable(
            "edit?id={id}&text={text}&lang={lang}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                navArgument("text") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("lang") { type = NavType.LongType; defaultValue = -1L },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id")?.takeIf { it > 0 }
            WordEditorScreen(
                wordId = id,
                prefillText = entry.arguments?.getString("text"),
                prefillLanguage = entry.arguments?.getLong("lang")?.takeIf { it > 0 },
                onClose = back,
                onSaved = { saved ->
                    nav.popBackStack()
                    if (id == null) nav.navigate(Routes.word(saved))
                },
            )
        }
        composable("collection/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: return@composable
            CollectionDetailScreen(id, onBack = back, openWord = openWord, openContemplative = { nav.navigate(Routes.contemplate(it)) })
        }
        composable(
            "contemplate?collection={collection}",
            arguments = listOf(navArgument("collection") { type = NavType.LongType; defaultValue = -1L }),
        ) { entry ->
            ContemplativeScreen(entry.arguments?.getLong("collection")?.takeIf { it > 0 }, onClose = back, openWord = openWord)
        }
        composable(Routes.STATS) { StatsScreen(onBack = back, openWord = openWord) }
        composable(SettingsPage.APPEARANCE.route) { AppearanceSettings(back) }
        composable(SettingsPage.WIDGET.route) { WidgetSettings(back) }
        composable(SettingsPage.LIBRARY.route) { LibrarySettings(back) { nav.navigate(SettingsPage.ORGANIZE.route) } }
        composable(SettingsPage.ORGANIZE.route) { com.solomus.app.ui.settings.OrganizerScreen(back) }
        composable(SettingsPage.AUDIO.route) { AudioSettings(back) }
        composable(SettingsPage.DATA.route) { DataSettings(back) }
        composable(SettingsPage.ABOUT.route) { AboutScreen(back) }
    }
}

@Composable
private fun BottomBar(current: Tab?, onSelect: (Tab) -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(Modifier.fillMaxWidth().background(p.paper)) {
        // borda superior: filete duplo, como o pé de página de um caderno
        HairLine(Modifier.fillMaxWidth(), color = p.rule)
        Spacer(Modifier.height(2.dp))
        HairLine(Modifier.fillMaxWidth(), color = p.rule.copy(alpha = 0.5f))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp)) {
            Tab.entries.forEach { tab ->
                val selected = tab == current
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 62.dp)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { this.selected = selected; contentDescription = tab.label },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Fitilho marcador de página na seção atual.
                    androidx.compose.animation.AnimatedVisibility(selected, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) {
                        Ribbon(p.secondary)
                    }
                    Column(Modifier.padding(top = 12.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(tab.icon, null, tint = if (selected) p.ink else p.inkFaint, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            tab.label,
                            style = if (selected) t.hand.copy(fontSize = 17.sp, lineHeight = 17.sp) else t.metaSmall.copy(fontSize = 11.sp, lineHeight = 17.sp),
                            color = if (selected) p.ink else p.inkFaint, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Fitilho de cetim com ponta em "V", como o marcador costurado de um caderno. */
@Composable
private fun Ribbon(color: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(Modifier.size(width = 12.dp, height = 10.dp)) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height)
            lineTo(size.width / 2, size.height * 0.6f); lineTo(0f, size.height); close()
        }
        drawPath(path, color.copy(alpha = 0.9f))
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier
            .shadow(6.dp, RoundedCornerShape(50), ambientColor = p.ink, spotColor = p.ink)
            .clip(RoundedCornerShape(50))
            .background(p.ink)
            .clickable(role = Role.Button, onClickLabel = "Guardar uma nova palavra", onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, null, tint = p.paper, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text("Guardar", style = Solomus.type.meta, color = p.paper)
    }
}
