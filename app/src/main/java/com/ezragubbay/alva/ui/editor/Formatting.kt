package com.ezragubbay.alva.ui.editor

/** Text with a selection; [start] <= [end]. */
data class Edit(val text: String, val start: Int, val end: Int)

/** Puts [marker] around the selection, or takes it off when it is already there. With no selection: an empty pair. */
fun toggleWrap(edit: Edit, marker: String, closing: String = marker): Edit {
    val (text, start, end) = edit
    val inside = text.substring(start, end)
    val before = text.substring(0, start)
    val after = text.substring(end)
    return when {
        before.endsWith(marker) && after.startsWith(closing) ->
            Edit(before.dropLast(marker.length) + inside + after.drop(closing.length), start - marker.length, end - marker.length)
        inside.length >= marker.length + closing.length && inside.startsWith(marker) && inside.endsWith(closing) -> {
            val bare = inside.substring(marker.length, inside.length - closing.length)
            Edit(before + bare + after, start, start + bare.length)
        }
        else -> Edit(before + marker + inside + closing + after, start + marker.length, end + marker.length)
    }
}

private fun lineStart(text: String, at: Int): Int = text.lastIndexOf('\n', at - 1) + 1

private fun mapLines(edit: Edit, change: (index: Int, line: String) -> String): Edit {
    val from = lineStart(edit.text, edit.start)
    val to = edit.text.indexOf('\n', edit.end).let { if (it < 0) edit.text.length else it }
    val lines = edit.text.substring(from, to).split('\n')
    val changed = lines.mapIndexed(change)
    val block = changed.joinToString("\n")
    val firstShift = changed.first().length - lines.first().length
    val collapsed = edit.start == edit.end
    return Edit(
        edit.text.substring(0, from) + block + edit.text.substring(to),
        if (collapsed) (edit.start + firstShift).coerceAtLeast(from) else from,
        if (collapsed) (edit.start + firstShift).coerceAtLeast(from) else from + block.length,
    )
}

private val LINE_MARK = Regex("""^(\s*)(?:#{1,6}[ \t]+|>[ \t]?|[-*+][ \t]+\[[ xX]][ \t]+|[-*+][ \t]+|\d{1,9}[.)][ \t]+)""")

/**
 * Starts each selected line with [prefix] ("- ", "> ", "- [ ] ", "1. "), or removes it when every line has it.
 * A different list or quote marker already there is replaced. "1. " numbers the lines.
 */
fun toggleLinePrefix(edit: Edit, prefix: String): Edit {
    val numbered = prefix == "1. "
    val from = lineStart(edit.text, edit.start)
    val to = edit.text.indexOf('\n', edit.end).let { if (it < 0) edit.text.length else it }
    val lines = edit.text.substring(from, to).split('\n')

    fun has(line: String) =
        if (numbered) Regex("""^\s*\d{1,9}[.)][ \t]+""").containsMatchIn(line) else line.trimStart().startsWith(prefix) ||
            (prefix == "> " && line.trimStart().startsWith(">"))
    val remove = lines.all(::has)
    return mapLines(edit) { index, line ->
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val bare = LINE_MARK.find(line)?.let { line.substring(it.value.length) } ?: line.substring(indent.length)
        if (remove) indent + bare else indent + (if (numbered) "${index + 1}. " else prefix) + bare
    }
}

/** No heading, then #, ##, ###, then none again. */
fun cycleHeading(edit: Edit): Edit =
    mapLines(edit) { index, line ->
        if (index > 0) return@mapLines line
        val hashes = line.takeWhile { it == '#' }.length
        val bare = if (hashes in 1..6 && line.getOrNull(hashes)?.isWhitespace() == true) line.substring(hashes).trimStart() else line
        val level = if (bare === line) 1 else if (hashes >= 3) 0 else hashes + 1
        if (level == 0) bare else "#".repeat(level) + " " + bare
    }

/** `[selection](…)` with the caret where the address goes. */
fun insertLink(edit: Edit): Edit {
    val label = edit.text.substring(edit.start, edit.end)
    val text = edit.text.substring(0, edit.start) + "[" + label + "]()" + edit.text.substring(edit.end)
    val caret = edit.start + label.length + 3
    return Edit(text, caret, caret)
}

private val ITEM = Regex("""^(\s*(?:>\s?)*)([-*+]|\d{1,9}[.)])([ \t]+)(\[[ xX]][ \t]+)?""")

/**
 * Called when a line break was just typed at [caret] (the position after it): continues the list or quote of the
 * line above, or ends the list when that line was an empty item. Null when there is nothing to do.
 */
fun continueList(text: String, caret: Int): Edit? {
    if (caret < 1 || text[caret - 1] != '\n') return null
    val from = lineStart(text, caret - 1)
    val line = text.substring(from, caret - 1)
    val match = ITEM.find(line)
    if (match == null) {
        val quote = Regex("""^\s*(?:>\s?)+""").find(line)?.value ?: return null
        if (line.length == quote.length) return Edit(text.substring(0, from) + text.substring(caret), from, from)
        val next = text.substring(0, caret) + quote + text.substring(caret)
        return Edit(next, caret + quote.length, caret + quote.length)
    }
    if (line.length == match.value.length) {
        // An empty item: the break ends the list. A blank line is left behind, or the next text would still
        // belong to the last item.
        val kept = match.groupValues[1].takeIf { it.contains('>') }.orEmpty()
        val next = text.substring(0, from) + kept + "\n" + kept + text.substring(caret)
        val at = from + kept.length * 2 + 1
        return Edit(next, at, at)
    }
    val marker = match.groupValues[2]
    val number = marker.dropLast(1).toIntOrNull()
    val nextMarker = if (number == null) marker else "${number + 1}${marker.last()}"
    val box = if (match.groupValues[4].isEmpty()) "" else "[ ] "
    val lead = match.groupValues[1] + nextMarker + match.groupValues[3] + box
    return Edit(text.substring(0, caret) + lead + text.substring(caret), caret + lead.length, caret + lead.length)
}
