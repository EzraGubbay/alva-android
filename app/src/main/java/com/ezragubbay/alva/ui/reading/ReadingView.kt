package com.ezragubbay.alva.ui.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ezragubbay.alva.markdown.Align
import com.ezragubbay.alva.markdown.Block
import com.ezragubbay.alva.markdown.Inline
import com.ezragubbay.alva.markdown.Span
import com.ezragubbay.alva.markdown.Token
import com.ezragubbay.alva.markdown.highlight
import com.ezragubbay.alva.markdown.parseInline
import com.ezragubbay.alva.ui.theme.LocalAlvaColors
import com.ezragubbay.alva.ui.theme.Mono
import com.ezragubbay.alva.ui.theme.Sans
import com.ezragubbay.alva.ui.theme.Serif

private val Body =
    TextStyle(fontFamily = Serif, fontSize = 17.5.sp, lineHeight = 28.sp, textDirection = TextDirection.Content)

private fun heading(level: Int): TextStyle =
    when (level) {
        1 -> Body.copy(fontSize = 29.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
        2 -> Body.copy(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold)
        3 -> Body.copy(fontSize = 18.5.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
        else -> Body.copy(fontSize = 17.5.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
    }

/** The rendered document. Each top-level block is one lazily drawn row, so long files open at once. */
@Composable
fun ReadingView(blocks: List<Block>, state: LazyListState, modifier: Modifier = Modifier) {
    val colors = LocalAlvaColors.current
    SelectionContainer(modifier) {
        CompositionLocalProvider(LocalContentColor provides colors.text) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
            ) {
                itemsIndexed(blocks) { index, block ->
                    Box(Modifier.fillMaxWidth().padding(top = if (index == 0) 4.dp else gapAbove(block))) {
                        BlockView(block)
                    }
                }
            }
        }
    }
}

private fun gapAbove(block: Block) =
    when (block) {
        is Block.Heading -> if (block.level <= 2) 26.dp else 20.dp
        else -> 14.dp
    }

private val RTL = Regex("[֐-ࣿיִ-﷽ﹰ-ﻼ]")
private val LTR = Regex("[A-Za-zÀ-ɏͰ-ԯ]")

/** True when the first letter of the block's text belongs to a right-to-left script. */
private fun rightToLeft(block: Block): Boolean {
    val text: Inline =
        when (block) {
            is Block.Paragraph -> block.text
            is Block.Heading -> block.text
            is Block.Quote -> return block.blocks.firstOrNull()?.let(::rightToLeft) ?: false
            is Block.Callout ->
                return if (block.title.isNotEmpty()) rightToLeft(Block.Paragraph(block.title)) else block.blocks.firstOrNull()?.let(::rightToLeft) ?: false
            is Block.ListBlock -> return block.items.firstOrNull()?.blocks?.firstOrNull()?.let(::rightToLeft) ?: false
            is Block.Table -> block.header.firstOrNull().orEmpty()
            else -> return false
        }
    val joined = text.filterIsInstance<Span.Text>().joinToString("") { it.text }
    val rtl = RTL.find(joined)?.range?.first ?: return false
    val ltr = LTR.find(joined)?.range?.first ?: Int.MAX_VALUE
    return rtl < ltr
}

@Composable
private fun BlockView(block: Block) {
    val direction = if (rightToLeft(block)) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        when (block) {
            is Block.Heading -> InlineText(block.text, heading(block.level), Modifier.fillMaxWidth())
            is Block.Paragraph -> InlineText(block.text, Body, Modifier.fillMaxWidth())
            is Block.MathBlock -> MathBlockView(block.tex)
            is Block.Code -> if (block.language == "algorithm") AlgorithmView(block.code) else CodeView(block)
            is Block.Quote -> QuoteView(block)
            is Block.Callout -> CalloutView(block)
            is Block.ListBlock -> ListView(block)
            is Block.Table -> TableView(block)
            is Block.Html -> SourceBox(block.html)
            is Block.FrontMatter -> SourceBox(block.text)
            Block.Rule -> HorizontalDivider(Modifier.padding(vertical = 8.dp), color = LocalAlvaColors.current.rule)
        }
    }
}

