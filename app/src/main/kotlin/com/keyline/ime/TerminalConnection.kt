package com.keyline.ime

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper

/**
 * A terminal flushes committed text to its PTY and can only return the composing
 * word. Keep a bounded tail of this keyboard's own successful edits for this
 * input session. Never read terminal output, save commands or infer text before
 * that tail. Navigation, actions and editor changes discard it.
 */
internal class TerminalConnection(val target: InputConnection) : InputConnectionWrapper(target, false) {
    private var committed = ""
    private var composing = ""

    fun clear() {
        committed = ""
        composing = ""
    }

    private fun append(text: String) {
        committed = (committed + text).substringAfterLast('\n').substringAfterLast('\r').takeLast(LIMIT)
    }

    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence =
        (committed + composing).takeLast(n.coerceAtLeast(0))

    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
        val ok = super.setComposingText(text, newCursorPosition)
        if (ok) composing = text?.toString().orEmpty().takeLast(LIMIT)
        return ok
    }

    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
        val ok = super.commitText(text, newCursorPosition)
        if (ok) {
            append(text?.toString().orEmpty())
            composing = ""
        }
        return ok
    }

    override fun finishComposingText(): Boolean {
        val ok = super.finishComposingText()
        if (ok) {
            append(composing)
            composing = ""
        }
        return ok
    }

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        // All automatic replacements must be wholly within our known tail.
        if (beforeLength < 0 || afterLength != 0 || beforeLength > committed.length) return false
        val ok = super.deleteSurroundingText(beforeLength, afterLength)
        if (ok) committed = committed.dropLast(beforeLength)
        return ok
    }

    override fun sendKeyEvent(event: KeyEvent): Boolean {
        val ok = super.sendKeyEvent(event)
        if (ok && event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_DEL && composing.isEmpty() && committed.isNotEmpty()) {
                committed = committed.substring(0, committed.offsetByCodePoints(committed.length, -1))
            } else {
                clear()
            }
        }
        return ok
    }

    override fun setSelection(start: Int, end: Int): Boolean {
        clear()
        return super.setSelection(start, end)
    }

    override fun performEditorAction(editorAction: Int): Boolean {
        clear()
        return super.performEditorAction(editorAction)
    }

    private companion object { const val LIMIT = 256 }
}
