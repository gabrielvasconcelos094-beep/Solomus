package com.solomus.app

import android.app.Application
import com.solomus.app.data.backup.BackupManager
import com.solomus.app.data.images.ImageStore
import kotlinx.coroutines.launch
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.repo.DailyWordRepository
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.data.settings.SettingsRepository
import com.solomus.app.share.ShareCardRenderer
import com.solomus.app.share.WordPdfRenderer
import com.solomus.app.tts.PronunciationPlayer
import com.solomus.app.widget.Advance
import com.solomus.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.io.File

/** Contêiner de dependências simples (injeção manual, sem frameworks). */
class AppContainer(app: Application) {
    val context: android.content.Context = app
    val database: SolomusDatabase by lazy { SolomusDatabase.build(app) }
    val settings = SettingsRepository(app)
    val images by lazy { ImageStore(File(app.filesDir, "images")) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val library by lazy { LibraryRepository(database, images, scope = appScope) }
    val organizer by lazy { com.solomus.app.data.repo.OrganizerRepository(database) }
    val daily by lazy { DailyWordRepository(database) }
    val backup by lazy { BackupManager(database, File(app.filesDir, "backups"), BuildConfig.VERSION_NAME, images, settings = settings) }
    val widgetUpdater by lazy { WidgetUpdater(app, database, settings) }
    val pronunciation by lazy { PronunciationPlayer(app) }
    val shareCards by lazy { ShareCardRenderer(app, images) }
    val pdf by lazy { WordPdfRenderer(app, images) }
}

class SolomusApp : Application() {
    lateinit var container: AppContainer
        private set

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Limpeza sem pressa: imagens órfãs (edições canceladas, palavras excluídas) e restos
        // de importações interrompidas.
        container.appScope.launch {
            runCatching { container.library.sweepImages() }
            runCatching { container.backup.cleanStaging() }
        }
        // Quando a biblioteca muda com o app aberto, os widgets são redesenhados
        // (sem avançar a palavra), para refletir edições, exclusões e a primeira palavra.
        container.database.wordDao().observeChangeStamp()
            .drop(1)
            .debounce(700)
            .onEach { runCatching { container.widgetUpdater.refreshAll(Advance.NONE) } }
            .launchIn(container.appScope)
    }
}
