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
    @ColorInt val hand: Int,
    @ColorInt val margin: Int,
    @ColorInt val pen: Int,
    @ColorInt val wash: Int,
) {
    companion object {
        private fun c(v: Long) = v.toInt()

        fun of(theme: WidgetTheme): WidgetPalette = when (theme) {
            WidgetTheme.CADERNO -> WidgetPalette(R.drawable.widget_bg_caderno, c(0xFF23262E), c(0xFF6B707C), c(0xFF2F4A6B), c(0xFFA25B3C), c(0xFFC98A73), c(0xFF2C3340), c(0xFF9DB08A))
            WidgetTheme.HERBARIO -> WidgetPalette(R.drawable.widget_bg_herbario, c(0xFF2D3326), c(0xFF6C7560), c(0xFF5E6E4E), c(0xFFA0603F), c(0xFFC49A7C), c(0xFF3A3F2F), c(0xFF9BAF84))
            WidgetTheme.PAPEL -> WidgetPalette(R.drawable.widget_bg_papel, c(0xFF3B2E22), c(0xFF7D6A54), c(0xFF7A5A3A), c(0xFF8E4F34), c(0xFFB9785B), c(0xFF4A3828), c(0xFFC4A77A))
            WidgetTheme.OLIVA -> WidgetPalette(R.drawable.widget_bg_oliva, c(0xFF2F2F1E), c(0xFF6E6A4C), c(0xFF66672C), c(0xFFB08A50), c(0xFFC3A170), c(0xFF3B3B24), c(0xFFA9A86A))
            WidgetTheme.TERRACOTA -> WidgetPalette(R.drawable.widget_bg_terracota, c(0xFF3A2A22), c(0xFF83675A), c(0xFFA4553A), c(0xFF6E7A52), c(0xFFC9876B), c(0xFF4A3026), c(0xFFD9A084))
            WidgetTheme.EDITORIAL -> WidgetPalette(R.drawable.widget_bg_editorial, c(0xFF1E1E1C), c(0xFF6B6A64), c(0xFF8A3B33), c(0xFF8A3B33), c(0xFFD7A39C), c(0xFF2A2A27), c(0xFFC9C5BA))
            WidgetTheme.KRAFT -> WidgetPalette(R.drawable.widget_bg_kraft, c(0xFF2B2117), c(0xFF5A4733), c(0xFF3E5236), c(0xFF8C3F2B), c(0xFF9E5A3E), c(0xFF2E2418), c(0xFF7D8B5C))
            WidgetTheme.VIAGEM -> WidgetPalette(R.drawable.widget_bg_viagem, c(0xFF1F2A33), c(0xFF5A6A76), c(0xFF2E6170), c(0xFFB27A2E), c(0xFFD29A5A), c(0xFF24323C), c(0xFF8FB3B5))
            WidgetTheme.NOTURNO -> WidgetPalette(R.drawable.widget_bg_noturno, c(0xFFEAE4D2), c(0xFFA9A68F), c(0xFFB3C196), c(0xFFD69A78), c(0xFF7A4E3E), c(0xFFCFC8B2), c(0xFF5B6B4C))
            WidgetTheme.CLEAR_LIGHT -> WidgetPalette(R.drawable.widget_bg_clear_light, c(0xFFFFFCF2), c(0xE6F1EBDC), c(0xFFF1EBDC), c(0xFFF6E3C8), c(0x99F1EBDC), c(0xFFF1EBDC), c(0x66F1EBDC))
            WidgetTheme.CLEAR_DARK -> WidgetPalette(R.drawable.widget_bg_clear_dark, c(0xFF22261E), c(0xE63A4034), c(0xFF3A4034), c(0xFF7A3B2A), c(0x993A4034), c(0xFF3A4034), c(0x553A4034))
        }
    }
}
