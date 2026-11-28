package com.solomus.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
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

/**
 * Ilustrações do caderno (geradas por tools/illustrations.py): uma camada de tinta de pena
 * e uma de aguada, tingidas separadamente com as cores do tema.
 */
enum class Botanical(@DrawableRes val ink: Int, @DrawableRes val wash: Int, val label: String) {
    SPRIG(R.drawable.art_sprig_ink, R.drawable.art_sprig_wash, "ramo"),
    FERN(R.drawable.art_fern_ink, R.drawable.art_fern_wash, "samambaia"),
    GINKGO(R.drawable.art_ginkgo_ink, R.drawable.art_ginkgo_wash, "ginkgo"),
    FLOWER(R.drawable.art_flower_ink, R.drawable.art_flower_wash, "flor do campo"),
    SEEDHEAD(R.drawable.art_seedhead_ink, R.drawable.art_seedhead_wash, "dente-de-leão"),
    OLIVE(R.drawable.art_olive_ink, R.drawable.art_olive_wash, "oliveira"),
    MOTH(R.drawable.art_moth_ink, R.drawable.art_moth_wash, "mariposa"),
    QUILL(R.drawable.art_quill_ink, R.drawable.art_quill_wash, "pena de escrever"),
    COMPASS(R.drawable.art_compass_ink, R.drawable.art_compass_wash, "rosa dos ventos"),
    CORNER(R.drawable.art_corner_ink, R.drawable.art_corner_wash, "ramo de canto"),
    ;

    companion object {
        /** Mantido por compatibilidade com chamadas antigas. */
        val LEAF = GINKGO

        private val rotation = listOf(SPRIG, FERN, GINKGO, FLOWER, SEEDHEAD, OLIVE, MOTH)

        /** Escolha estável de ilustração a partir de um número (ex.: id da palavra). */
        fun forSeed(seed: Long): Botanical = rotation[(seed.mod(rotation.size.toLong())).toInt()]
    }
}

/** Símbolos de coleção. */
enum class BotanicalSymbol(val key: String, @DrawableRes val res: Int, val label: String) {
    LEAF("leaf", R.drawable.symbol_leaf, "Folha"),
    FERN("fern", R.drawable.symbol_fern, "Samambaia"),
    FLOWER("flower", R.drawable.symbol_flower, "Flor"),
    SPRIG("sprig", R.drawable.symbol_sprig, "Ramo"),
    GINKGO("ginkgo", R.drawable.symbol_ginkgo, "Ginkgo"),
    SEED("seed", R.drawable.symbol_seed, "Semente"),
    MOTH("moth", R.drawable.symbol_moth, "Mariposa"),
    MOON("moon", R.drawable.symbol_moon, "Lua"),
    FEATHER("feather", R.drawable.symbol_feather, "Pena"),
    WAVE("wave", R.drawable.symbol_wave, "Água"),
    SUN("sun", R.drawable.symbol_sun, "Sol"),
    COMPASS("compass", R.drawable.symbol_compass, "Bússola"),
    BOOK("book", R.drawable.symbol_book, "Livro"),
    TREE("tree", R.drawable.symbol_tree, "Árvore"),
    MOUNTAIN("mountain", R.drawable.symbol_mountain, "Montanha"),
    STAR("star", R.drawable.symbol_star, "Estrela"),
    SHELL("shell", R.drawable.symbol_shell, "Concha"),
    MUSHROOM("mushroom", R.drawable.symbol_mushroom, "Cogumelo"),
    BIRD("bird", R.drawable.symbol_bird, "Pássaro"),
    KEY("key", R.drawable.symbol_key, "Chave"),
    ENVELOPE("envelope", R.drawable.symbol_envelope, "Carta"),
    CUP("cup", R.drawable.symbol_cup, "Xícara"),
    DROP("drop", R.drawable.symbol_drop, "Gota"),
    CANDLE("candle", R.drawable.symbol_candle, "Vela"),
    LANTERN("lantern", R.drawable.symbol_lantern, "Lanterna"),
    HOURGLASS("hourglass", R.drawable.symbol_hourglass, "Ampulheta"),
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
    tint: Color = Solomus.palette.pen,
    wash: Color = Solomus.palette.wash,
    alpha: Float = 1f,
) {
    if (!Solomus.appearance.ornaments && art != Botanical.CORNER) return
    Box(modifier.size(size).alpha(alpha * Solomus.palette.ornamentLevel.coerceAtLeast(0.6f))) {
        Image(painterResource(art.wash), null, Modifier.matchParentSize(), colorFilter = ColorFilter.tint(wash))
        Image(painterResource(art.ink), null, Modifier.matchParentSize(), colorFilter = ColorFilter.tint(tint))
    }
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
