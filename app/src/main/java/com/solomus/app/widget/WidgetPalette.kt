package com.solomus.app.widget

import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import com.solomus.app.R
import com.solomus.app.data.settings.WidgetTheme

/** Cores e fundo de cada tema de widget (RemoteViews só aceita valores simples). */
data class WidgetPalette(
    @DrawableRes val background: Int,
    @ColorInt val word: Int,
    @ColorInt val meta: Int,
    @ColorInt val accent: Int,
    @ColorInt val ornament: Int,
) {
    companion object {
        fun of(theme: WidgetTheme): WidgetPalette = when (theme) {
            WidgetTheme.HERBARIO -> WidgetPalette(
                R.drawable.widget_bg_herbario, 0xFF2D3326.toInt(), 0xFF6C7560.toInt(), 0xFF5E6E4E.toInt(), 0xFF8A9A74.toInt(),
            )
            WidgetTheme.PAPEL -> WidgetPalette(
                R.drawable.widget_bg_papel, 0xFF3B2E22.toInt(), 0xFF7D6A54.toInt(), 0xFF8A5F3C.toInt(), 0xFFA88A62.toInt(),
            )
            WidgetTheme.OLIVA -> WidgetPalette(
                R.drawable.widget_bg_oliva, 0xFF2F2F1E.toInt(), 0xFF6E6A4C.toInt(), 0xFF6B6B2E.toInt(), 0xFF8E8C52.toInt(),
            )
            WidgetTheme.TERRACOTA -> WidgetPalette(
                R.drawable.widget_bg_terracota, 0xFF3A2A22.toInt(), 0xFF83675A.toInt(), 0xFFA4553A.toInt(), 0xFFC07A5C.toInt(),
            )
            WidgetTheme.EDITORIAL -> WidgetPalette(
                R.drawable.widget_bg_editorial, 0xFF1E1E1C.toInt(), 0xFF6B6A64.toInt(), 0xFF8A3B33.toInt(), 0xFF9C9A92.toInt(),
            )
            WidgetTheme.NOTURNO -> WidgetPalette(
                R.drawable.widget_bg_noturno, 0xFFEAE4D2.toInt(), 0xFFA9A68F.toInt(), 0xFFB3C196.toInt(), 0xFF7F8E6C.toInt(),
            )
            WidgetTheme.CLEAR_LIGHT -> WidgetPalette(
                R.drawable.widget_bg_clear_light, 0xFFFFFCF2.toInt(), 0xE6F1EBDC.toInt(), 0xFFF1EBDC.toInt(), 0xCCF1EBDC.toInt(),
            )
            WidgetTheme.CLEAR_DARK -> WidgetPalette(
                R.drawable.widget_bg_clear_dark, 0xFF22261E.toInt(), 0xE63A4034.toInt(), 0xFF3A4034.toInt(), 0xCC3A4034.toInt(),
            )
        }
    }
}
