package com.solomus.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.solomus.app.R
import com.solomus.app.data.settings.AppSettings
import com.solomus.app.data.settings.CardStyle
import com.solomus.app.data.settings.DarkMode
import com.solomus.app.data.settings.FontChoice
import com.solomus.app.data.settings.PageStyle
import com.solomus.app.data.settings.ThemeKey

object Fonts {
    val Cormorant = FontFamily(
        Font(R.font.cormorant_light, FontWeight.Light),
        Font(R.font.cormorant_medium, FontWeight.Normal),
        Font(R.font.cormorant_medium, FontWeight.Medium),
        Font(R.font.cormorant_semibold, FontWeight.SemiBold),
        Font(R.font.cormorant_semibold, FontWeight.Bold),
        Font(R.font.cormorant_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.cormorant_medium_italic, FontWeight.Medium, FontStyle.Italic),
    )
    val Garamond = FontFamily(
        Font(R.font.ebgaramond_regular, FontWeight.Normal),
        Font(R.font.ebgaramond_medium, FontWeight.Medium),
        Font(R.font.ebgaramond_semibold, FontWeight.SemiBold),
        Font(R.font.ebgaramond_semibold, FontWeight.Bold),
        Font(R.font.ebgaramond_italic, FontWeight.Normal, FontStyle.Italic),
    )
    val Inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_semibold, FontWeight.Bold),
    )
    val Mono = FontFamily(Font(R.font.jetbrains_mono_regular, FontWeight.Normal))
    /** Letra de mão para anotações de margem, datas e marcações do caderno. */
    val Hand = FontFamily(
        Font(R.font.caveat_regular, FontWeight.Normal),
        Font(R.font.caveat_semibold, FontWeight.SemiBold),
        Font(R.font.caveat_semibold, FontWeight.Bold),
    )
}

private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** Escala tipográfica editorial. A palavra é sempre a protagonista. */
@Immutable
data class SolomusType(
    val display: FontFamily,
    val wordHero: TextStyle,
    val wordLarge: TextStyle,
    val wordMedium: TextStyle,
    val wordSmall: TextStyle,
    val title: TextStyle,
    val titleItalic: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val quote: TextStyle,
    val label: TextStyle,
    val meta: TextStyle,
    val metaSmall: TextStyle,
    val mono: TextStyle,
    /** Anotação manuscrita (ou itálico serifado, se o usuário desativar a letra de mão). */
    val hand: TextStyle,
) {
    companion object {
        fun create(choice: FontChoice, handwriting: Boolean = true): SolomusType {
            val display = when (choice) {
                FontChoice.CORMORANT -> Fonts.Cormorant
                FontChoice.GARAMOND -> Fonts.Garamond
                FontChoice.SYSTEM_SERIF -> FontFamily.Serif
            }
            // Cormorant tem desenho mais leve e menor: compensamos no tamanho e no peso.
            val scale = if (choice == FontChoice.CORMORANT) 1f else 0.9f
            val heavy = if (choice == FontChoice.CORMORANT) FontWeight.Medium else FontWeight.Normal
            val bodyFamily = if (choice == FontChoice.SYSTEM_SERIF) FontFamily.Serif else Fonts.Garamond
            return SolomusType(
                display = display,
                wordHero = TextStyle(fontFamily = display, fontWeight = heavy, fontSize = (66 * scale).sp, lineHeight = 1.0.em, letterSpacing = (-0.01).em, lineHeightStyle = tight),
                wordLarge = TextStyle(fontFamily = display, fontWeight = heavy, fontSize = (44 * scale).sp, lineHeight = 1.05.em, lineHeightStyle = tight),
                wordMedium = TextStyle(fontFamily = display, fontWeight = heavy, fontSize = (30 * scale).sp, lineHeight = 1.1.em),
                wordSmall = TextStyle(fontFamily = display, fontWeight = heavy, fontSize = (23 * scale).sp, lineHeight = 1.15.em),
                title = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = (30 * scale).sp, lineHeight = 1.1.em),
                titleItalic = TextStyle(fontFamily = display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal, fontSize = (22 * scale).sp, lineHeight = 1.25.em),
                body = TextStyle(fontFamily = bodyFamily, fontSize = 17.sp, lineHeight = 1.5.em),
                bodySmall = TextStyle(fontFamily = bodyFamily, fontSize = 15.sp, lineHeight = 1.45.em),
                quote = TextStyle(fontFamily = bodyFamily, fontStyle = FontStyle.Italic, fontSize = 17.sp, lineHeight = 1.5.em),
                label = TextStyle(fontFamily = Fonts.Inter, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, letterSpacing = 0.18.em, lineHeight = 1.3.em),
                meta = TextStyle(fontFamily = Fonts.Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 1.4.em),
                metaSmall = TextStyle(fontFamily = Fonts.Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 1.35.em),
                mono = TextStyle(fontFamily = Fonts.Mono, fontSize = 13.sp, lineHeight = 1.4.em),
                hand = if (handwriting) {
                    TextStyle(fontFamily = Fonts.Hand, fontSize = 21.sp, lineHeight = 1.2.em)
                } else {
                    TextStyle(fontFamily = display, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 1.25.em)
                },
            )
        }
    }
}

