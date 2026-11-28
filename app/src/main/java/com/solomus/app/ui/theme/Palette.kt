package com.solomus.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.solomus.app.data.settings.ThemeKey

/**
 * Tokens de cor do Solomus. Os nomes descrevem a função, não a cor:
 * - paper: fundo das páginas; paperDeep: faixas e áreas recuadas
 * - surface: cartões; surfaceRaised: folhas em destaque
 * - ink / inkSoft / inkFaint: hierarquia de texto
 * - rule: filetes e divisórias; lines: pauta/pontilhado da página; margin: linha de margem do caderno
 * - accent: elementos interativos; accentSoft: fundos de seleção
 * - secondary: notas, numeração editorial, anotações à mão; wine: alertas discretos
 * - pen: traço das ilustrações; wash: aguada das ilustrações; botanical: ornamentos de uma cor
 * - tape: fita adesiva de papel (washi)
 */
@Immutable
data class SolomusPalette(
    val isDark: Boolean,
    val paper: Color,
    val paperDeep: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val rule: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val secondary: Color,
    val wine: Color,
    val botanical: Color,
    val pen: Color,
    val wash: Color,
    val margin: Color,
    val lines: Color,
    val tape: Color,
    val ornamentLevel: Float = 1f,
)

object Palettes {
    val Caderno = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF6F1E6), paperDeep = Color(0xFFECE4D3),
        surface = Color(0xFFFBF8F1), surfaceRaised = Color(0xFFFFFDF8),
        ink = Color(0xFF23262E), inkSoft = Color(0xFF4F5563), inkFaint = Color(0xFF8B8E95),
        rule = Color(0xFFD9D0BD),
        accent = Color(0xFF2F4A6B), onAccent = Color(0xFFFBF8F1), accentSoft = Color(0xFFDCE3EA),
        secondary = Color(0xFFA25B3C), wine = Color(0xFF7A3B3F), botanical = Color(0xFF7D8B6A),
        pen = Color(0xFF2C3340), wash = Color(0xFF9DB08A), margin = Color(0xFFC98A73), lines = Color(0xFFC9D2DA),
        tape = Color(0xFFE7D7A9),
    )
    val Herbario = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF3EEE2), paperDeep = Color(0xFFEAE3D2),
        surface = Color(0xFFF8F4EA), surfaceRaised = Color(0xFFFCFAF4),
        ink = Color(0xFF2B2E24), inkSoft = Color(0xFF5C6152), inkFaint = Color(0xFF8E9180),
        rule = Color(0xFFD5CDB7),
        accent = Color(0xFF5E6E4E), onAccent = Color(0xFFF8F4EA), accentSoft = Color(0xFFDDE2CF),
        secondary = Color(0xFFA0603F), wine = Color(0xFF7A3B3F), botanical = Color(0xFF7F906A),
        pen = Color(0xFF3A3F2F), wash = Color(0xFF9BAF84), margin = Color(0xFFC49A7C), lines = Color(0xFFD4D6C2),
        tape = Color(0xFFDCE0C4),
    )
    val Papel = SolomusPalette(
        isDark = false,
        paper = Color(0xFFEFE4CC), paperDeep = Color(0xFFE5D6B8),
        surface = Color(0xFFF5ECD7), surfaceRaised = Color(0xFFF9F2E2),
        ink = Color(0xFF3B2E22), inkSoft = Color(0xFF6B5843), inkFaint = Color(0xFF9A8670),
        rule = Color(0xFFD2BF9C),
        accent = Color(0xFF7A5A3A), onAccent = Color(0xFFF9F2E2), accentSoft = Color(0xFFE8D8B8),
        secondary = Color(0xFF8E4F34), wine = Color(0xFF74363A), botanical = Color(0xFF9A7E58),
        pen = Color(0xFF4A3828), wash = Color(0xFFC4A77A), margin = Color(0xFFB9785B), lines = Color(0xFFD9C8A6),
        tape = Color(0xFFD9C8A0),
    )
    val Oliva = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF2EEDF), paperDeep = Color(0xFFE7E0C8),
        surface = Color(0xFFF7F4E8), surfaceRaised = Color(0xFFFBF9F1),
        ink = Color(0xFF2F2F1E), inkSoft = Color(0xFF5E5C40), inkFaint = Color(0xFF908D70),
        rule = Color(0xFFD5CDB0),
        accent = Color(0xFF66672C), onAccent = Color(0xFFFBF9F1), accentSoft = Color(0xFFE2E0BE),
        secondary = Color(0xFFB08A50), wine = Color(0xFF7A3B3F), botanical = Color(0xFF878648),
        pen = Color(0xFF3B3B24), wash = Color(0xFFA9A86A), margin = Color(0xFFC3A170), lines = Color(0xFFDAD6BC),
        tape = Color(0xFFE3DDB5),
    )
    val Terracota = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF5EDE3), paperDeep = Color(0xFFEDDFD0),
        surface = Color(0xFFFAF4EC), surfaceRaised = Color(0xFFFDF9F4),
        ink = Color(0xFF3A2A22), inkSoft = Color(0xFF6E5447), inkFaint = Color(0xFF9F857A),
        rule = Color(0xFFE0CDBE),
        accent = Color(0xFFA4553A), onAccent = Color(0xFFFDF9F4), accentSoft = Color(0xFFF0D9CB),
        secondary = Color(0xFF6E7A52), wine = Color(0xFF7A3B3F), botanical = Color(0xFFB9785B),
        pen = Color(0xFF4A3026), wash = Color(0xFFD9A084), margin = Color(0xFFC9876B), lines = Color(0xFFE6D5C6),
        tape = Color(0xFFEBCDB8),
    )
    val Editorial = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF6F5F1), paperDeep = Color(0xFFECEAE4),
        surface = Color(0xFFFBFAF7), surfaceRaised = Color(0xFFFFFFFF),
        ink = Color(0xFF1E1E1C), inkSoft = Color(0xFF55544F), inkFaint = Color(0xFF8E8C85),
        rule = Color(0xFFDAD8D0),
        accent = Color(0xFF8A3B33), onAccent = Color(0xFFFBFAF7), accentSoft = Color(0xFFEEDDD9),
        secondary = Color(0xFF5E6E4E), wine = Color(0xFF8A3B33), botanical = Color(0xFF9C9A92),
        pen = Color(0xFF2A2A27), wash = Color(0xFFC9C5BA), margin = Color(0xFFD7A39C), lines = Color(0xFFE2E0D9),
        tape = Color(0xFFE6E2D6),
        ornamentLevel = 0.35f,
    )
    val Kraft = SolomusPalette(
        isDark = false,
        paper = Color(0xFFE2CFAE), paperDeep = Color(0xFFD6C09B),
        surface = Color(0xFFEBDCC0), surfaceRaised = Color(0xFFF2E6CF),
        ink = Color(0xFF2B2117), inkSoft = Color(0xFF5A4733), inkFaint = Color(0xFF8A7457),
        rule = Color(0xFFC4AB83),
        accent = Color(0xFF3E5236), onAccent = Color(0xFFF2E6CF), accentSoft = Color(0xFFD5CBA8),
        secondary = Color(0xFF8C3F2B), wine = Color(0xFF6E2E2E), botanical = Color(0xFF5F6B45),
        pen = Color(0xFF2E2418), wash = Color(0xFF7D8B5C), margin = Color(0xFF9E5A3E), lines = Color(0xFFCDB58E),
        tape = Color(0xFFF1E7D2),
    )
    val Viagem = SolomusPalette(
        isDark = false,
        paper = Color(0xFFF2F0E8), paperDeep = Color(0xFFE6E3D6),
        surface = Color(0xFFF8F7F1), surfaceRaised = Color(0xFFFDFCF8),
        ink = Color(0xFF1F2A33), inkSoft = Color(0xFF4A5A66), inkFaint = Color(0xFF85909A),
        rule = Color(0xFFD3D2C4),
        accent = Color(0xFF2E6170), onAccent = Color(0xFFF8F7F1), accentSoft = Color(0xFFD6E4E6),
        secondary = Color(0xFFB27A2E), wine = Color(0xFF7A3B3F), botanical = Color(0xFF6F8C86),
        pen = Color(0xFF24323C), wash = Color(0xFF8FB3B5), margin = Color(0xFFD29A5A), lines = Color(0xFFCFDBDF),
        tape = Color(0xFFEAD9AE),
    )
    val Noturno = SolomusPalette(
        isDark = true,
        paper = Color(0xFF1C211B), paperDeep = Color(0xFF161A15),
        surface = Color(0xFF242A22), surfaceRaised = Color(0xFF2B3229),
        ink = Color(0xFFEAE4D2), inkSoft = Color(0xFFBDB8A2), inkFaint = Color(0xFF8A8A76),
        rule = Color(0xFF3A4236),
        accent = Color(0xFFB3C196), onAccent = Color(0xFF1C211B), accentSoft = Color(0xFF34402F),
        secondary = Color(0xFFD69A78), wine = Color(0xFFD38E8E), botanical = Color(0xFF7F8E6C),
        pen = Color(0xFFCFC8B2), wash = Color(0xFF5B6B4C), margin = Color(0xFF7A4E3E), lines = Color(0xFF2C3329),
        tape = Color(0xFF4A4636),
    )

    fun of(key: ThemeKey): SolomusPalette = when (key) {
        ThemeKey.CADERNO -> Caderno
        ThemeKey.HERBARIO -> Herbario
        ThemeKey.PAPEL -> Papel
        ThemeKey.OLIVA -> Oliva
        ThemeKey.TERRACOTA -> Terracota
        ThemeKey.EDITORIAL -> Editorial
        ThemeKey.KRAFT -> Kraft
        ThemeKey.VIAGEM -> Viagem
        ThemeKey.NOTURNO -> Noturno
    }
}

