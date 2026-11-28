package com.solomus.app.domain

/**
 * Formatação leve da definição, guardada como texto com marcações legíveis:
 *
 *   **negrito**   *itálico*   __sublinhado__   ==marca-texto==   {terracota:tinta colorida}
 *   1. lista numerada        - lista com marcadores        \* asterisco literal
 *
 * A formatação vale dentro de uma linha. Marcações sem par são mostradas como texto comum,
 * de modo que nenhum conteúdo antigo ou importado se perde ou fica ilegível.
 */
object RichText {

    enum class Ink(val key: String, val label: String) {
        AZUL("azul", "Azul-tinta"),
        TERRACOTA("terracota", "Terracota"),
        VINHO("vinho", "Vinho"),
        MUSGO("musgo", "Musgo"),
        OCRE("ocre", "Ocre"),
        ;

        companion object {
            fun fromKey(key: String) = entries.firstOrNull { it.key == key }
        }
    }

    enum class Kind { BOLD, ITALIC, UNDERLINE, MARK, INK }

    data class CharStyle(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val mark: Boolean = false,
        val ink: Ink? = null,
    ) {
        fun has(kind: Kind) = when (kind) {
            Kind.BOLD -> bold
            Kind.ITALIC -> italic
            Kind.UNDERLINE -> underline
            Kind.MARK -> mark
            Kind.INK -> ink != null
        }
    }

    /** Par de marcações: abertura e fechamento (índices no texto bruto, fim exclusivo). */
    data class Pair(val kind: Kind, val openStart: Int, val openEnd: Int, val closeStart: Int, val closeEnd: Int, val ink: Ink? = null)

    sealed interface LineKind {
        data object Plain : LineKind
        data object Bullet : LineKind
        data class Numbered(val number: Int) : LineKind
    }

    data class Line(val start: Int, val end: Int, val contentStart: Int, val kind: LineKind)

    class Analysis(
        val text: String,
        val hidden: BooleanArray,
        val styles: Array<CharStyle>,
        val pairs: List<Pair>,
        val lines: List<Line>,
    )

    private val tokens = listOf("**" to Kind.BOLD, "__" to Kind.UNDERLINE, "==" to Kind.MARK)
    private val bulletRegex = Regex("^[-•]\\s+")
    private val numberRegex = Regex("^(\\d{1,3})[.)]\\s+")
    private val inkRegex = Regex("^\\{(" + Ink.entries.joinToString("|") { it.key } + "):")
    private const val ESCAPABLE = "*_={}\\"

    fun analyze(raw: String): Analysis {
        val n = raw.length
        val hidden = BooleanArray(n)
        val styles = Array(n) { CharStyle() }
        val pairs = mutableListOf<Pair>()
        val lines = mutableListOf<Line>()
        var lineStart = 0
        while (lineStart <= n) {
            val nl = raw.indexOf('\n', lineStart).let { if (it < 0) n else it }
            val lineText = raw.substring(lineStart, nl)
            var contentStart = lineStart
            val kind: LineKind = numberRegex.find(lineText)?.let { m ->
                contentStart = lineStart + m.value.length
                LineKind.Numbered(m.groupValues[1].toInt())
            } ?: bulletRegex.find(lineText)?.let { m ->
                contentStart = lineStart + m.value.length
                LineKind.Bullet
            } ?: LineKind.Plain
            lines += Line(lineStart, nl, contentStart, kind)
            parseInline(raw, contentStart, nl, hidden, styles, pairs)
            if (nl >= n) break
            lineStart = nl + 1
        }
        return Analysis(raw, hidden, styles, pairs, lines)
    }

