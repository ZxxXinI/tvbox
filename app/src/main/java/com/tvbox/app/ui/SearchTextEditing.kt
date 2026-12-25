package com.tvbox.app.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.text.BreakIterator
import java.util.Locale

internal fun TextFieldValue.moveSearchCaret(direction: Int): TextFieldValue {
    val offset = if (selection.collapsed) {
        searchCharacterBoundary(text, selection.end, forward = direction > 0)
    } else if (direction > 0) selection.max else selection.min
    return copy(selection = TextRange(offset), composition = null)
}

internal fun TextFieldValue.insertSearchCharacter(character: Char): TextFieldValue =
    replaceSearchSelection(selection.min, selection.max, character.toString())

internal fun TextFieldValue.deleteSearchCharacter(): TextFieldValue {
    if (!selection.collapsed) return replaceSearchSelection(selection.min, selection.max, "")
    val end = selection.end
    val start = searchCharacterBoundary(text, end, forward = false)
    return if (start == end) this else replaceSearchSelection(start, end, "")
}

private fun TextFieldValue.replaceSearchSelection(start: Int, end: Int, replacement: String): TextFieldValue =
    TextFieldValue(text.replaceRange(start, end, replacement), TextRange(start + replacement.length))

private fun searchCharacterBoundary(text: String, offset: Int, forward: Boolean): Int {
    val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
    val boundary = if (forward) boundaries.following(offset) else boundaries.preceding(offset)
    return if (boundary != BreakIterator.DONE) boundary else if (forward) text.length else 0
}
