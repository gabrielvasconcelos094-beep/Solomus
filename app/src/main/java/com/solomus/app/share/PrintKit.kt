package com.solomus.app.share

import android.content.Context
import com.solomus.app.domain.RichText
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.solomus.app.R
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.theme.Palettes
import kotlin.random.Random

/** Fontes e cores compartilhadas pelo cartão em imagem e pela ficha em PDF. */
class PrintKit(private val context: Context, theme: ThemeKey) {
    private val palette = Palettes.of(theme).let { if (it.isDark) Palettes.Caderno else it } // impressão sempre clara

    val paper = palette.paper.toArgb()
    val ink = palette.ink.toArgb()
    val soft = palette.inkSoft.toArgb()
    val faint = palette.inkFaint.toArgb()
    val accent = palette.accent.toArgb()
    val secondary = palette.secondary.toArgb()
    val rule = palette.rule.toArgb()
    val lines = palette.lines.toArgb()
    val margin = palette.margin.toArgb()
    val pen = palette.pen.toArgb()
    val wash = palette.wash.toArgb()
    val tape = palette.tape.toArgb()

    private fun font(id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    val display: Typeface = font(R.font.cormorant_semibold, Typeface.SERIF)
    val displayLight: Typeface = font(R.font.cormorant_medium, Typeface.SERIF)
    val italic: Typeface = font(R.font.cormorant_italic, Typeface.create(Typeface.SERIF, Typeface.ITALIC))
    val body: Typeface = font(R.font.ebgaramond_regular, Typeface.SERIF)
    val bodyItalic: Typeface = font(R.font.ebgaramond_italic, Typeface.create(Typeface.SERIF, Typeface.ITALIC))
    val sans: Typeface = font(R.font.inter_medium, Typeface.SANS_SERIF)
    val mono: Typeface = font(R.font.jetbrains_mono_regular, Typeface.MONOSPACE)
    val hand: Typeface = font(R.font.caveat_regular, Typeface.create(Typeface.SERIF, Typeface.ITALIC))

    fun paint(typeface: Typeface, size: Float, color: Int, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface; textSize = size; this.color = color; letterSpacing = spacing
    }

    @android.annotation.SuppressLint("WrongConstant") // Layout.BREAK_STRATEGY_* == LineBreaker.BREAK_STRATEGY_* (API 26+)
    fun layout(text: CharSequence, paint: TextPaint, width: Int, maxLines: Int = Int.MAX_VALUE, spacing: Float = 1.08f): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, spacing)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .build()