    private fun parseInline(raw: String, from: Int, to: Int, hidden: BooleanArray, styles: Array<CharStyle>, pairs: MutableList<Pair>) {
        var style = CharStyle()
        val open = HashMap<Kind, Int>() // tipo -> início da marcação de abertura
        val inkStack = ArrayDeque<kotlin.Pair<Ink, Int>>() // tinta, início da abertura
        val inkOpenEnd = ArrayDeque<Int>()
        var i = from
        fun findSingleStar(start: Int): Int {
            var j = start
            while (j < to) {
                if (raw[j] == '\\') { j += 2; continue }
                if (raw.startsWith("**", j)) { j += 2; continue }
                if (raw[j] == '*') return j
                j++
            }
            return -1
        }
        fun findToken(tok: String, start: Int): Int {
            var j = start
            while (j <= to - tok.length) {
                if (raw[j] == '\\') { j += 2; continue }
                if (raw.startsWith(tok, j)) return j
                j++
            }
            return -1
        }
        fun withKind(s: CharStyle, kind: Kind, on: Boolean) = when (kind) {
            Kind.BOLD -> s.copy(bold = on)
            Kind.ITALIC -> s.copy(italic = on)
            Kind.UNDERLINE -> s.copy(underline = on)
            Kind.MARK -> s.copy(mark = on)
            Kind.INK -> s
        }
        while (i < to) {
            val c = raw[i]
            if (c == '\\' && i + 1 < to && raw[i + 1] in ESCAPABLE) {
                hidden[i] = true
                styles[i + 1] = style
                i += 2
                continue
            }
            var matched = false
            for ((tok, kind) in tokens) {
                if (!raw.startsWith(tok, i)) continue
                val openAt = open[kind]
                if (openAt != null) {
                    pairs += Pair(kind, openAt, openAt + tok.length, i, i + tok.length)
                    open.remove(kind); style = withKind(style, kind, false)
                    hidden[i] = true; hidden[i + 1] = true; i += tok.length; matched = true
                } else if (findToken(tok, i + tok.length) >= 0) {
                    open[kind] = i; style = withKind(style, kind, true)
                    hidden[i] = true; hidden[i + 1] = true; i += tok.length; matched = true
                }
                break
            }
            if (matched) continue
            if (c == '*' && !raw.startsWith("**", i)) {
                val openAt = open[Kind.ITALIC]
                if (openAt != null) {
                    pairs += Pair(Kind.ITALIC, openAt, openAt + 1, i, i + 1)
                    open.remove(Kind.ITALIC); style = style.copy(italic = false)
                    hidden[i] = true; i++; continue
                } else if (findSingleStar(i + 1) >= 0) {
                    open[Kind.ITALIC] = i; style = style.copy(italic = true)
                    hidden[i] = true; i++; continue
                }
            }
            if (c == '{') {
                val m = inkRegex.find(raw.substring(i, to))
                if (m != null && raw.indexOf('}', i + m.value.length).let { it in (i + m.value.length) until to }) {
                    val ink = Ink.fromKey(m.groupValues[1])!!
                    for (k in i until i + m.value.length) hidden[k] = true
                    inkStack.addLast(ink to i); inkOpenEnd.addLast(i + m.value.length)
                    style = style.copy(ink = ink)
                    i += m.value.length
                    continue
                }
            }
            if (c == '}' && inkStack.isNotEmpty()) {
                val (ink, openAt) = inkStack.removeLast()
                val openEnd = inkOpenEnd.removeLast()
                pairs += Pair(Kind.INK, openAt, openEnd, i, i + 1, ink)
                style = style.copy(ink = inkStack.lastOrNull()?.first)
                hidden[i] = true; i++
                continue
            }
            styles[i] = style
            i++
        }
    }

    // ------------------------------------------------------------------ leitura

    data class Run(val text: String, val style: CharStyle)

    data class Block(val kind: LineKind, val runs: List<Run>) {
        val plainText: String get() = runs.joinToString("") { it.text }
    }

    /** Blocos (linhas) prontos para exibição: sem marcações, com o tipo de lista. */
    fun blocks(raw: String): List<Block> {
        val a = analyze(raw)
        return a.lines.map { line ->
            val runs = mutableListOf<Run>()
            val sb = StringBuilder()
            var current: CharStyle? = null
            for (i in line.contentStart until line.end) {
                if (a.hidden[i]) continue
                val s = a.styles[i]
                if (current != null && s != current) {
                    runs += Run(sb.toString(), current); sb.clear()
                }
                current = s
                sb.append(raw[i])
            }
            if (current != null && sb.isNotEmpty()) runs += Run(sb.toString(), current)
            Block(line.kind, runs)
        }
    }

    /** Texto sem formatação (listas mantêm “1.” e “•”), para resumos, busca, CSV e compartilhamento. */
    fun plain(raw: String?): String? {
        if (raw == null) return null
        if (!hasMarkup(raw)) return raw
        return blocks(raw).joinToString("\n") { b ->
            when (val k = b.kind) {
                LineKind.Plain -> b.plainText
                LineKind.Bullet -> "• " + b.plainText
                is LineKind.Numbered -> "${k.number}. " + b.plainText
            }
        }
    }

