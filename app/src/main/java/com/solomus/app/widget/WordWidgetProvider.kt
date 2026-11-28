package com.solomus.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.solomus.app.SolomusApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Base dos quatro widgets. Cada subclasse aparece separadamente no seletor de widgets
 * com seu próprio estilo padrão; o estilo pode ser trocado depois na configuração.
 */
abstract class WordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        launchAsync(context) { updater ->
            appWidgetIds.forEach { id ->
                val config = updater.ensureConfig(id)
                updater.schedule(id, config.intervalMinutes)
                updater.refresh(id, Advance.IF_DUE)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        launchAsync(context) { it.refresh(appWidgetId, Advance.NONE) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        launchAsync(context) { it.onDeleted(appWidgetIds) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_NEXT_WORD) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                launchAsync(context) { it.refresh(id, Advance.FORCE) }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_NEXT_WORD = "com.solomus.app.widget.NEXT_WORD"
    }
}

class IsolatedWordWidget : WordWidgetProvider()
class EditorialWordWidget : WordWidgetProvider()
class RotatingWordWidget : WordWidgetProvider()
class BotanicalWordWidget : WordWidgetProvider()

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Executa trabalho assíncrono dentro do prazo de um BroadcastReceiver. */
internal fun BroadcastReceiver.launchAsync(context: Context, block: suspend (WidgetUpdater) -> Unit) {
    // goAsync() devolve nulo quando o método é chamado fora de um broadcast (ex.: testes).
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    val app = context.applicationContext as SolomusApp
    receiverScope.launch {
        try {
            withTimeout(9_000) { block(app.container.widgetUpdater) }
        } catch (t: Throwable) {
            Log.w("Solomus", "Falha ao atualizar widget", t)
        } finally {
            pending?.finish()
        }
    }
}
