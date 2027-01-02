package com.keyline.ime

import android.view.View
import android.widget.Button
import android.inputmethodservice.InputMethodService
import android.graphics.Rect
import android.view.KeyEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoiceIntegrationTest {
    private fun panel(kb: RunningKeyboard): VoicePanel? = (0 until kb.frame.childCount)
        .map { kb.frame.getChildAt(it) }.filterIsInstance<VoicePanel>().firstOrNull()

    @Test fun openingDoesNotWriteAndExplicitInsertionUsesExistingPasteAndUndo() {
        val kb = RunningKeyboard()
        val field = kb.field()
        kb.service.onPaste("xin ")
        kb.service.onVoice()
        val panel = panel(kb)!!
        assertEquals("xin ", field.toString())
        panel.preview.setText("chào bạn")
        panel.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("xin chào bạn", field.toString())
        assertNull(panel(kb))
        assertEquals(View.VISIBLE, kb.view.visibility)
        assertTrue(kb.service.onUndo())
        assertEquals("xin ", field.toString())
    }

    @Test fun changedTextRejectsStaleInsertion() {
        val kb = RunningKeyboard()
        val field = kb.field()
        kb.service.onVoice()
        val panel = panel(kb)!!
        panel.preview.setText("bản nháp")
        field.commitText("đã đổi", 1)
        panel.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("đã đổi", field.toString())
        assertNotNull(panel(kb))
    }

    @Test fun editorSwitchAndHideDiscardPreview() {
        val kb = RunningKeyboard()
        val first = kb.field()
        kb.service.onVoice()
        val old = panel(kb)!!
        old.preview.setText("không chèn")
        val second = kb.field()
        old.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("", first.toString())
        assertEquals("", second.toString())
        assertNull(panel(kb))
        kb.service.onVoice()
        kb.service.onHide()
        assertNull(panel(kb))
    }

    @Test fun privateFieldsCannotOpenOnlineVoice() {
        val kb = RunningKeyboard()
        kb.field(RunningKeyboard.PASSWORD)
        kb.service.onVoice()
        assertNull(panel(kb))
        kb.field(options = RunningKeyboard.INCOGNITO)
        kb.service.onVoice()
        assertNull(panel(kb))
    }

    @Test fun terminalUsesExistingCommitAndNeverSendsEnter() {
        val kb = RunningKeyboard()
        val field = kb.field(pkg = "com.zerotoship.z2term")
        kb.service.onVoice()
        val panel = panel(kb)!!
        panel.preview.setText("nội dung")
        panel.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("nội dung", field.toString())
        assertTrue(field.actions.isEmpty())
    }

    @Test fun localKeyboardEditsPreviewWithoutTouchingTheExternalField() {
        val kb = RunningKeyboard()
        val field = kb.field()
        kb.service.onVoice()
        val panel = panel(kb)!!
        panel.preview.setText("tôi đang học")
        panel.preview.setSelection(9, 12)
        panel.findViewWithTag<Button>("voice_edit").performClick()
        val keys = panel.editKeys.listener!!
        keys.onText("làm")
        keys.onSpace()
        keys.onText("việc")
        assertEquals("tôi đang làm việc", panel.preview.text.toString())
        assertEquals("", field.toString())
        panel.findViewWithTag<Button>("voice_edit").performClick()
        panel.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("tôi đang làm việc", field.toString())
    }

    @Test fun toolInsetsCoverThePanelAndDraftKeyboardInsteadOfTheHiddenTypingView() {
        val kb = RunningKeyboard()
        kb.field()
        kb.layOut()
        kb.service.onVoice()
        val panel = panel(kb)!!
        panel.findViewWithTag<Button>("voice_edit").performClick()
        kb.layOut()
        val insets = InputMethodService.Insets()
        kb.service.onComputeInsets(insets)
        val location = IntArray(2).also(kb.frame::getLocationInWindow)
        assertEquals(Rect(location[0], location[1], location[0] + kb.frame.width, location[1] + kb.frame.height), insets.touchableRegion.bounds)
        assertEquals(location[1], insets.contentTopInsets)
        assertTrue(kb.service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
        assertTrue(kb.service.onKeyUp(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)))
        assertNotNull(panel(kb))
        assertEquals(View.GONE, panel.editKeys.visibility)
        assertTrue(kb.service.onKeyUp(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)))
        assertNull(panel(kb))
    }

    @Test fun recreatingInputViewDiscardsTheOldPreviewAndItsKeyboard() {
        val kb = RunningKeyboard()
        val field = kb.field()
        kb.service.onVoice()
        val old = panel(kb)!!
        old.preview.setText("không chèn bản nháp cũ")
        kb.service.onCreateInputView()
        assertNull(panel(kb))
        assertNull(old.editKeys.listener)
        old.findViewWithTag<Button>("voice_insert").performClick()
        assertEquals("", field.toString())
    }
}