@Immutable
data class Appearance(
    val cardStyle: CardStyle,
    val paperTexture: Boolean,
    val ornaments: Boolean,
    val pageStyle: PageStyle = PageStyle.DOTTED,
    val marginLine: Boolean = true,
)

val LocalPalette = staticCompositionLocalOf { Palettes.Caderno }
val LocalType = staticCompositionLocalOf { SolomusType.create(FontChoice.CORMORANT) }
val LocalAppearance = staticCompositionLocalOf { Appearance(CardStyle.INDEX, paperTexture = true, ornaments = true) }

object Solomus {
    val palette: SolomusPalette @Composable get() = LocalPalette.current
    val type: SolomusType @Composable get() = LocalType.current
    val appearance: Appearance @Composable get() = LocalAppearance.current
}

fun resolvePalette(settings: AppSettings, systemDark: Boolean): SolomusPalette {
    val dark = when (settings.darkMode) {
        DarkMode.SYSTEM -> systemDark
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }
    return if (dark) Palettes.Noturno else Palettes.of(settings.theme).let {
        // Quando o usuário escolhe "Noturno" e força o modo claro, usamos o Herbário.
        if (settings.theme == ThemeKey.NOTURNO && settings.darkMode == DarkMode.LIGHT) Palettes.Caderno else it
    }
}

private fun SolomusPalette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = ink,
        secondary = secondary, onSecondary = paper, secondaryContainer = accentSoft, onSecondaryContainer = ink,
        tertiary = wine, onTertiary = paper,
        background = paper, onBackground = ink,
        surface = paper, onSurface = ink, surfaceVariant = paperDeep, onSurfaceVariant = inkSoft,
        surfaceContainerLowest = surfaceRaised, surfaceContainerLow = surface, surfaceContainer = surface,
        surfaceContainerHigh = surfaceRaised, surfaceContainerHighest = paperDeep,
        surfaceBright = surfaceRaised, surfaceDim = paperDeep,
        inverseSurface = ink, inverseOnSurface = paper, inversePrimary = accentSoft,
        outline = inkFaint, outlineVariant = rule,
        error = wine, onError = paper, errorContainer = accentSoft, onErrorContainer = wine,
        scrim = ink.copy(alpha = 0.4f),
    )
}

@Composable
fun SolomusTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val palette = resolvePalette(settings, isSystemInDarkTheme())
    val type = remember(settings.font, settings.handwriting) { SolomusType.create(settings.font, settings.handwriting) }
    val appearance = Appearance(
        cardStyle = settings.cardStyle,
        paperTexture = settings.paperTexture,
        ornaments = settings.ornaments && palette.ornamentLevel > 0.5f,
        pageStyle = settings.pageStyle,
        marginLine = settings.marginLine,
    )
    val typography = remember(type) {
        Typography(
            displayLarge = type.wordHero, displayMedium = type.wordLarge, displaySmall = type.wordMedium,
            headlineLarge = type.title, headlineMedium = type.wordMedium, headlineSmall = type.wordSmall,
            titleLarge = type.wordSmall, titleMedium = type.meta.copy(fontWeight = FontWeight.Medium, fontSize = 16.sp),
            titleSmall = type.meta.copy(fontWeight = FontWeight.Medium),
            bodyLarge = type.body, bodyMedium = type.meta, bodySmall = type.metaSmall,
            labelLarge = type.meta.copy(fontWeight = FontWeight.Medium), labelMedium = type.metaSmall.copy(fontWeight = FontWeight.Medium),
            labelSmall = type.label,
        )
    }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalType provides type,
        LocalAppearance provides appearance,
    ) {
        MaterialTheme(colorScheme = palette.toColorScheme(), typography = typography, content = content)
    }
}
