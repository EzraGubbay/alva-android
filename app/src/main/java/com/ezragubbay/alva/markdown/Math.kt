package com.ezragubbay.alva.markdown

/** Marks a formula taken out of the source: OPEN, the formula's index in decimal, CLOSE. */
const val MATH_OPEN = ''
const val MATH_CLOSE = ''

data class MathSource(val tex: String, val display: Boolean)

class ProtectedMarkdown(val text: String, val math: List<MathSource>)

/**
 * Takes every formula out of [source] and leaves a marker in its place, so the Markdown parser cannot read TeX as
 * emphasis or escapes. Recognised outside code: `$$…$$` and `\[…\]` (display), `$…$` and `\(…\)` (inline).
 *
 * A single `$` opens a formula only before a non-space, and closes only after a non-space and not before a digit,
 * within one paragraph (Pandoc's rule), so "$5 and $10" stays text. `\$` is never a delimiter.
 */
fun protectMath(source: String): ProtectedMarkdown {
    val out = StringBuilder(source.length)
    val math = ArrayList<MathSource>()

    fun emit(tex: String, display: Boolean) {
        out.append(MATH_OPEN).append(math.size).append(MATH_CLOSE)
        math += MathSource(unquote(tex).trim(), display)
    }

    var i = 0
    while (i < source.length) {
        if (i == 0 || source[i - 1] == '\n') {
            val end = fenceEnd(source, i)
            if (end != null) {
                out.append(source, i, end)
                i = end
                continue
            }
        }
        val c = source[i]
        when {
            c == '`' -> {
                val end = codeSpanEnd(source, i)
                out.append(source, i, end)
                i = end
            }
            source.startsWith("\\[", i) || source.startsWith("\\(", i) -> {
                val display = source[i + 1] == '['
                val close = backslashClose(source, i + 2, if (display) ']' else ')')
                if (close == null) {
                    out.append(source, i, i + 2)
                    i += 2
                } else {
                    emit(source.substring(i + 2, close), display)
                    i = close + 2
                }
            }
            c == '\\' -> {
                out.append(source, i, minOf(i + 2, source.length))
                i += 2
            }
            source.startsWith("$$", i) -> {
                val close = source.indexOf("$$", i + 2)
                if (close < 0) {
                    out.append("$$")
                    i += 2
                } else {
                    emit(source.substring(i + 2, close), true)
                    i = close + 2
                }
            }
            c == '$' -> {
                val close = inlineClose(source, i)
                if (close == null) {
                    out.append(c)
                    i++
                } else {
                    emit(source.substring(i + 1, close), false)
                    i = close + 1
                }
            }
            else -> {
                out.append(c)
                i++
            }
        }
    }
    return ProtectedMarkdown(out.toString(), math)
}

/** A formula written across the lines of a block quote carries the quote's `>` on each line; drop them. */
private fun unquote(tex: String): String {
    val lines = tex.split('\n')
    if (lines.size < 2 || !lines.drop(1).all { it.trimStart().startsWith(">") }) return tex
    return lines.first() + "\n" + lines.drop(1).joinToString("\n") { it.trimStart().removePrefix(">") }
}

private val FENCE = Regex("""^ {0,3}(`{3,}|~{3,})""")

/** When a fenced code block opens at line start [at]: the index just past it (the end of the text when unclosed). */
private fun fenceEnd(source: String, at: Int): Int? {
    val lineEnd = source.indexOf('\n', at).let { if (it < 0) source.length else it }
    val open = FENCE.find(source.substring(at, lineEnd))?.groupValues?.get(1) ?: return null
    var line = lineEnd + 1
    while (line < source.length) {
        val end = source.indexOf('\n', line).let { if (it < 0) source.length else it }
        val text = source.substring(line, end).trim()
        if (text.length >= open.length && text.all { it == open[0] }) return minOf(end + 1, source.length)
        line = end + 1
    }
    return source.length
}

/** The index just past the code span opening at [at], or just past the backticks when nothing closes them. */
private fun codeSpanEnd(source: String, at: Int): Int {
    var run = at
    while (run < source.length && source[run] == '`') run++
    val ticks = run - at
    var j = run
    while (j < source.length) {
        if (source.startsWith("\n\n", j)) break
        if (source[j] == '`') {
            var k = j
            while (k < source.length && source[k] == '`') k++
            if (k - j == ticks) return k
            j = k
        } else {
            j++
        }
    }
    return run
}

/** Index of the backslash of the `\]` or `\)` closing a formula whose body starts at [from], or null. */
private fun backslashClose(source: String, from: Int, bracket: Char): Int? {
    var j = from
    while (j < source.length - 1) {
        if (bracket == ')' && source.startsWith("\n\n", j)) return null
        if (source[j] == '\\') {
            if (source[j + 1] == bracket) return j
            j += 2
        } else {
            j++
        }
    }
    return null
}

/** Index of the `$` closing the inline formula opened at [open], or null when it does not open one. */
private fun inlineClose(source: String, open: Int): Int? {
    var j = open + 1
    if (source.getOrNull(j)?.isWhitespace() != false) return null
    while (j < source.length) {
        when {
            source[j] == '\\' -> j += 2
            source.startsWith("\n\n", j) -> return null
            source[j] == '$' ->
                return j.takeIf { !source[j - 1].isWhitespace() && source.getOrNull(j + 1)?.isDigit() != true }
            else -> j++
        }
    }
    return null
}