@Composable
private fun Blocks(blocks: List<Block>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { BlockView(it) }
    }
}

@Composable
private fun MathBlockView(tex: String) {
    val colors = LocalAlvaColors.current
    val density = LocalDensity.current
    val ink = LocalContentColor.current
    val sizePx = with(density) { (Body.fontSize * 1.08f).toPx() }
    val icon = remember(tex, sizePx, ink) { mathIcon(tex, sizePx, ink.toArgb(), true) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (icon == null) {
            Text(
                tex,
                Modifier.fillMaxWidth().background(colors.surface2, RoundedCornerShape(8.dp)).padding(12.dp),
                color = colors.claim.ink,
                style = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp),
            )
        } else {
            Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                val size = with(density) { Modifier.size(icon.width.toDp(), icon.height.toDp()) }
                MathCanvas(icon, size.padding(0.dp))
            }
        }
    }
}

@Composable
private fun CodeView(block: Block.Code) {
    val colors = LocalAlvaColors.current
    val text =
        remember(block, colors) {
            buildAnnotatedString {
                append(block.code)
                for (span in highlight(block.code, block.language)) {
                    val style =
                        when (span.token) {
                            Token.Keyword -> SpanStyle(color = colors.accentText, fontWeight = FontWeight.SemiBold)
                            Token.Text -> SpanStyle(color = colors.example.ink)
                            Token.Comment -> SpanStyle(color = colors.muted, fontStyle = FontStyle.Italic)
                            Token.Number -> SpanStyle(color = colors.claim.ink)
                        }
                    addStyle(style, span.start, span.end)
                }
            }
        }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2)
                .border(1.dp, colors.rule, RoundedCornerShape(8.dp)),
        ) {
            if (block.language.isNotEmpty()) {
                Text(
                    block.language,
                    Modifier.padding(start = 12.dp, top = 8.dp),
                    color = colors.muted,
                    style = TextStyle(fontFamily = Sans, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            Text(
                text,
                Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
                color = colors.text,
                style = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 20.sp),
                softWrap = false,
            )
        }
    }
}

/** Pseudocode: prose type between two heavy rules, formulas typeset, indentation kept. */
@Composable
private fun AlgorithmView(code: String) {
    val colors = LocalAlvaColors.current
    val lines = remember(code) { code.lines().map { line -> line to parseInline(line) } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val thick = 2.dp.toPx()
                    drawRect(colors.text, Offset(0f, 0f), Size(size.width, thick))
                    drawRect(colors.text, Offset(0f, size.height - thick), Size(size.width, thick))
                }.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            for ((line, spans) in lines) {
                val indent = line.takeWhile { it == ' ' || it == '\t' }.sumOf { if (it == '\t') 4 else 1 as Int } / 4
                InlineText(spans, Body.copy(fontSize = 16.sp, lineHeight = 25.sp), Modifier.padding(start = (indent * 22).dp))
            }
        }
    }
}

/** Front matter and raw HTML: shown as written. */
@Composable
private fun SourceBox(text: String) {
    val colors = LocalAlvaColors.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text,
            Modifier
                .fillMaxWidth()
                .background(colors.surface, RoundedCornerShape(8.dp))
                .border(1.dp, colors.rule, RoundedCornerShape(8.dp))
                .padding(12.dp),
            color = colors.text2,
            style = TextStyle(fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 19.sp),
        )
    }
}

/** A bar down the leading edge, on the right for right-to-left text. */
private fun Modifier.leadingBar(color: Color, rtl: Boolean): Modifier =
    drawBehind {
        val width = 3.dp.toPx()
        drawRect(color, Offset(if (rtl) size.width - width else 0f, 0f), Size(width, size.height))
    }

@Composable
private fun QuoteView(block: Block.Quote) {
    val colors = LocalAlvaColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    CompositionLocalProvider(LocalContentColor provides colors.text2) {
        Blocks(block.blocks, Modifier.fillMaxWidth().leadingBar(colors.rule, rtl).padding(start = 16.dp))
    }
}

