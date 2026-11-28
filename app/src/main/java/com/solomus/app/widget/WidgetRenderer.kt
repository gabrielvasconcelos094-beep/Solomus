package com.solomus.app.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.solomus.app.MainActivity
import com.solomus.app.R
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.WidgetTheme

/** O que um widget deve mostrar neste momento. */
sealed interface WidgetContent {
    data class Word(
        val wordId: Long,
        val text: String,
        val language: String?,
        val originalScript: String?,
        val transliteration: String?,
        val catalogLabel: String?,
        val positionLabel: String?,
        val collectionName: String?,
    ) : WidgetContent

    data object EmptyLibrary : WidgetContent
    data object EmptyFilter : WidgetContent
}

data class WidgetRenderSpec(
    val widgetId: Int,
    val style: WidgetStyle,
    val theme: WidgetTheme,
    val showNumber: Boolean,
    val showNextButton: Boolean,
    val provider: ComponentName,
)

object WidgetRenderer {

    fun build(context: Context, spec: WidgetRenderSpec, content: WidgetContent, compactHint: Boolean): RemoteViews {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // O lançador escolhe a variante mais adequada ao tamanho atual do widget.
            RemoteViews(
                mapOf(
                    SizeF(50f, 36f) to single(context, spec, content, compact = true),
                    fullSize(spec.style) to single(context, spec, content, compact = false),
                ),
            )
        } else {
            single(context, spec, content, compactHint)
        }
    }

    /** Tamanho mínimo (dp) para a variante completa de cada modelo. */
    fun fullSize(style: WidgetStyle): SizeF = when (style) {
        WidgetStyle.ISOLATED -> SizeF(90f, 40f)
        WidgetStyle.EDITORIAL, WidgetStyle.ROTATING -> SizeF(150f, 58f)
        WidgetStyle.BOTANICAL -> SizeF(100f, 112f)
    }

    private fun layoutFor(style: WidgetStyle) = when (style) {
        WidgetStyle.ISOLATED -> R.layout.widget_isolated
        WidgetStyle.EDITORIAL -> R.layout.widget_editorial
        WidgetStyle.ROTATING -> R.layout.widget_rotating
        WidgetStyle.BOTANICAL -> R.layout.widget_botanical
    }

    /** Ilustração do widget orgânico, estável para cada palavra. */
    private fun artFor(wordId: Long): Pair<Int, Int> {
        val arts = listOf(
            R.drawable.art_sprig_ink to R.drawable.art_sprig_wash,
            R.drawable.art_ginkgo_ink to R.drawable.art_ginkgo_wash,
            R.drawable.art_fern_ink to R.drawable.art_fern_wash,
            R.drawable.art_flower_ink to R.drawable.art_flower_wash,
            R.drawable.art_moth_ink to R.drawable.art_moth_wash,
            R.drawable.art_olive_ink to R.drawable.art_olive_wash,
            R.drawable.art_seedhead_ink to R.drawable.art_seedhead_wash,
        )
        return arts[wordId.mod(arts.size.toLong()).toInt()]
    }

    private fun single(context: Context, spec: WidgetRenderSpec, content: WidgetContent, compact: Boolean): RemoteViews {
        val palette = WidgetPalette.of(spec.theme)
        val views = RemoteViews(context.packageName, layoutFor(spec.style))
        views.setInt(R.id.widget_root, "setBackgroundResource", palette.background)

        val word = content as? WidgetContent.Word
        val text = when (content) {
            is WidgetContent.Word -> content.text
            WidgetContent.EmptyLibrary -> context.getString(R.string.widget_empty_library)
            WidgetContent.EmptyFilter -> context.getString(R.string.widget_empty_filter)
        }
        val multi = content !is WidgetContent.Word || text.trim().contains(' ')
        views.setViewVisibility(R.id.word_single, if (multi) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.word_multi, if (multi) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.word_single, text)
        views.setTextViewText(R.id.word_multi, text)
        views.setTextColor(R.id.word_single, palette.word)
        views.setTextColor(R.id.word_multi, if (word == null) palette.meta else palette.word)
        val description = word?.let { listOfNotNull(it.text, it.language).joinToString(", ") } ?: text
        views.setContentDescription(R.id.word_single, description)
        views.setContentDescription(R.id.word_multi, description)

        fun meta(id: Int, value: String?, color: Int) {
            if (value.isNullOrBlank() || compact) {
                views.setViewVisibility(id, View.GONE)
            } else {
                views.setViewVisibility(id, View.VISIBLE)
                views.setTextViewText(id, value)
                views.setTextColor(id, color)
            }
        }
        when (spec.style) {
            WidgetStyle.ISOLATED -> Unit
            WidgetStyle.EDITORIAL -> {
                meta(R.id.meta_language, word?.language?.lowercase(), palette.hand)
                meta(R.id.meta_original, word?.let { w ->
                    listOfNotNull(w.originalScript, w.transliteration?.let { "($it)" }).joinToString("  ").ifBlank { null }
                }, palette.meta)
                meta(R.id.meta_number, if (spec.showNumber) word?.catalogLabel?.replace("Nº ", "") else null, palette.meta)
                tint(views, R.id.margin_a, palette.margin, compact = false)
                tint(views, R.id.margin_b, palette.margin, compact = false)
            }
            WidgetStyle.ROTATING -> {
                meta(R.id.meta_number, if (spec.showNumber) word?.positionLabel else null, palette.accent)
                meta(R.id.meta_collection, (word?.collectionName ?: word?.language)?.lowercase(), palette.hand)
            }
            WidgetStyle.BOTANICAL -> {
                meta(R.id.meta_language, word?.language?.lowercase(), palette.hand)
                val (ink, wash) = artFor(word?.wordId ?: 0)
                views.setViewVisibility(R.id.art_frame, if (compact) View.GONE else View.VISIBLE)
                views.setImageViewResource(R.id.art_ink, ink)
                views.setImageViewResource(R.id.art_wash, wash)
                views.setInt(R.id.art_ink, "setColorFilter", palette.pen)
                views.setInt(R.id.art_wash, "setColorFilter", palette.wash)
            }
        }

        // Botão "próxima palavra"
        val showNext = spec.showNextButton && word != null
        views.setViewVisibility(R.id.next_button, if (showNext) View.VISIBLE else View.GONE)
        if (showNext) {
            views.setInt(R.id.next_button, "setColorFilter", palette.accent)
            views.setOnClickPendingIntent(R.id.next_button, nextIntent(context, spec))
        }

        // Toque: abre a ficha, o cadastro (biblioteca vazia) ou a configuração (filtro vazio)
        val tap = when (content) {
            is WidgetContent.Word -> openUri(context, "solomus://word/${content.wordId}", spec.widgetId)
            WidgetContent.EmptyLibrary -> openUri(context, "solomus://add", spec.widgetId)
            WidgetContent.EmptyFilter -> configureIntent(context, spec.widgetId)
        }
        views.setOnClickPendingIntent(R.id.widget_root, tap)
        return views
    }

    private fun tint(views: RemoteViews, id: Int, color: Int, compact: Boolean) {
        views.setViewVisibility(id, if (compact) View.GONE else View.VISIBLE)
        views.setInt(id, "setColorFilter", color)
    }

    private fun flags() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun nextIntent(context: Context, spec: WidgetRenderSpec): PendingIntent {
        val intent = Intent(WordWidgetProvider.ACTION_NEXT_WORD).apply {
            component = spec.provider
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, spec.widgetId)
            // Data única por widget para que cada PendingIntent seja distinto.
            data = Uri.parse("solomus-widget://next/${spec.widgetId}")
        }
        return PendingIntent.getBroadcast(context, spec.widgetId, intent, flags())
    }

    private fun openUri(context: Context, uri: String, widgetId: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(context, widgetId, intent, flags())
    }

    private fun configureIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            data = Uri.parse("solomus-widget://configure/$widgetId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(context, widgetId + 100_000, intent, flags())
    }
}
