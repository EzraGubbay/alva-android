package com.ezragubbay.alva.markdown

import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

private val PARSER: Parser =
    Parser
        .builder()
        .extensions(listOf(TablesExtension.create(), StrikethroughExtension.create(), TaskListItemsExtension.create()))
        .build()

/** Markdown source to the blocks the Reading view draws. Never throws on any input. */
fun parseMarkdown(source: String): List<Block> {
    val text = source.replace("\r\n", "\n")
    val (front, body) = splitFrontMatter(text)
    val protected = protectMath(body)
    val blocks = Converter(protected.math).blocks(PARSER.parse(protected.text))
    return if (front == null) blocks else listOf(Block.FrontMatter(front)) + blocks
}

/** One line of text with its marks and formulas, never read as a list item, heading or other block. */
fun parseInline(line: String): Inline {
    // The zero-width space in front keeps "1. x" or "# x" a plain paragraph.
    val blocks = parseMarkdown("\u200B" + line.trim())
    return blocks.flatMap { (it as? Block.Paragraph)?.text ?: if (it is Block.MathBlock) listOf(Span.Math(it.tex, true)) else emptyList() }
}

private val FRONT_MATTER = Regex("""\A---[ \t]*\n([\s\S]*?)\n(?:---|\.\.\.)[ \t]*(?:\n|\z)""")

private fun splitFrontMatter(text: String): Pair<String?, String> {
    val match = FRONT_MATTER.find(text) ?: return null to text
    return match.groupValues[1] to text.substring(match.range.last + 1)
}

private val CALLOUT = Regex("""^\[!(\w+)][+-]?[ \t]*(.*)$""")
private val TOKEN = Regex("$MATH_OPEN(\\d+)$MATH_CLOSE")
private val MARKED = Regex("""==(?=\S)(.+?)(?<=\S)==|\[\[([^\[\]|\n]+)(?:\|([^\[\]\n]+))?]]""")
private val BREAK_TAG = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val TERM =
    Regex(
        """^(Theorem|Definition|Claim|Lemma|Proof|Corollary|Proposition|Example|Remark|Question)\b[^\n]{0,60}$""",
        RegexOption.IGNORE_CASE,
    )

private class Converter(private val math: List<MathSource>) {
    fun blocks(parent: Node): List<Block> {
        val out = ArrayList<Block>()
        var node = parent.firstChild
        while (node != null) {
            val next = node.next
            when (node) {
                is Heading -> out += Block.Heading(node.level, inline(node))
                is Paragraph -> out += paragraph(inline(node))
                is FencedCodeBlock ->
                    out += Block.Code(node.info.orEmpty().trim().substringBefore(' ').lowercase(), restore(node.literal))
                is IndentedCodeBlock -> out += Block.Code("", restore(node.literal))
                is BlockQuote -> out += quote(node)
                is BulletList -> out += list(node, false, 1)
                is OrderedList -> out += list(node, true, node.markerStartNumber ?: 1)
                is ThematicBreak -> out += Block.Rule
                is HtmlBlock -> out += Block.Html(restore(node.literal))
                is TableBlock -> out += table(node)
                else -> Unit
            }
            node = next
        }
        return out
    }

    /** Code and raw HTML are shown as written, so a formula marker inside them turns back into its source. */
    private fun restore(text: String?): String =
        text.orEmpty().trimEnd('\n').replace(TOKEN) { match ->
            val source = math.getOrNull(match.groupValues[1].toInt()) ?: return@replace ""
            if (source.display) "$$${source.tex}$$" else "$${source.tex}$"
        }

    /** A paragraph, cut wherever a display formula stands in it: the formula becomes a block of its own. */
    private fun paragraph(spans: Inline): List<Block> {
        if (spans.none { it is Span.Math && it.display }) return listOf(Block.Paragraph(withTerm(spans)))
        val out = ArrayList<Block>()
        var run = ArrayList<Span>()

        fun flush() {
            val trimmed = trimRun(run)
            if (trimmed.isNotEmpty()) out += Block.Paragraph(trimmed)
            run = ArrayList()
        }
        for (span in spans) {
            if (span is Span.Math && span.display) {
                flush()
                out += Block.MathBlock(span.tex)
            } else {
                run += span
            }
        }
        flush()
        return out
    }

    private fun trimRun(run: List<Span>): Inline {
        val out = run.toMutableList()
        while ((out.firstOrNull() as? Span.Text)?.text?.isBlank() == true) out.removeAt(0)
        while ((out.lastOrNull() as? Span.Text)?.text?.isBlank() == true) out.removeAt(out.lastIndex)
        (out.firstOrNull() as? Span.Text)?.let { out[0] = it.copy(text = it.text.trimStart()) }
        (out.lastOrNull() as? Span.Text)?.let { out[out.lastIndex] = it.copy(text = it.text.trimEnd()) }
        return out
    }

    private fun withTerm(spans: Inline): Inline {
        val first = spans.firstOrNull() as? Span.Text ?: return spans
        if (Mark.Bold !in first.marks || first.link != null) return spans
        val kind = TERM.find(first.text.trim())?.groupValues?.get(1)?.lowercase() ?: return spans
        return listOf(first.copy(term = kind)) + spans.drop(1)
    }

