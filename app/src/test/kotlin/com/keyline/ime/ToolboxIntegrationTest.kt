package com.keyline.ime

import android.view.MotionEvent
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ToolboxIntegrationTest {
    private lateinit var kb: RunningKeyboard
    @Before fun start() { kb = RunningKeyboard() }

    private fun heldTools(compact: Boolean): Popups.Choices {
        kb.layOut()
        val layout = KeylineView::class.java.getDeclaredField("layout").apply { isAccessible = true }.get(kb.view) as KeyLayout
        val key = layout.keys.first { it.action == if (compact) Action.SHIFT else Action.SETTINGS }
        kb.touch(MotionEvent.ACTION_DOWN, key.rect.centerX(), Look(kb.app).sizes.band + key.rect.centerY())
        kb.idle(700)
        val popups = KeylineView::class.java.getDeclaredField("popups").apply { isAccessible = true }.get(kb.view) as Popups
        return popups.choices ?: throw AssertionError("Holding the tool key should offer editing actions")
    }

    @Test fun undoAndRedoAreReachableWithoutAddingKeysToCompact() {
        Prefs.setCompact(kb.app, true)
        val field = kb.field(full = false)
        kb.service.onPaste("draft")
        val tools = heldTools(compact = true)
        assertTrue(tools.items.toString(), "Undo" in tools.items && "Redo" in tools.items)
        tools.onPick(tools.items.indexOf("Undo"))
        assertEquals("", field.toString())
        tools.onPick(tools.items.indexOf("Redo"))
        assertEquals("draft", field.toString())
    }

    @Test fun fullKeyboardToolsCanUndoTheLastPaste() {
        val field = kb.field()
        kb.service.onPaste("draft")
        val tools = heldTools(compact = false)
        assertTrue(tools.items.toString(), "Undo" in tools.items)
        tools.onPick(tools.items.indexOf("Undo"))
        assertEquals("", field.toString())
    }
}
