package com.ezragubbay.alva.markdown

enum class Mark { Bold, Italic, Code, Strike, Highlight, Wiki }

/** A run inside a line of text. */
sealed interface Span {
    data class Text(
        val text: String,
        val marks: Set<Mark> = emptySet(),
        val link: String? = null,
        /** Set on a leading bold label such as "Theorem 2:"; the kind in lower case. */
        val term: String? = null,
    ) : Span

    data class Math(val tex: String, val display: Boolean) : Span

    data class Image(val alt: String, val url: String) : Span
}

typealias Inline = List<Span>

enum class Align { Start, Center, End }

data class ListItem(val checked: Boolean?, val blocks: List<Block>)

sealed interface Block {
    data class FrontMatter(val text: String) : Block

    data class Heading(val level: Int, val text: Inline) : Block

    data class Paragraph(val text: Inline) : Block

    data class MathBlock(val tex: String) : Block

    data class Code(val language: String, val code: String) : Block

    data class Quote(val blocks: List<Block>) : Block

    data class Callout(val kind: String, val title: Inline, val blocks: List<Block>) : Block

    data class ListBlock(val ordered: Boolean, val start: Int, val items: List<ListItem>) : Block

    data class Table(val aligns: List<Align>, val header: List<Inline>, val rows: List<List<Inline>>) : Block

    data class Html(val html: String) : Block

    data object Rule : Block
}
