package com.solomus.app.widget

import android.appwidget.AppWidgetManager
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.db.WidgetConfigEntity
import com.solomus.app.data.settings.SettingsRepository
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.WidgetTheme
import com.solomus.app.domain.WidgetWordPicker
import com.solomus.app.domain.WordOrder
import com.solomus.app.domain.catalogNumber
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import kotlin.random.Random

enum class Advance { NONE, IF_DUE, FORCE }

/**
 * Coordena configuração, rotação, renderização e agendamento dos widgets.
 * Toda a informação vem do banco local: funciona sem internet.
 */
class WidgetUpdater(
    private val context: Context,
    private val db: SolomusDatabase,
    private val settings: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val manager: AppWidgetManager by lazy { AppWidgetManager.getInstance(context) }
    private val configs = db.widgetConfigDao()
    private val mutex = Mutex()

    val providers: List<Class<out WordWidgetProvider>> = listOf(
        IsolatedWordWidget::class.java,
        EditorialWordWidget::class.java,
        RotatingWordWidget::class.java,
        BotanicalWordWidget::class.java,
    )

    fun allWidgetIds(): List<Int> = providers.flatMap { cls ->
        manager.getAppWidgetIds(ComponentName(context, cls)).toList()
    }

    private fun defaultStyleFor(provider: ComponentName?): WidgetStyle = when (provider?.className) {
        EditorialWordWidget::class.java.name -> WidgetStyle.EDITORIAL
        RotatingWordWidget::class.java.name -> WidgetStyle.ROTATING
        BotanicalWordWidget::class.java.name -> WidgetStyle.BOTANICAL
        else -> WidgetStyle.ISOLATED
    }

    /** Configuração existente ou uma nova, criada a partir das preferências padrão. */
    suspend fun ensureConfig(widgetId: Int): WidgetConfigEntity {
        configs.get(widgetId)?.let { return it }
        val defaults = settings.current().widgetDefaults
        val provider = manager.getAppWidgetInfo(widgetId)?.provider
        val config = WidgetConfigEntity(
            widgetId = widgetId,
            style = defaultStyleFor(provider).key,
            theme = defaults.theme.key,
            intervalMinutes = defaults.intervalMinutes,
            order = defaults.order.key,
            favoritesOnly = defaults.favoritesOnly,
            collectionId = defaults.collectionId?.takeIf { db.collectionDao().getById(it) != null },
            languageId = defaults.languageId?.takeIf { id -> db.languageDao().getAll().any { it.id == id } },
            showNumber = defaults.showNumber,
            showNextButton = defaults.showNextButton,
            currentWordId = null,
            position = 0,
            shuffleSeed = Random.nextLong(),
            lastAdvancedAt = 0L,
        )
        // Sem o provider ainda conhecido, não grava uma configuração com estilo adivinhado.
        if (provider == null) return config
        configs.insertIfAbsent(config)
        return configs.get(widgetId) ?: config
    }

    suspend fun saveConfig(config: WidgetConfigEntity) {
        val filtersChanged = mutex.withLock { saveConfigLocked(config) }
        schedule(config.widgetId, config.intervalMinutes)
        refresh(config.widgetId, if (filtersChanged) Advance.FORCE else Advance.NONE)
    }

    /** Grava as preferências preservando o estado de rotação. @return se os filtros mudaram. */
    private suspend fun saveConfigLocked(config: WidgetConfigEntity): Boolean {
        val previous = configs.get(config.widgetId)
        val filtersChanged = previous == null ||
            previous.favoritesOnly != config.favoritesOnly ||
            previous.collectionId != config.collectionId ||
            previous.languageId != config.languageId ||
            previous.order != config.order
        // Mantém o estado de rotação atual; preferências vêm do formulário.
        val merged = if (previous == null) config else config.copy(
            currentWordId = previous.currentWordId, position = previous.position,
            shuffleSeed = previous.shuffleSeed, lastAdvancedAt = previous.lastAdvancedAt,
        )
        configs.upsert(if (filtersChanged) merged.copy(shuffleSeed = Random.nextLong()) else merged)
        return filtersChanged
    }

    suspend fun refreshAll(advance: Advance) {
        val ids = allWidgetIds()
        ids.forEach { refresh(it, advance) }
        // Remove configurações de widgets que já não existem (sem registros órfãos).
        configs.getAll().filter { it.widgetId !in ids }.forEach {
            configs.delete(it.widgetId); cancel(it.widgetId)
        }
    }

    suspend fun refresh(widgetId: Int, advance: Advance) = mutex.withLock {
        val info = manager.getAppWidgetInfo(widgetId) ?: return@withLock
        val config = ensureConfig(widgetId)
        val candidates = db.wordDao().widgetCandidates(config.favoritesOnly, config.languageId, config.collectionId)
        val ids = candidates.map { it.id }
        val order = WordOrder.fromKey(config.order)
        val state = WidgetWordPicker.State(config.position, config.shuffleSeed, config.currentWordId)
        val now = clock()
        val shouldAdvance = when (advance) {
            Advance.FORCE -> true
            Advance.IF_DUE -> WidgetWordPicker.isDue(config.lastAdvancedAt, config.intervalMinutes, now)
            Advance.NONE -> false
        }
        val newSeed = { Random.nextLong() }
        val pick = if (shouldAdvance) {
            WidgetWordPicker.next(ids, order, state, newSeed)
        } else {
            WidgetWordPicker.current(ids, order, state, newSeed)
        }
        val changedWord = pick?.wordId != config.currentWordId
        configs.updateRotation(
            widgetId = widgetId,
            currentWordId = pick?.wordId,
            position = pick?.position ?: 0,
            shuffleSeed = pick?.seed ?: config.shuffleSeed,
            lastAdvancedAt = if (shouldAdvance || changedWord || config.lastAdvancedAt == 0L) now else config.lastAdvancedAt,
        )

        val content: WidgetContent = when {
            pick == null && db.wordDao().count() == 0 -> WidgetContent.EmptyLibrary
            pick == null -> WidgetContent.EmptyFilter
            else -> {
                val word = candidates.first { it.id == pick.wordId }
                val languageName = word.languageId?.let { id -> db.languageDao().getAll().firstOrNull { it.id == id }?.name }
                val collectionName = config.collectionId?.let { db.collectionDao().getById(it)?.name }
                WidgetContent.Word(
                    wordId = word.id,
                    text = word.headword,
                    language = languageName,
                    originalScript = null,
                    transliteration = word.romanization,
                    catalogLabel = catalogNumber(db.wordDao().catalogNumber(word.id, word.createdAt)),
                    positionLabel = "${pick.position + 1} / ${pick.total}",
                    collectionName = collectionName,
                )
            }
        }
        val spec = WidgetRenderSpec(
            widgetId = widgetId,
            style = WidgetStyle.fromKey(config.style),
            theme = WidgetTheme.fromKey(config.theme),
            showNumber = config.showNumber,
            showNextButton = config.showNextButton,
            provider = info.provider,
        )
        val compact = isCompact(manager.getAppWidgetOptions(widgetId))
        manager.updateAppWidget(widgetId, WidgetRenderer.build(context, spec, content, compact))
    }

    private fun isCompact(options: Bundle?): Boolean {
        val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
        val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        return (minHeight in 1..99) || (minWidth in 1..159)
    }

    // ---------- Agendamento ----------

    /**
     * Um trabalho periódico por widget. O WorkManager persiste o agendamento e o
     * restaura após reinicializações; o Android pode adiar execuções (Doze, economia de bateria).
     */
    fun schedule(widgetId: Int, intervalMinutes: Int) {
        val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(intervalMinutes.toLong(), TimeUnit.MINUTES)
            .setInitialDelay(intervalMinutes.toLong(), TimeUnit.MINUTES)
            .setInputData(Data.Builder().putInt(WidgetUpdateWorker.KEY_WIDGET_ID, widgetId).build())
            .addTag(WidgetUpdateWorker.TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(workName(widgetId), ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(widgetId: Int) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(widgetId))
    }

    suspend fun onDeleted(widgetIds: IntArray) {
        widgetIds.forEach {
            cancel(it); configs.delete(it)
        }
    }

    /** Garante agendamentos para todos os widgets existentes (ex.: após reinicialização ou atualização do app). */
    suspend fun ensureSchedules() {
        allWidgetIds().forEach { id -> schedule(id, ensureConfig(id).intervalMinutes) }
    }

    private fun workName(widgetId: Int) = "solomus-widget-$widgetId"
}
