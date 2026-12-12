package com.ezragubbay.alva.ui.reading

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import com.ezragubbay.alva.markdown.Inline
import com.ezragubbay.alva.markdown.Mark
import com.ezragubbay.alva.markdown.Span
import com.ezragubbay.alva.ui.theme.AlvaColors
import com.ezragubbay.alva.ui.theme.LocalAlvaColors
import com.ezragubbay.alva.ui.theme.Mono

private class Built(val text: AnnotatedString, val content: Map<String, InlineTextContent>)

private val OPENABLE = Regex("""^(https?://|mailto:)\S+""", RegexOption.IGNORE_CASE)

/** A line of text with its marks, links and formulas. */
@Composable
fun InlineText(
    spans: Inline,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    val colors = LocalAlvaColors.current
    val density = LocalDensity.current
    val ink = LocalContentColor.current
    val sizePx = with(density) { style.fontSize.toPx() }
    val built = remember(spans, colors, sizePx, ink) { build(spans, colors, sizePx, ink, density) }
    Text(built.text, modifier, color = ink, style = style, textAlign = textAlign, inlineContent = built.content)
}

private fun build(spans: Inline, colors: AlvaColors, sizePx: Float, ink: Color, density: Density): Built {
    val content = HashMap<String, InlineTextContent>()
    val text =
        buildAnnotatedString {
            spans.forEachIndexed { index, span ->
                when (span) {
                    is Span.Text -> {
                        val style = spanStyle(span, colors)
                        val link = span.link?.takeIf { OPENABLE.containsMatchIn(it) }
                        if (link != null) {
                            val linkStyle = SpanStyle(color = colors.accentText, textDecoration = TextDecoration.Underline)
                            withLink(LinkAnnotation.Url(link, TextLinkStyles(linkStyle))) {
                                withStyle(style) { append(span.text) }
                            }
                        } else {
                            withStyle(style) { append(span.text) }
                        }
                    }
                    is Span.Math -> {
                        val icon = mathIcon(span.tex, sizePx, ink.toArgb(), span.display)
                        if (icon == null) {
                            withStyle(SpanStyle(fontFamily = Mono, fontSize = 0.88.em, color = colors.claim.ink)) {
                                append("$" + span.tex + "$")
                            }
                        } else {
                            val id = "math$index"
                            val above = (icon.height - icon.depth).coerceAtLeast(1)
                            val placeholder =
                                with(density) {
                                    Placeholder(icon.width.toSp(), above.toSp(), PlaceholderVerticalAlign.AboveBaseline)
                                }
                            // The box ends on the baseline; the part of the formula below it is drawn past the box.
                            content[id] = InlineTextContent(placeholder) { MathCanvas(icon, Modifier.fillMaxSize()) }
                            appendInlineContent(id, span.tex)
                        }
                    }
                    is Span.Image ->
                        withStyle(SpanStyle(color = colors.muted, fontStyle = FontStyle.Italic)) {
                            append("[image: " + span.alt.ifBlank { span.url.substringAfterLast('/') } + "]")
                        }
                }
            }
        }
    return Built(text, content)
}

private fun spanStyle(span: Span.Text, colors: AlvaColors): SpanStyle {
    var style = SpanStyle()
    val marks = span.marks
    if (Mark.Bold in marks) style = style.copy(fontWeight = FontWeight.Bold)
    if (Mark.Italic in marks) style = style.copy(fontStyle = FontStyle.Italic)
    if (Mark.Strike in marks) style = style.copy(textDecoration = TextDecoration.LineThrough)
    if (Mark.Code in marks) style = style.copy(fontFamily = Mono, fontSize = 0.86.em, background = colors.surface2)
    if (Mark.Wiki in marks) style = style.copy(color = colors.accentText)
    if (Mark.Highlight in marks) style = style.copy(background = colors.mark)
    span.term?.let { style = style.copy(background = colors.tint(it).fill) }
    return style
}
