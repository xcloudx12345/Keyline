package com.keyline.ime

import android.widget.EditText
import com.keyline.engine.VietnameseMode
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DraftKeyboardTest {
    private fun editor(text: String) = EditText(RuntimeEnvironment.getApplication()).apply { setText(text); setSelection(length()) }

    @Test fun vietnameseModifiersAndBackspaceEditOnlyTheCurrentSyllable() {
        val editor = editor("tôi ")
        val keys = KeylineView(editor.context)
        val draft = DraftKeyboard(editor, keys, VietnameseMode.TELEX) {}
        "tieengs".forEach(draft::onKeyLetter)
        assertEquals("tôi tiếng", editor.text.toString())
        draft.onBackspace()
        assertEquals("tôi tiêng", editor.text.toString())
        draft.onSpace()
        "vieetj".forEach(draft::onKeyLetter)
        assertEquals("tôi tiêng việt", editor.text.toString())
    }

    @Test fun selectionAndCursorChangesInvalidateOldComposition() {
        val editor = editor("xin chào")
        val keys = KeylineView(editor.context)
        val draft = DraftKeyboard(editor, keys, VietnameseMode.TELEX) {}
        editor.setSelection(0, 3)
        "banj".forEach(draft::onKeyLetter)
        assertEquals("bạn chào", editor.text.toString())
        editor.setSelection(editor.length())
        draft.onSpace()
        draft.onText("nhé")
        assertEquals("bạn chào nhé", editor.text.toString())
    }

    @Test fun deletionAndCursorRespectEmojiGraphemeBoundaries() {
        val editor = editor("xin 👩‍💻")
        val draft = DraftKeyboard(editor, KeylineView(editor.context), VietnameseMode.PREDICT) {}
        draft.onBackspace()
        assertEquals("xin ", editor.text.toString())
        draft.onText("👍🏽")
        draft.onCursor(-1)
        assertEquals(4, editor.selectionStart)
        draft.onCursor(1)
        assertEquals(editor.length(), editor.selectionStart)
    }

    @Test fun vniAndShiftWorkWithoutApplyingAutomaticCorrection() {
        val editor = editor("")
        val keys = KeylineView(editor.context)
        val draft = DraftKeyboard(editor, keys, VietnameseMode.VNI) {}
        draft.onShift()
        draft.onKeyLetter('d')
        draft.onText("9")
        draft.onKeyLetter('a')
        draft.onKeyLetter('n')
        draft.onKeyLetter('g')
        assertEquals("Đang", editor.text.toString())
        assertEquals(Shift.OFF, keys.shift)
    }
}
