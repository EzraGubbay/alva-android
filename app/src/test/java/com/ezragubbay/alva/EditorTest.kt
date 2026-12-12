package com.ezragubbay.alva

import com.ezragubbay.alva.ui.editor.Edit
import com.ezragubbay.alva.ui.editor.Kind
import com.ezragubbay.alva.ui.editor.continueList
import com.ezragubbay.alva.ui.editor.cycleHeading
import com.ezragubbay.alva.ui.editor.sourceStyles
import com.ezragubbay.alva.ui.editor.toggleLinePrefix
import com.ezragubbay.alva.ui.editor.toggleWrap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTest {
    @Test
    fun `bold wraps, unwraps and opens an empty pair`() {
        assertEquals(Edit("a **b** c", 4, 5), toggleWrap(Edit("a b c", 2, 3), "**"))
        assertEquals(Edit("a b c", 2, 3), toggleWrap(Edit("a **b** c", 4, 5), "**"))
        assertEquals(Edit("a b c", 2, 3), toggleWrap(Edit("a **b** c", 2, 7), "**"))
        assertEquals(Edit("****", 2, 2), toggleWrap(Edit("", 0, 0), "**"))
    }

    @Test
    fun `line prefixes toggle and replace each other`() {
        assertEquals("- a\n- b", toggleLinePrefix(Edit("a\nb", 0, 3), "- ").text)
        assertEquals("a\nb", toggleLinePrefix(Edit("- a\n- b", 0, 7), "- ").text)
        assertEquals("1. a\n2. b", toggleLinePrefix(Edit("- a\n- b", 0, 7), "1. ").text)
        assertEquals("- [ ] a", toggleLinePrefix(Edit("- a", 1, 1), "- [ ] ").text)
        assertEquals(Edit("> a", 3, 3), toggleLinePrefix(Edit("a", 1, 1), "> "))
    }

    @Test
    fun `heading cycles through three levels`() {
        var edit = Edit("Title", 2, 2)
        val seen = (1..4).map { edit = cycleHeading(edit); edit.text }
        assertEquals(listOf("# Title", "## Title", "### Title", "Title"), seen)
    }

    @Test
    fun `a line break continues a list and an empty item ends it`() {
        assertEquals(Edit("- a\n- ", 6, 6), continueList("- a\n", 4))
        assertEquals(Edit("3. a\n4. ", 8, 8), continueList("3. a\n", 5))
        assertEquals(Edit("- [x] a\n- [ ] ", 14, 14), continueList("- [x] a\n", 8))
        assertEquals(Edit("- a\n\n", 5, 5), continueList("- a\n- \n", 7))
        assertNull(continueList("plain\n", 6))
    }

    @Test
    fun `source styling finds headings, emphasis and code without touching formulas`() {
        val source = "# Title\nsome **bold** and \$a*b*c\$\n```\n**no**\n```"
        val styles = sourceStyles(source)

        fun text(kind: Kind) = styles.filter { it.kind == kind }.map { source.substring(it.start, it.end) }
        assertEquals(listOf("# Title"), text(Kind.H1))
        assertEquals(listOf("**bold**"), text(Kind.Bold))
        assertEquals(listOf("\$a*b*c\$"), text(Kind.Math))
        assertTrue(text(Kind.Italic).isEmpty())
        assertEquals(listOf("```", "**no**", "```"), text(Kind.Code))
        assertTrue(styles.all { it.start in 0..it.end && it.end <= source.length })
    }
}
