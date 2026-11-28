package com.solomus.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.solomus.app.R
import com.solomus.app.ui.theme.Solomus

/** Ilustrações botânicas de página (traço de gravura). */
enum class Botanical(@DrawableRes val res: Int) {
    SPRIG(R.drawable.botanical_sprig),
    FERN(R.drawable.botanical_fern),
    LEAF(R.drawable.botanical_leaf),
    FLOWER(R.drawable.botanical_flower),
    SEEDHEAD(R.drawable.botanical_seedhead),
    OLIVE(R.drawable.botanical_olive),
    CORNER(R.drawable.botanical_corner),
    ;

    companion object {
        /** Escolha estável de ilustração a partir de um número (ex.: id da palavra). */
        fun forSeed(seed: Long): Botanical {
            val options = listOf(SPRIG, FERN, FLOWER, SEEDHEAD, OLIVE, LEAF)
            return options[(seed.mod(options.size.toLong())).toInt()]
        }
    }
}

/** Símbolos de coleção. */
enum class BotanicalSymbol(val key: String, @DrawableRes val res: Int, val label: String) {
    LEAF("leaf", R.drawable.symbol_leaf, "Folha"),
    FERN("fern", R.drawable.symbol_fern, "Samambaia"),
    FLOWER("flower", R.drawable.symbol_flower, "Flor"),
    SPRIG("sprig", R.drawable.symbol_sprig, "Ramo"),
    SEED("seed", R.drawable.symbol_seed, "Semente"),
    MOON("moon", R.drawable.symbol_moon, "Lua"),
    FEATHER("feather", R.drawable.symbol_feather, "Pena"),
    WAVE("wave", R.drawable.symbol_wave, "Água"),
    SUN("sun", R.drawable.symbol_sun, "Sol"),
    BOOK("book", R.drawable.symbol_book, "Livro"),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key }
    }
}

@Composable
fun BotanicalArt(
    art: Botanical,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = Solomus.palette.botanical,
    alpha: Float = 1f,
) {
    if (!Solomus.appearance.ornaments && art != Botanical.CORNER) return
    Image(
        painter = painterResource(art.res),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size).alpha(alpha * Solomus.palette.ornamentLevel.coerceAtLeast(0.6f)),
    )
}

@Composable
fun SymbolIcon(symbol: BotanicalSymbol, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(symbol.res),
        contentDescription = symbol.label,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}
