package com.keyline.ime

import android.text.Selection
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EditHistoryIntegrationTest {
    private lateinit var kb: RunningKeyboard
    @Before fun start() { kb = RunningKeyboard() }

    // Invoke the intended user action while the pre-implementation build still compiles.
    private fun undo(): Boolean = action("onUndo")
    private fun redo(): Boolean = action("onRedo")
    private fun action(name: String): Boolean =
        KeylineService::class.java.methods.firstOrNull { it.name == name && it.parameterCount == 0 }
            ?.invoke(kb.service) as? Boolean ?: false

    @Test fun separatePastesUndoAndRedoInOrder() {
        val field = kb.field()
        kb.service.onPaste("xin ")
        kb.service.onPaste("chào")
        assertTrue(undo())
        assertEquals("xin ", field.toString())
        assertTrue(undo())
        assertEquals("", field.toString())
        assertFalse(undo())
        assertTrue(redo())
        assertEquals("xin ", field.toString())
        assertTrue(redo())
        assertEquals("xin chào", field.toString())
    }

    @Test fun composingLettersAndAcceptedSpaceAreOneUndoStep() {
        val field = kb.field()
        kb.keys("hello world ")
        assertEquals("hello world ", field.toString())
        assertTrue(undo())
        assertEquals("hello ", field.toString())
        assertTrue(undo())
        assertEquals("", field.toString())
        assertTrue(redo())
        assertEquals("hello ", field.toString())
    }

    @Test fun freshInputAfterUndoDiscardsRedo() {
        val field = kb.field()
        kb.service.onPaste("old")
        assertTrue(undo())
        kb.service.onPaste("new")
        assertFalse(redo())
        assertEquals("new", field.toString())
        assertTrue(undo())
        assertEquals("", field.toString())
    }

    @Test fun undoRestoresSelectedTextAndItsSelection() {
        val field = kb.field()
        kb.service.onPaste("hello world")
        Selection.setSelection(field.text, 6, 11)
        kb.synced(field)
        kb.service.onPaste("bạn")
        assertEquals("hello bạn", field.toString())
        assertTrue(undo())
        assertEquals("hello world", field.toString())
        assertEquals(6, Selection.getSelectionStart(field.text))
        assertEquals(11, Selection.getSelectionEnd(field.text))
    }

    @Test fun cursorMovementCannotApplyAnOldEditEvenWithoutACallback() {
        val field = kb.field()
        kb.service.onPaste("stay here")
        Selection.setSelection(field.text, 0)
        assertFalse(undo())
        assertEquals("stay here", field.toString())
        Selection.setSelection(field.text, field.text.length)
        assertFalse(undo())
    }

    @Test fun anotherEditorNeverReceivesThePreviousEditorsText() {
        val first = kb.field(pkg = "first.app")
        kb.service.onPaste("private draft")
        val second = kb.field(pkg = "second.app")
        assertFalse(undo())
        assertFalse(redo())
        assertEquals("", second.toString())
        assertEquals("private draft", first.toString())
    }

    @Test fun undoAndRedoReverseWordLearningOnce() {
        val field = kb.field()
        kb.forgetLearning()
        kb.keys("hello ")
        val learned = kb.engine.learned()!!.first
        assertTrue(learned, "u\thello\t1\n" in learned)
        assertTrue(undo())
        assertEquals("", field.toString())
        assertFalse(kb.engine.learned()!!.first.contains("u\thello\t"))
        assertTrue(redo())
        assertEquals("hello ", field.toString())
        assertEquals(learned, kb.engine.learned()!!.first)
    }

    @Test fun boundedHistoryDropsOldPastesButRetainsRecentOnes() {
        val field = kb.field()
        repeat(100) { kb.service.onPaste("x") }
        var count = 0
        while (undo()) {
            count++
            assertTrue("history must be bounded", count <= 64)
        }
        assertTrue("recent edits remain available", count >= 16)
        assertEquals(100 - count, field.text.length)
    }

    @Test fun privateFieldsHaveNoRecoverableHistory() {
        for ((type, options) in listOf(RunningKeyboard.PASSWORD to 0, RunningKeyboard.TEXT to RunningKeyboard.INCOGNITO)) {
            val field = kb.field(type = type, options = options)
            kb.service.onPaste("secret")
            assertFalse(undo())
            assertFalse(redo())
            assertEquals("secret", field.toString())
        }
    }
}