    fun hasMarkup(raw: String): Boolean =
        raw.contains('*') || raw.contains("__") || raw.contains("==") || raw.contains('{') || raw.contains('\\') ||
            raw.lineSequence().any { numberRegex.containsMatchIn(it) || bulletRegex.containsMatchIn(it) }

    // ------------------------------------------------------------------ edição

    data class Edit(val text: String, val selStart: Int, val selEnd: Int)

    private fun marker(kind: Kind) = when (kind) {
        Kind.BOLD -> "**"
        Kind.ITALIC -> "*"
        Kind.UNDERLINE -> "__"
        Kind.MARK -> "=="
        Kind.INK -> error("tinta usa applyInk")
    }

    /** Estilo no ponto do cursor (ou no início da seleção), para destacar os botões ativos. */
    fun styleAt(raw: String, selStart: Int, selEnd: Int): CharStyle {
        if (raw.isEmpty()) return CharStyle()
        val a = analyze(raw)
        val range = if (selEnd > selStart) selStart until selEnd else (selStart - 1).coerceAtLeast(0)..(selStart - 1).coerceAtLeast(0)
        val visible = range.filter { it in raw.indices && !a.hidden[it] && raw[it] != '\n' }
        if (visible.isEmpty()) return CharStyle()
        val first = a.styles[visible.first()]
        return CharStyle(
            bold = visible.all { a.styles[it].bold },
            italic = visible.all { a.styles[it].italic },
            underline = visible.all { a.styles[it].underline },
            mark = visible.all { a.styles[it].mark },
            ink = first.ink?.takeIf { ink -> visible.all { a.styles[it].ink == ink } },
        )
    }

    private fun removeRanges(raw: String, ranges: List<IntRange>, selStart: Int, selEnd: Int): Edit {
        val sorted = ranges.distinct().sortedByDescending { it.first }
        val sb = StringBuilder(raw)
        var s = selStart
        var e = selEnd
        for (r in sorted) {
            sb.delete(r.first, r.last + 1)
            val len = r.last - r.first + 1
            if (r.first < s) s -= minOf(len, s - r.first)
            if (r.first < e) e -= minOf(len, e - r.first)
        }
        return Edit(sb.toString(), s, e)
    }

    /** Liga/desliga negrito, itálico, sublinhado ou marca-texto na seleção. */
    fun toggle(raw: String, selStart: Int, selEnd: Int, kind: Kind): Edit {
        val s = minOf(selStart, selEnd)
        val e = maxOf(selStart, selEnd)
        val a = analyze(raw)
        // Desligar: a seleção está dentro de um par deste tipo.
        val enclosing = a.pairs.filter { it.kind == kind && it.openEnd <= s && it.closeStart >= e }
        if (enclosing.isNotEmpty()) {
            val p = enclosing.maxBy { it.openStart }
            return removeRanges(raw, listOf(p.openStart until p.openEnd, p.closeStart until p.closeEnd), s, e)
        }
        val m = marker(kind)
        if (s == e) {
            return Edit(raw.substring(0, s) + m + m + raw.substring(s), s + m.length, s + m.length)
        }
        // Não atravessa quebras de linha: aplica linha a linha.
        val segment = raw.substring(s, e)
        if (segment.contains('\n')) {
            val parts = segment.split('\n')
            val wrapped = parts.joinToString("\n") { if (it.isBlank()) it else m + it + m }
            return Edit(raw.substring(0, s) + wrapped + raw.substring(e), s, s + wrapped.length)
        }
        // Mantém espaços das bordas fora da marcação (“ palavra ” → “ **palavra** ”).
        val lead = segment.length - segment.trimStart().length
        val trail = segment.length - segment.trimEnd().length
        val core = segment.trim()
        if (core.isEmpty()) return Edit(raw, s, e)
        val inner = segment.substring(0, lead) + m + core + m + segment.substring(segment.length - trail)
        return Edit(raw.substring(0, s) + inner + raw.substring(e), s + lead + m.length, s + lead + m.length + core.length)
    }

