package com.tvbox.app.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTextEditingTest {
    @Test
    fun insertsAndErasesAtTheCaretWithoutChangingTheRestOfTheQuery() {
        val initial = TextFieldValue("AGZZ", TextRange(4))
        val moved = initial.moveSearchCaret(-1).moveSearchCaret(-1)
        assertEquals(TextFieldValue("AGZZ", TextRange(2)), moved)
        val inserted = moved.insertSearchCharacter('2')
        assertEquals(TextFieldValue("AG2ZZ", TextRange(3)), inserted)
        assertEquals(moved, inserted.deleteSearchCharacter())
    }

    @Test
    fun movesAndDeletesChineseAndSupplementaryCharactersAsUnits() {
        val input = TextFieldValue("阿🎬Z", TextRange(3))
        assertEquals(TextRange(1), input.moveSearchCaret(-1).selection)
        assertEquals(TextRange(4), input.moveSearchCaret(1).selection)
        assertEquals(TextFieldValue("阿Z", TextRange(1)), input.deleteSearchCharacter())
    }

    @Test
    fun handlesTheBeginningAndEndAndReplacesSelectedText() {
        val input = TextFieldValue("ABC")
        assertEquals(input, input.deleteSearchCharacter())
        assertEquals(TextRange.Zero, input.moveSearchCaret(-1).selection)
        assertEquals(TextRange(3), TextFieldValue("ABC", TextRange(3)).moveSearchCaret(1).selection)
        val selected = input.copy(selection = TextRange(2, 1))
        assertEquals(TextFieldValue("A9C", TextRange(2)), selected.insertSearchCharacter('9'))
        assertEquals(TextFieldValue("AC", TextRange(1)), selected.deleteSearchCharacter())
    }
}
