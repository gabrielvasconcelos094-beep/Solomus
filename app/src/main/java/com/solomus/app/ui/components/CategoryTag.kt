package com.solomus.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus

/** Marca visual da categoria: símbolo na sua cor, ponto colorido ou ponto vazado. */
@Composable
fun CategoryMark(cat: CategoryEntity, size: Dp = 20.dp) {
    val sym = BotanicalSymbol.fromKey(cat.symbolKey)
    when {
        sym != null -> SymbolIcon(sym, if (cat.colorKey != null) CollectionColors.ink(cat.colorKey) else Solomus.palette.inkSoft, size)
        cat.colorKey != null -> Box(Modifier.size(size * 0.5f).clip(CircleShape).background(CollectionColors.of(cat.colorKey)))
        else -> Box(Modifier.size(size * 0.5f).clip(CircleShape).border(1.dp, Solomus.palette.inkFaint, CircleShape))
    }
}

/** Etiqueta de categoria com sua marca (cor/símbolo), quando definida. */
@Composable
fun CategoryTag(cat: CategoryEntity, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val p = Solomus.palette
    val border = cat.colorKey?.let { CollectionColors.of(it).copy(alpha = 0.6f) } ?: p.rule
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, border, RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cat.colorKey != null || cat.symbolKey != null) {
            CategoryMark(cat, 15.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(cat.name, style = Solomus.type.metaSmall, color = p.inkSoft, maxLines = 1)
    }
}
