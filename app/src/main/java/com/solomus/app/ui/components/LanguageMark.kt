package com.solomus.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.domain.LanguageNames
import com.solomus.app.ui.theme.Solomus

/** Selo de idioma: código em um oval de carimbo. Puramente visual (o nome é lido à parte). */
@Composable
fun LanguageSeal(language: LanguageEntity, modifier: Modifier = Modifier, color: Color = Solomus.palette.secondary) {
    val mark = LanguageNames.mark(language.code, language.name)
    Text(
        mark,
        style = Solomus.type.mono.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
        color = color,
        maxLines = 1,
        modifier = modifier
            .clearAndSetSemantics { }
            .border(0.9.dp, color.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Selo + nome do idioma (+ endônimo, opcional). */
@Composable
fun LanguageLine(language: LanguageEntity, modifier: Modifier = Modifier, showEndonym: Boolean = false, color: Color = Solomus.palette.secondary) {
    val endonym = if (showEndonym) LanguageNames.endonym(language.code)?.takeIf { !it.equals(language.name, true) } else null
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LanguageSeal(language, color = color)
        Spacer(Modifier.width(8.dp))
        SmallCaps(language.name, color = color)
        if (endonym != null) {
            Spacer(Modifier.width(8.dp))
            Text(endonym, style = Solomus.type.titleItalic.copy(fontSize = 15.sp), color = Solomus.palette.inkSoft, maxLines = 1)
        }
    }
}