    /** Aplica, troca ou remove (ink = null) a cor da tinta na seleção. */
    fun applyInk(raw: String, selStart: Int, selEnd: Int, ink: Ink?): Edit {
        val s = minOf(selStart, selEnd)
        val e = maxOf(selStart, selEnd)
        val a = analyze(raw)
        val enclosing = a.pairs.filter { it.kind == Kind.INK && it.openEnd <= s && it.closeStart >= e }.maxByOrNull { it.openStart }
        if (enclosing != null) {
            if (ink == null) {
                return removeRanges(raw, listOf(enclosing.openStart until enclosing.openEnd, enclosing.closeStart until enclosing.closeEnd), s, e)
            }
            val newOpen = "{${ink.key}:"
            val delta = newOpen.length - (enclosing.openEnd - enclosing.openStart)
            return Edit(raw.substring(0, enclosing.openStart) + newOpen + raw.substring(enclosing.openEnd), s + delta, e + delta)
        }
        if (ink == null) return Edit(raw, s, e)
        val open = "{${ink.key}:"
        if (s == e) return Edit(raw.substring(0, s) + open + "}" + raw.substring(s), s + open.length, s + open.length)
        val segment = raw.substring(s, e)
        if (segment.contains('\n')) {
            val wrapped = segment.split('\n').joinToString("\n") { if (it.isBlank()) it else "$open$it}" }
            return Edit(raw.substring(0, s) + wrapped + raw.substring(e), s, s + wrapped.length)
        }
        return Edit(raw.substring(0, s) + open + segment + "}" + raw.substring(e), s + open.length, e + open.length)
    }

    /** Remove toda a formatação da seleção (ou do texto inteiro, sem seleção). */
    fun clear(raw: String, selStart: Int, selEnd: Int): Edit {
        val whole = selStart == selEnd
        val s = if (whole) 0 else minOf(selStart, selEnd)
        val e = if (whole) raw.length else maxOf(selStart, selEnd)
        val a = analyze(raw)
        val ranges = a.pairs.filter { it.openStart < e && it.closeEnd > s }
            .flatMap { listOf(it.openStart until it.openEnd, it.closeStart until it.closeEnd) }
        return removeRanges(raw, ranges, selStart, selEnd)
    }

    /** Transforma as linhas selecionadas em lista (ou desfaz, se já forem desse tipo). */
    fun toggleList(raw: String, selStart: Int, selEnd: Int, ordered: Boolean): Edit {
        val s = minOf(selStart, selEnd)
        val e = maxOf(selStart, selEnd)
        val a = analyze(raw)
        val lines = a.lines.filter { it.end >= s && it.start <= e }.ifEmpty { listOf(a.lines.last()) }
        val allSame = lines.all { if (ordered) it.kind is LineKind.Numbered else it.kind == LineKind.Bullet }
        val sb = StringBuilder(raw)
        var number = lines.size
        var shiftStart = 0
        var shiftEnd = 0
        for (line in lines.reversed()) {
            val oldPrefix = line.contentStart - line.start
            val newPrefix = when {
                allSame -> ""
                ordered -> "${number}. "
                else -> "- "
            }
            sb.replace(line.start, line.contentStart, newPrefix)
            val delta = newPrefix.length - oldPrefix
            if (line.start <= s) shiftStart += delta
            shiftEnd += delta
            number--
        }
        return Edit(sb.toString(), (s + shiftStart).coerceIn(0, sb.length), (e + shiftEnd).coerceIn(0, sb.length))
    }

    /**
     * Continuação automática de listas ao apertar Enter: novo item numerado ou com marcador;
     * Enter num item vazio encerra a lista.
     */
    fun continueList(previous: String, next: String, cursor: Int): Edit? {
        if (next.length != previous.length + 1 || cursor < 1 || cursor > next.length || next[cursor - 1] != '\n') return null
        if (next.removeRange(cursor - 1, cursor) != previous) return null
        val lineStart = next.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
        val line = next.substring(lineStart, cursor - 1)
        val number = numberRegex.find(line)
        val bullet = bulletRegex.find(line)
        val prefixLen = number?.value?.length ?: bullet?.value?.length ?: return null
        if (line.length == prefixLen) {
            // Item vazio: remove o marcador e a quebra — sai da lista.
            val text = next.removeRange(lineStart, cursor)
            return Edit(text, lineStart, lineStart)
        }
        val prefix = number?.let { "${it.groupValues[1].toInt() + 1}. " } ?: "- "
        val text = next.substring(0, cursor) + prefix + next.substring(cursor)
        return Edit(text, cursor + prefix.length, cursor + prefix.length)
    }
}
