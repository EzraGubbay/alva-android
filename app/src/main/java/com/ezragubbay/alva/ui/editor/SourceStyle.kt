package com.ezragubbay.alva.ui.editor

enum class Kind { H1, H2, H3, Marker, Bold, Italic, Strike, Highlight, Code, Math, Link, ListMarker, Quote }

data class Styled(val start: Int, val end: Int, val kind: Kind)

private val FENCE = Regex("""^ {0,3}(`{3,}|~{3,})""")
private val HEADING = Regex("""^(#{1,6})[ \t]+\S""")
private val QUOTE = Regex("""^(\s*>\s?)+""")
private val LIST = Regex("""^\s*(?:[-*+]|\d{1,9}[.)])[ \t]+(?:\[[ xX]][ \t]+)?""")
private val CODE_SPAN = Regex("""`[^`\n]+`""")
private val MATH_SPAN = Regex("""(?<![\\$])\$(?=\S)[^$\n]*?(?<=\S)\$(?!\d)|\\\(.+?\\\)""")
private val BOLD = Regex("""(\*\*|__)(?=\S)(.+?)(?<=\S)\1""")
private val ITALIC = Regex("""(?<![*\w\\])\*(?=[^\s*])([^*\n]*?[^\s*])\*(?!\*)|(?<![\w\\])_(?=[^\s_])([^_\n]*?[^\s_])_(?!\w)""")
private val STRIKE = Regex("""~~(?=\S)(.+?)(?<=\S)~~""")
private val HIGHLIGHT = Regex("""==(?=\S)(.+?)(?<=\S)==""")
private val LINK = Regex("""!?\[([^\]\n]*)]\(([^)\n]*)\)""")

/**
 * What to style in Markdown [source] shown as source: which stretches are headings, markers, bold and so on.
 * Only looks; never changes or hides a character, so positions in the editor stay those of the text.
 */
fun sourceStyles(source: String): List<Styled> {
    val out = ArrayList<Styled>()
    var fence: String? = null
    var math = false
    var start = 0
    var first = true
    var frontMatter = false
    while (start <= source.length) {
        val end = source.indexOf('\n', start).let { if (it < 0) source.length else it }
        val line = source.substring(start, end)
        val trimmed = line.trim()
        when {
            first && trimmed == "---" -> {
                frontMatter = true
                out += Styled(start, end, Kind.Marker)
            }
            frontMatter -> {
                if (trimmed == "---" || trimmed == "...") frontMatter = false
                out += Styled(start, end, Kind.Marker)
            }
            fence != null -> {
                if (trimmed.length >= fence.length && trimmed.all { it == fence!![0] }) fence = null
                out += Styled(start, end, Kind.Code)
            }
            FENCE.find(line) != null -> {
                fence = FENCE.find(line)!!.groupValues[1]
                out += Styled(start, end, Kind.Code)
            }
            trimmed == "$$" -> {
                math = !math
                out += Styled(start, end, Kind.Math)
            }
            math -> out += Styled(start, end, Kind.Math)
            else -> line(line, start, out)
        }
        first = false
        start = end + 1
    }
    return out
}

private fun line(line: String, offset: Int, out: MutableList<Styled>) {
    if (line.isBlank()) return
    val heading = HEADING.find(line)
    if (heading != null) {
        val hashes = heading.groupValues[1].length
        out += Styled(offset, offset + line.length, if (hashes == 1) Kind.H1 else if (hashes == 2) Kind.H2 else Kind.H3)
        out += Styled(offset, offset + hashes, Kind.Marker)
    }
    var body = 0
    QUOTE.find(line)?.let {
        out += Styled(offset, offset + it.value.length, Kind.Quote)
        body = it.value.length
    }
    LIST.find(line.substring(body))?.let {
        out += Styled(offset + body, offset + body + it.value.length, Kind.ListMarker)
    }

    // Code and formulas first; what they cover is blanked so emphasis is not looked for inside them.
    val work = StringBuilder(line)

    fun take(pattern: Regex, kind: Kind) {
        for (match in pattern.findAll(work.toString())) {
            out += Styled(offset + match.range.first, offset + match.range.last + 1, kind)
            for (i in match.range) work[i] = ' '
        }
    }
    take(CODE_SPAN, Kind.Code)
    take(MATH_SPAN, Kind.Math)
    val text = work.toString()

    fun wrapped(pattern: Regex, kind: Kind, marker: Int) {
        for (match in pattern.findAll(text)) {
            val from = offset + match.range.first
            val to = offset + match.range.last + 1
            out += Styled(from, to, kind)
            out += Styled(from, from + marker, Kind.Marker)
            out += Styled(to - marker, to, Kind.Marker)
        }
    }
    wrapped(BOLD, Kind.Bold, 2)
    wrapped(ITALIC, Kind.Italic, 1)
    wrapped(STRIKE, Kind.Strike, 2)
    wrapped(HIGHLIGHT, Kind.Highlight, 2)
    for (match in LINK.findAll(text)) {
        val label = match.groups[1]!!.range
        out += Styled(offset + match.range.first, offset + label.first, Kind.Marker)
        out += Styled(offset + label.first, offset + label.last + 1, Kind.Link)
        out += Styled(offset + label.last + 1, offset + match.range.last + 1, Kind.Marker)
    }
}