    private fun quote(node: BlockQuote): Block {
        val first = node.firstChild as? Paragraph
        val lead = first?.firstChild as? Text
        val match = lead?.let { CALLOUT.find(it.literal) } ?: return Block.Quote(blocks(node))
        // The title is the rest of the first line; everything after the first line break is the body.
        lead.literal = match.groupValues[2]
        val title = ArrayList<Span>()
        var child: Node? = lead
        while (child != null && child !is SoftLineBreak && child !is HardLineBreak) {
            val next = child.next
            collect(child, emptySet(), null, title)
            child.unlink()
            child = next
        }
        child?.unlink()
        if (first.firstChild == null) first.unlink()
        return Block.Callout(match.groupValues[1].lowercase(), merge(title), blocks(node))
    }

    private fun list(node: Node, ordered: Boolean, start: Int): Block {
        val items = ArrayList<ListItem>()
        var item = node.firstChild
        while (item != null) {
            val marker = item.firstChild as? TaskListItemMarker
            marker?.unlink()
            items += ListItem(marker?.isChecked, blocks(item))
            item = item.next
        }
        return Block.ListBlock(ordered, start, items)
    }

    private fun table(node: TableBlock): Block {
        val rows = ArrayList<List<Inline>>()
        var aligns: List<Align> = emptyList()
        var section = node.firstChild
        while (section != null) {
            var row = section.firstChild
            while (row != null) {
                if (row is TableRow) {
                    val cells = ArrayList<TableCell>()
                    var cell = row.firstChild
                    while (cell != null) {
                        if (cell is TableCell) cells += cell
                        cell = cell.next
                    }
                    if (rows.isEmpty()) {
                        aligns =
                            cells.map {
                                when (it.alignment) {
                                    TableCell.Alignment.CENTER -> Align.Center
                                    TableCell.Alignment.RIGHT -> Align.End
                                    else -> Align.Start
                                }
                            }
                    }
                    rows += cells.map { inline(it) }
                }
                row = row.next
            }
            section = section.next
        }
        return Block.Table(aligns, rows.firstOrNull().orEmpty(), rows.drop(1))
    }

    private fun inline(parent: Node): Inline {
        val out = ArrayList<Span>()
        var child = parent.firstChild
        while (child != null) {
            collect(child, emptySet(), null, out)
            child = child.next
        }
        return merge(out)
    }

    private fun collect(node: Node, marks: Set<Mark>, link: String?, out: MutableList<Span>) {
        fun children(marks: Set<Mark>, link: String?) {
            var child = node.firstChild
            while (child != null) {
                collect(child, marks, link, out)
                child = child.next
            }
        }
        when (node) {
            is Text -> text(node.literal, marks, link, out)
            is Code -> out += Span.Text(restore(node.literal), marks + Mark.Code, link)
            is Emphasis -> children(marks + Mark.Italic, link)
            is StrongEmphasis -> children(marks + Mark.Bold, link)
            is Strikethrough -> children(marks + Mark.Strike, link)
            is Link -> children(marks, node.destination)
            is Image -> {
                val alt = ArrayList<Span>()
                var child = node.firstChild
                while (child != null) {
                    collect(child, emptySet(), null, alt)
                    child = child.next
                }
                out += Span.Image(alt.filterIsInstance<Span.Text>().joinToString("") { it.text }, node.destination)
            }
            // As on the desktop: a single line break in the source is a line break on the page.
            is SoftLineBreak -> out += Span.Text("\n", marks, link)
            is HardLineBreak -> out += Span.Text("\n", marks, link)
            is HtmlInline ->
                if (BREAK_TAG.matches(node.literal)) out += Span.Text("\n", marks, link)
            else -> children(marks, link)
        }
    }

    /** Plain text: formula markers become formulas, `==x==` a highlight, `[[page|label]]` a wiki link. */
    private fun text(literal: String, marks: Set<Mark>, link: String?, out: MutableList<Span>) {
        var last = 0
        for (match in MARKED.findAll(literal)) {
            formulas(literal.substring(last, match.range.first), marks, link, out)
            val (marked, page, label) = match.destructured
            if (marked.isNotEmpty()) {
                formulas(marked, marks + Mark.Highlight, link, out)
            } else {
                formulas(label.ifEmpty { page }.trim(), marks + Mark.Wiki, link, out)
            }
            last = match.range.last + 1
        }
        formulas(literal.substring(last), marks, link, out)
    }

    private fun formulas(text: String, marks: Set<Mark>, link: String?, out: MutableList<Span>) {
        var last = 0
        for (match in TOKEN.findAll(text)) {
            if (match.range.first > last) out += Span.Text(text.substring(last, match.range.first), marks, link)
            math.getOrNull(match.groupValues[1].toInt())?.let { out += Span.Math(it.tex, it.display) }
            last = match.range.last + 1
        }
        if (last < text.length) out += Span.Text(text.substring(last), marks, link)
    }

    private fun merge(spans: List<Span>): Inline {
        val out = ArrayList<Span>()
        for (span in spans) {
            val last = out.lastOrNull()
            if (span is Span.Text && last is Span.Text && last.marks == span.marks && last.link == span.link) {
                out[out.lastIndex] = last.copy(text = last.text + span.text)
            } else {
                out += span
            }
        }
        return out
    }
}
