package com.ezragubbay.alva.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.StrikethroughS
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ezragubbay.alva.ui.theme.AlvaColors
import com.ezragubbay.alva.ui.theme.LocalAlvaColors
import com.ezragubbay.alva.ui.theme.Mono
import com.ezragubbay.alva.ui.theme.Serif

/** Colours and weights the Markdown source; the characters and their positions are left as they are. */
private class SourceTransformation(private val colors: AlvaColors) : VisualTransformation {
    private var lastSource: String? = null
    private var lastStyled: AnnotatedString? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val styled =
            lastStyled?.takeIf { lastSource == source } ?: AnnotatedString(
                source,
                sourceStyles(source).map { AnnotatedString.Range(style(it.kind), it.start, it.end) },
            ).also {
                lastSource = source
                lastStyled = it
            }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    private fun style(kind: Kind): SpanStyle =
        when (kind) {
            Kind.H1 -> SpanStyle(fontSize = 1.45.em, fontWeight = FontWeight.SemiBold)
            Kind.H2 -> SpanStyle(fontSize = 1.22.em, fontWeight = FontWeight.SemiBold)
            Kind.H3 -> SpanStyle(fontSize = 1.08.em, fontWeight = FontWeight.SemiBold)
            Kind.Marker -> SpanStyle(color = colors.muted, fontWeight = FontWeight.Normal)
            Kind.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
            Kind.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
            Kind.Strike -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            Kind.Highlight -> SpanStyle(background = colors.mark)
            Kind.Code -> SpanStyle(fontFamily = Mono, fontSize = 0.86.em, background = colors.surface2)
            Kind.Math -> SpanStyle(fontFamily = Mono, fontSize = 0.86.em, color = colors.accentText)
            Kind.Link -> SpanStyle(color = colors.accentText, textDecoration = TextDecoration.Underline)
            Kind.ListMarker -> SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)
            Kind.Quote -> SpanStyle(color = colors.muted)
        }
}

@Composable
fun Editor(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAlvaColors.current
    val transformation = remember(colors) { SourceTransformation(colors) }
    // An empty file is there to be written in: the keyboard comes up at once.
    val focus = remember { FocusRequester() }
    val startEmpty = remember { value.text.isEmpty() }
    LaunchedEffect(Unit) { if (startEmpty) focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxSize().focusRequester(focus),
        textStyle =
            TextStyle(
                color = colors.text,
                fontFamily = Serif,
                fontSize = 17.sp,
                lineHeight = 27.sp,
                textDirection = TextDirection.Content,
            ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        visualTransformation = transformation,
        cursorBrush = SolidColor(colors.accent),
        decorationBox = { field -> Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) { field() } },
    )
}

private class Action(val icon: ImageVector, val label: String, val run: (Edit) -> Edit)

private val ACTIONS =
    listOf(
        Action(Icons.Outlined.Title, "Heading", ::cycleHeading),
        Action(Icons.Outlined.FormatBold, "Bold") { toggleWrap(it, "**") },
        Action(Icons.Outlined.FormatItalic, "Italic") { toggleWrap(it, "*") },
        Action(Icons.Outlined.StrikethroughS, "Strikethrough") { toggleWrap(it, "~~") },
        Action(Icons.Outlined.Code, "Code") { toggleWrap(it, "`") },
        Action(Icons.Outlined.Functions, "Formula") { toggleWrap(it, "$") },
        Action(Icons.Outlined.Link, "Link", ::insertLink),
        Action(Icons.AutoMirrored.Outlined.FormatListBulleted, "Bullet list") { toggleLinePrefix(it, "- ") },
        Action(Icons.Outlined.FormatListNumbered, "Numbered list") { toggleLinePrefix(it, "1. ") },
        Action(Icons.Outlined.CheckBox, "Task") { toggleLinePrefix(it, "- [ ] ") },
        Action(Icons.Outlined.FormatQuote, "Quote") { toggleLinePrefix(it, "> ") },
    )

/** The row of formatting buttons that sits on top of the keyboard. */
@Composable
fun FormatBar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onEdit: ((Edit) -> Edit) -> Unit,
) {
    val colors = LocalAlvaColors.current
    Box(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.rule)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
            }
            for (action in ACTIONS) {
                IconButton(onClick = { onEdit(action.run) }) {
                    Icon(action.icon, contentDescription = action.label, tint = colors.text2)
                }
            }
        }
    }
}