/** Uma cor de coleção, com sua família. */
data class CollectionColor(val key: String, val label: String, val color: Color, val family: String)

/**
 * Cores das coleções, em famílias. As chaves antigas continuam válidas.
 * Pastéis e tons claros ganham uma versão “tinta” mais escura para textos e símbolos sobre o papel.
 */
object CollectionColors {
    const val INKS = "Tintas"
    const val EARTH = "Terrosos"
    const val NATURE = "Naturais"
    const val PASTEL = "Pastéis"

    val palette: List<CollectionColor> = listOf(
        CollectionColor("moss", "Musgo", Color(0xFF5E6E4E), INKS),
        CollectionColor("olive", "Oliva", Color(0xFF6B6B2E), INKS),
        CollectionColor("terracotta", "Terracota", Color(0xFFA4553A), INKS),
        CollectionColor("wine", "Vinho", Color(0xFF7A3B3F), INKS),
        CollectionColor("ink", "Azul-tinta", Color(0xFF2F4A6B), INKS),
        CollectionColor("slate", "Ardósia", Color(0xFF5D6B72), INKS),
        CollectionColor("lavender", "Lavanda", Color(0xFF7C6F8E), INKS),
        CollectionColor("sepia", "Sépia", Color(0xFF6F5338), EARTH),
        CollectionColor("bark", "Casca", Color(0xFF7A5A3A), EARTH),
        CollectionColor("rust", "Ferrugem", Color(0xFF9A4A2A), EARTH),
        CollectionColor("clay", "Argila", Color(0xFFC08A6A), EARTH),
        CollectionColor("ochre", "Ocre", Color(0xFFB08A3E), EARTH),
        CollectionColor("umber", "Terra de sombra", Color(0xFF5B4636), EARTH),
        CollectionColor("charcoal", "Carvão", Color(0xFF3E3B36), EARTH),
        CollectionColor("sage", "Sálvia", Color(0xFF8A9A7B), NATURE),
        CollectionColor("lichen", "Líquen", Color(0xFF8C9A6A), NATURE),
        CollectionColor("pine", "Pinho", Color(0xFF2F4F3E), NATURE),
        CollectionColor("sea", "Mar", Color(0xFF3F6E7A), NATURE),
        CollectionColor("plum", "Ameixa", Color(0xFF6B4462), NATURE),
        CollectionColor("honey", "Mel", Color(0xFFC58B2C), NATURE),
        CollectionColor("wheat", "Trigo", Color(0xFFC9A86A), NATURE),
        CollectionColor("rose", "Rosa-chá", Color(0xFFE4B7AE), PASTEL),
        CollectionColor("peach", "Pêssego", Color(0xFFEBC3A0), PASTEL),
        CollectionColor("sand", "Areia", Color(0xFFE2D3B5), PASTEL),
        CollectionColor("pistachio", "Pistache", Color(0xFFD4DBA8), PASTEL),
        CollectionColor("mint", "Menta", Color(0xFFBFD8C2), PASTEL),
        CollectionColor("sky", "Céu", Color(0xFFB8CEDC), PASTEL),
        CollectionColor("lilac", "Lilás", Color(0xFFC9BEDD), PASTEL),
        CollectionColor("mist", "Névoa", Color(0xFFCED0CB), PASTEL),
    )

    val families = listOf(INKS, EARTH, NATURE, PASTEL)

    /** Compatibilidade: pares (chave, cor). */
    val all: List<Pair<String, Color>> = palette.map { it.key to it.color }

    fun find(key: String?): CollectionColor = palette.firstOrNull { it.key == key } ?: palette.first()

    /** Cor de preenchimento (capas, faixas, marcadores). */
    fun of(key: String?): Color = find(key).color

    fun isLight(key: String?): Boolean = of(key).luminance() > 0.45f

    /** Cor para texto e símbolos sobre papel claro: pastéis são escurecidos até ficarem legíveis. */
    fun ink(key: String?): Color {
        val c = of(key)
        if (c.luminance() <= 0.3f) return c
        val k = if (c.luminance() > 0.45f) 0.46f else 0.72f
        return Color(c.red * k, c.green * k, c.blue * k, 1f)
    }

    /** Cor legível sobre a própria cor de preenchimento (capa do capítulo). */
    fun onFill(key: String?): Color = if (isLight(key)) ink(key) else Color(0xFFFBF8F1)
}