@Composable
private fun CalloutView(block: Block.Callout) {
    val colors = LocalAlvaColors.current
    val tint = colors.tint(block.kind)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape =
        if (rtl) RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp) else RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tint.fill)
            .leadingBar(tint.ink, rtl)
            .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val label = block.kind.replaceFirstChar { it.uppercase() }
        val title = if (block.title.isEmpty()) listOf(Span.Text(label)) else block.title
        CompositionLocalProvider(LocalContentColor provides tint.ink) {
            InlineText(
                title,
                TextStyle(
                    fontFamily = Sans,
                    fontSize = 15.5.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDirection = TextDirection.Content,
                ),
            )
        }
        if (block.blocks.isNotEmpty()) Blocks(block.blocks)
    }
}

@Composable
private fun ListView(block: Block.ListBlock) {
    val colors = LocalAlvaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        block.items.forEachIndexed { index, item ->
            Row {
                Box(Modifier.widthIn(min = 26.dp).padding(end = 8.dp), contentAlignment = Alignment.TopEnd) {
                    when (item.checked) {
                        null ->
                            Text(
                                if (block.ordered) "${block.start + index}." else "•",
                                color = colors.accent,
                                style = Body.copy(fontWeight = if (block.ordered) FontWeight.Normal else FontWeight.Bold),
                            )
                        else ->
                            Icon(
                                if (item.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (item.checked) "Done" else "Not done",
                                modifier = Modifier.padding(top = 4.dp).size(20.dp),
                                tint = if (item.checked) colors.accent else colors.muted,
                            )
                    }
                }
                Blocks(item.blocks, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TableView(table: Block.Table) {
    val colors = LocalAlvaColors.current
    val density = LocalDensity.current
    val columns = table.header.size
    if (columns == 0) return
    val rows = listOf(table.header) + table.rows
    val rowEdges = remember(table) { IntArray(rows.size + 1) }
    val cellStyle = Body.copy(fontSize = 15.5.sp, lineHeight = 23.sp)
    val maxColumn = with(density) { 260.dp.roundToPx() }
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Layout(
            modifier =
                Modifier.drawBehind {
                    val thick = 2.dp.toPx()
                    val thin = 1.dp.toPx()
                    drawRect(colors.text, Offset(0f, 0f), Size(size.width, thick))
                    drawRect(colors.text, Offset(0f, size.height - thick), Size(size.width, thick))
                    for (row in 1 until rows.size) {
                        val color = if (row == 1) colors.text else colors.rule
                        drawRect(color, Offset(0f, rowEdges[row].toFloat()), Size(size.width, thin))
                    }
                },
            content = {
                rows.forEachIndexed { rowIndex, row ->
                    for (column in 0 until columns) {
                        val align =
                            when (table.aligns.getOrNull(column)) {
                                Align.Center -> TextAlign.Center
                                Align.End -> TextAlign.End
                                else -> TextAlign.Start
                            }
                        InlineText(
                            row.getOrNull(column).orEmpty(),
                            if (rowIndex == 0) cellStyle.copy(fontWeight = FontWeight.SemiBold) else cellStyle,
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            textAlign = align,
                        )
                    }
                }
            },
        ) { measurables, _ ->
            val widths =
                IntArray(columns) { column ->
                    rows.indices.maxOf { row -> measurables[row * columns + column].maxIntrinsicWidth(Constraints.Infinity) }
                        .coerceAtMost(maxColumn)
                }
            val placeables =
                measurables.mapIndexed { index, measurable -> measurable.measure(Constraints.fixedWidth(widths[index % columns])) }
            var y = with(density) { 2.dp.roundToPx() }
            val tops = IntArray(rows.size)
            for (row in rows.indices) {
                rowEdges[row] = y
                tops[row] = y
                y += (0 until columns).maxOf { placeables[row * columns + it].height }
            }
            rowEdges[rows.size] = y
            layout(widths.sum(), y + with(density) { 2.dp.roundToPx() }) {
                placeables.forEachIndexed { index, placeable ->
                    val column = index % columns
                    placeable.placeRelative(widths.take(column).sum(), tops[index / columns])
                }
            }
        }
    }
}
