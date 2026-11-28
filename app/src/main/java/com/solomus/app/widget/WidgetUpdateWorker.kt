package com.solomus.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.solomus.app.SolomusApp

/** Trabalho periódico que avança a palavra de um widget quando o intervalo vence. */
class WidgetUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val widgetId = inputData.getInt(KEY_WIDGET_ID, -1)
        val updater = (applicationContext as SolomusApp).container.widgetUpdater
        if (widgetId == -1 || widgetId !in updater.allWidgetIds()) {
            if (widgetId != -1) updater.onDeleted(intArrayOf(widgetId))
            return Result.success()
        }
        return try {
            updater.refresh(widgetId, Advance.IF_DUE)
            Result.success()
        } catch (t: Throwable) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_WIDGET_ID = "widget_id"
        const val TAG = "solomus-widget"
    }
}

/**
 * Após reinicializar o aparelho ou atualizar o app, redesenha os widgets imediatamente
 * e confirma os agendamentos (o WorkManager também restaura os seus por conta própria).
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> launchAsync(context) { updater ->
                updater.ensureSchedules()
                updater.refreshAll(Advance.IF_DUE)
            }
        }
    }
}
