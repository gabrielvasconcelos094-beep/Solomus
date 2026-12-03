package com.solomus.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solomus.app.data.db.WordEntity
import com.solomus.app.domain.ImageFrame
import com.solomus.app.domain.WordImage
import com.solomus.app.ui.container
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Imagem da palavra, se houver. */
fun WordEntity.image(): WordImage? = imageFile?.let {
    WordImage(it, imageWidth ?: 0, imageHeight ?: 0, imageCaption.orEmpty(), ImageFrame.fromKey(imageStyle))
}

/** Papel fotográfico: um branco quente, igual em todos os temas (como uma Polaroid real). */
private val PhotoPaper = Color(0xFFFBFAF5)

/** Estado do carregamento: [bitmap] nulo e [missing] falso enquanto carrega. */
class WordBitmap(val bitmap: ImageBitmap?, val missing: Boolean)

@Composable
fun rememberWordBitmapState(file: String?, maxEdgePx: Int): WordBitmap {
    val context = LocalContext.current
    var state by remember(file, maxEdgePx) { mutableStateOf(WordBitmap(null, false)) }
    LaunchedEffect(file, maxEdgePx) {
        val bmp = if (file == null) null else withContext(Dispatchers.IO) {
            runCatching { context.container().images.load(file, maxEdgePx)?.asImageBitmap() }.getOrNull()
        }
        state = WordBitmap(bmp, missing = file != null && bmp == null)
    }
    return state
}

@Composable
fun rememberWordBitmap(file: String?, maxEdgePx: Int): ImageBitmap? = rememberWordBitmapState(file, maxEdgePx).bitmap

/**
 * Imagem que não está mais no aparelho (ex.: biblioteca restaurada só com o texto, ou pelo backup
 * do Android, que não leva as fotos). A palavra continua íntegra; a moldura mostra o aviso.
 */
@Composable
private fun MissingImage(modifier: Modifier = Modifier) {
    Box(modifier.semantics { contentDescription = "Imagem não encontrada neste aparelho" }, contentAlignment = Alignment.Center) {
        Text(
            "imagem não encontrada\nneste aparelho",
            style = Solomus.type.metaSmall, color = Color(0xFF7A7466), textAlign = TextAlign.Center,
            modifier = Modifier.padding(12.dp),
        )
    }
}

private fun ratioOf(image: WordImage, bitmap: ImageBitmap?): Float {
    val r = if (image.width > 0 && image.height > 0) image.width.toFloat() / image.height
    else bitmap?.let { it.width.toFloat() / it.height } ?: 1f
    return r.coerceIn(0.4f, 2.5f)
}

/**
 * Fotografia instantânea: imagem com borda clara e margem inferior maior, onde a legenda
 * é escrita à mão. Levemente inclinada, como colada no caderno.
 */
@Composable
fun PolaroidFrame(
    image: WordImage,
    width: Dp,
    modifier: Modifier = Modifier,
    rotation: Float = -2f,
    caption: String? = image.caption.ifBlank { null },
    tape: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val loaded = rememberWordBitmapState(image.file, 1400)
    val bitmap = loaded.bitmap
    val pad = width * 0.055f
    Box(modifier.width(width + 12.dp)) {
        Column(
            Modifier
                .padding(top = 10.dp, start = 6.dp, end = 6.dp)
                .rotate(rotation)
                .shadow(3.dp, RoundedCornerShape(1.dp))
                .background(PhotoPaper)
                .then(if (onClick != null) Modifier.clickable(role = Role.Image, onClickLabel = "Ampliar imagem", onClick = onClick) else Modifier)
                .padding(start = pad, end = pad, top = pad, bottom = pad * 0.6f)
                .width(width - pad * 2)
                .semantics(mergeDescendants = true) { contentDescription = caption ?: "Imagem da palavra" },
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(ratioOf(image, bitmap)).background(Color(0xFFE9E5DA))) {
                bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (loaded.missing) MissingImage(Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxWidth().height(width * 0.17f), contentAlignment = Alignment.Center) {
                caption?.let {
                    Text(
                        it, style = Solomus.type.hand.copy(fontSize = (width.value * 0.075f).coerceIn(14f, 22f).sp),
                        color = Color(0xFF2C3340), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (tape) Tape(Modifier.align(Alignment.TopCenter), width = width * 0.36f, rotation = rotation + 3f)
    }
}

/**
 * Prancha: para ilustrações, gravuras e reproduções. Moldura fina dupla e legenda em versalete,
 * como as figuras de um livro.
 */
@Composable
fun PlateFrame(
    image: WordImage,
    modifier: Modifier = Modifier,
    caption: String? = image.caption.ifBlank { null },
    onClick: (() -> Unit)? = null,
) {
    val p = Solomus.palette
    val loaded = rememberWordBitmapState(image.file, 1400)
    val bitmap = loaded.bitmap
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .border(1.dp, p.inkFaint.copy(alpha = 0.6f))
                .padding(4.dp)
                .border(0.6.dp, p.rule)
                .padding(10.dp)
                .then(if (onClick != null) Modifier.clickable(role = Role.Image, onClickLabel = "Ampliar imagem", onClick = onClick) else Modifier)
                .semantics { contentDescription = caption ?: "Imagem da palavra" },
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(ratioOf(image, bitmap)).background(p.paperDeep)) {
                bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                if (loaded.missing) MissingImage(Modifier.fillMaxSize())
            }
        }
        caption?.let {
            Spacer(Modifier.height(8.dp))
            Text("fig. — ${it.uppercase()}", style = Solomus.type.label, color = p.inkSoft, textAlign = TextAlign.Center)
        }
    }
}

/** Escolhe a moldura conforme o estilo da imagem. */
@Composable
fun WordImageView(image: WordImage, width: Dp, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    when (image.frame) {
        ImageFrame.POLAROID -> PolaroidFrame(image, width, modifier, onClick = onClick)
        ImageFrame.PLATE -> PlateFrame(image, modifier.width(width), onClick = onClick)
    }
}

/** Miniatura discreta para listas e cartões (recorte central; a proporção completa fica na ficha). */
@Composable
fun WordThumbnail(file: String, size: Dp, modifier: Modifier = Modifier, ratio: Float = 1f) {
    val bitmap = rememberWordBitmap(file, 360)
    Box(
        modifier
            .width(size)
            .aspectRatio(ratio)
            .shadow(1.dp, RoundedCornerShape(1.dp))
            .background(PhotoPaper)
            .padding(3.dp),
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFFE9E5DA))) {
            bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

/** Visualização ampliada, sem recortes: a imagem inteira sobre o papel. */
@Composable
fun ImageViewer(image: WordImage, onDismiss: () -> Unit) {
    val p = Solomus.palette
    val bitmap = rememberWordBitmap(image.file, 2048)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(p.paper.copy(alpha = 0.97f))
                .clickable(role = Role.Button, onClickLabel = "Fechar", onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                bitmap?.let {
                    Image(
                        it, image.caption.ifBlank { "Imagem da palavra" },
                        Modifier.fillMaxWidth().aspectRatio(ratioOf(image, it)), contentScale = ContentScale.Fit,
                    )
                }
                if (image.caption.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    HandNote(image.caption, color = p.inkSoft, rotation = 0f)
                }
            }
        }
    }
}