    /** Converte a definição formatada em texto com estilos para o PDF (negrito, itálico, tintas, listas). */
    fun rich(raw: String, size: Float): CharSequence {
        val out = android.text.SpannableStringBuilder()
        val bold = font(R.font.ebgaramond_semibold, Typeface.create(Typeface.SERIF, Typeface.BOLD))
        val blocks = RichText.blocks(raw)
        blocks.forEachIndexed { index, block ->
            val start = out.length
            val prefix = when (val kind = block.kind) {
                RichText.LineKind.Plain -> null
                RichText.LineKind.Bullet -> "•"
                is RichText.LineKind.Numbered -> "${kind.number}."
            }
            if (prefix != null) {
                out.append(prefix)
                out.setSpan(android.text.style.ForegroundColorSpan(secondary), start, out.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                out.append("\u2002")
            }
            block.runs.forEach { run ->
                val s = out.length
                out.append(run.text)
                val e = out.length
                val st = run.style
                val face = when {
                    st.bold -> bold
                    st.italic -> bodyItalic
                    else -> null
                }
                face?.let { out.setSpan(FaceSpan(it, fakeItalic = st.bold && st.italic), s, e, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
                if (st.underline) out.setSpan(android.text.style.UnderlineSpan(), s, e, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.mark) out.setSpan(android.text.style.BackgroundColorSpan(0x8CF1DA7E.toInt()), s, e, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                st.ink?.let { ink ->
                    out.setSpan(android.text.style.ForegroundColorSpan(inkColor(ink)), s, e, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            if (prefix != null) {
                out.setSpan(android.text.style.LeadingMarginSpan.Standard(0, (size * 1.3f).toInt()), start, out.length, android.text.Spannable.SPAN_INCLUSIVE_EXCLUSIVE)
            }
            if (index < blocks.lastIndex) out.append("\n")
        }
        return out
    }

    private fun inkColor(ink: RichText.Ink): Int = when (ink) {
        RichText.Ink.AZUL -> 0xFF2F4A6B.toInt()
        RichText.Ink.TERRACOTA -> 0xFFA4553A.toInt()
        RichText.Ink.VINHO -> 0xFF7A3B3F.toInt()
        RichText.Ink.MUSGO -> 0xFF55693F.toInt()
        RichText.Ink.OCRE -> 0xFF94661C.toInt()
    }

    /** Troca a fonte de um trecho (funciona desde a API 26, ao contrário de TypefaceSpan(Typeface)). */
    private class FaceSpan(private val face: Typeface, private val fakeItalic: Boolean) : android.text.style.MetricAffectingSpan() {
        private fun apply(p: android.text.TextPaint) {
            p.typeface = face
            if (fakeItalic) p.textSkewX = -0.2f
        }
        override fun updateDrawState(tp: android.text.TextPaint) = apply(tp)
        override fun updateMeasureState(tp: android.text.TextPaint) = apply(tp)
    }

    /** Papel com grão e pontilhado leve. */
    fun drawPage(canvas: Canvas, w: Float, h: Float, dotStep: Float, marginX: Float?, grain: Int) {
        canvas.drawColor(paper)
        val random = Random(42)
        val g = Paint().apply { color = ink }
        repeat(grain) {
            g.alpha = random.nextInt(3, 12)
            canvas.drawPoint(random.nextFloat() * w, random.nextFloat() * h, g)
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lines }
        var y = dotStep
        while (y < h) {
            var x = dotStep * 0.75f
            while (x < w) {
                canvas.drawCircle(x, y, dotStep * 0.045f, dot); x += dotStep
            }
            y += dotStep
        }
        if (marginX != null) {
            val m = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = margin; alpha = 150; strokeWidth = dotStep * 0.05f }
            canvas.drawLine(marginX, 0f, marginX, h, m)
            m.alpha = 80
            canvas.drawLine(marginX + dotStep * 0.14f, 0f, marginX + dotStep * 0.14f, h, m)
        }
    }

    fun drawArt(canvas: Canvas, art: Botanical, left: Int, top: Int, size: Int, alpha: Int = 255) {
        listOf(art.wash to wash, art.ink to pen).forEach { (res, color) ->
            ContextCompat.getDrawable(context, res)?.mutate()?.let { d ->
                d.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                d.alpha = alpha
                d.setBounds(left, top, left + size, top + size)
                d.draw(canvas)
            }
        }
    }

    /** Fita adesiva de papel com pontas serrilhadas. */
    fun drawTape(canvas: Canvas, cx: Float, cy: Float, width: Float, height: Float, rotation: Float) {
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tape; alpha = 205 }
        val path = android.graphics.Path()
        val l = cx - width / 2; val r = cx + width / 2; val t = cy - height / 2; val b = cy + height / 2
        val teeth = 6; val step = height / teeth
        path.moveTo(l, t); path.lineTo(r, t)
        for (i in 0 until teeth) { path.lineTo(r - if (i % 2 == 0) height * 0.12f else 0f, t + step * (i + 0.5f)); path.lineTo(r, t + step * (i + 1)) }
        path.lineTo(l, b)
        for (i in teeth - 1 downTo 0) { path.lineTo(l + if (i % 2 == 0) height * 0.12f else 0f, t + step * (i + 0.5f)); path.lineTo(l, t + step * i) }
        path.close()
        canvas.drawPath(path, p)
        canvas.restore()
    }

    /** Selo de idioma: código num oval de carimbo. Retorna a largura ocupada. */
    fun drawSeal(canvas: Canvas, code: String, x: Float, baseline: Float, size: Float): Float {
        val p = paint(mono, size, secondary, 0.08f)
        val tw = p.measureText(code)
        val padX = size * 0.6f
        val rect = RectF(x, baseline - size * 1.05f, x + tw + padX * 2, baseline + size * 0.4f)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = secondary; alpha = 190; strokeWidth = size * 0.08f }
        canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, stroke)
        canvas.drawText(code, x + padX, baseline, p)
        return rect.width()
    }

    /** Sublinhado de caneta, levemente ondulado. */
    fun drawHandLine(canvas: Canvas, x: Float, y: Float, width: Float, color: Int, stroke: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        val path = android.graphics.Path().apply {
            moveTo(x, y)
            var dx = 0f
            while (dx <= width) { lineTo(x + dx, y + kotlin.math.sin(dx / (width / 5f)) * stroke * 0.8f + dx / width * stroke); dx += width / 40f }
        }
        canvas.drawPath(path, p)
    }
}

/** Primeira frase curta de um texto, para o cartão conciso. */
fun briefOf(text: String?, max: Int = 110): String? {
    val t = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val sentence = t.split(Regex("(?<=[.!?;])\\s")).first().trim()
    return if (sentence.length <= max) sentence else sentence.take(max).substringBeforeLast(' ').trimEnd(',', ';', ':') + "…"
}
