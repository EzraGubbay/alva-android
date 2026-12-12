package com.ezragubbay.alva

import com.ezragubbay.alva.markdown.Block
import com.ezragubbay.alva.markdown.Mark
import com.ezragubbay.alva.markdown.Span
import com.ezragubbay.alva.markdown.Token
import com.ezragubbay.alva.markdown.highlight
import com.ezragubbay.alva.markdown.parseMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {
    private fun paragraph(source: String) = (parseMarkdown(source).single() as Block.Paragraph).text

    @Test
    fun `inline formula keeps its TeX untouched by Markdown`() {
        val spans = paragraph("""Let ${'$'}a_i * b_i * \{x\}${'$'} hold.""")
        assertEquals(Span.Math("""a_i * b_i * \{x\}""", false), spans[1])
    }

    @Test
    fun `currency is not a formula`() {
        assertEquals(listOf(Span.Text("It costs $5 and $10.")), paragraph("It costs $5 and $10."))
    }

    @Test
    fun `display formula inside a paragraph becomes its own block`() {
        val blocks = parseMarkdown("Before\n$$\nx^2\n$$\nafter")
        assertEquals(
            listOf(
                Block.Paragraph(listOf(Span.Text("Before"))),
                Block.MathBlock("x^2"),
                Block.Paragraph(listOf(Span.Text("after"))),
            ),
            blocks,
        )
    }

    @Test
    fun `backslash delimiters are formulas`() {
        assertEquals(Span.Math("x", false), paragraph("""a \(x\) b""")[1])
        assertEquals(listOf(Block.MathBlock("""a \\[2pt] b""")), parseMarkdown("""\[a \\[2pt] b\]"""))
    }

    @Test
    fun `dollars in code stay code`() {
        val code = parseMarkdown("```sh\necho \$HOME \$PATH\n```").single() as Block.Code
        assertEquals("echo \$HOME \$PATH", code.code)
        assertEquals(Span.Text("\$a\$", setOf(Mark.Code)), paragraph("`\$a\$`").single())
    }

    @Test
    fun `callout takes its kind and title`() {
        val callout = parseMarkdown("> [!theorem] Fermat\n> Body *here*.").single() as Block.Callout
        assertEquals("theorem", callout.kind)
        assertEquals(listOf(Span.Text("Fermat")), callout.title)
        assertEquals(1, callout.blocks.size)
    }

    @Test
    fun `task list, table and front matter`() {
        val blocks = parseMarkdown("---\ntitle: T\n---\n- [x] done\n- [ ] todo\n\n| a | b |\n|:-:|--:|\n| 1 | 2 |\n")
        assertEquals(Block.FrontMatter("title: T"), blocks[0])
        assertEquals(listOf(true, false), (blocks[1] as Block.ListBlock).items.map { it.checked })
        val table = blocks[2] as Block.Table
        assertEquals(2, table.header.size)
        assertEquals(1, table.rows.size)
    }

    @Test
    fun `term label and highlight`() {
        val spans = paragraph("**Theorem 2:** every ==even== number")
        assertEquals("theorem", (spans[0] as Span.Text).term)
        assertTrue(spans.any { it is Span.Text && Mark.Highlight in it.marks && it.text == "even" })
    }

    @Test
    fun `hostile and broken input does not throw`() {
        listOf("$$", "$", "```", "> [!x", "\\(", "| a |\n|", "<script>alert(1)</script>", "5").forEach {
            parseMarkdown(it)
        }
    }

    @Test
    fun `keywords, strings and comments are coloured`() {
        val code = "val x = \"hi\" // note"
        val tokens = highlight(code, "kotlin").map { code.substring(it.start, it.end) to it.token }
        assertEquals(listOf("val" to Token.Keyword, "\"hi\"" to Token.Text, "// note" to Token.Comment), tokens)
    }
}
