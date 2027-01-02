package com.keyline.ime

import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import com.keyline.engine.LanguageModel

/** A bounded, in-memory history for one editable. Never persisted or used for terminal key events. */
internal class EditHistory {
    data class State(val text: String, val start: Int, val end: Int) {
        companion object {
            fun read(ic: InputConnection): State? {
                val extracted = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = MAX_TEXT + 1 }, 0) ?: return null
                val text = extracted.text?.toString() ?: return null
                // Partial windows do not establish absolute selection bounds safely.
                if (extracted.startOffset != 0 || extracted.partialStartOffset >= 0 || text.length > MAX_TEXT ||
                    extracted.selectionStart !in 0..text.length || extracted.selectionEnd !in 0..text.length) return null
                return State(text, extracted.selectionStart, extracted.selectionEnd)
            }
        }
    }

    data class Learning(val model: LanguageModel, val word: String, val prev: String?, val delta: Int) {
        fun apply(forward: Boolean) {
            if ((if (forward) delta else -delta) > 0) model.learn(word, prev, allowNew = false)
            else model.unlearn(word, prev)
        }
    }

    private data class Entry(val before: State, val after: State, val learning: List<Learning>, val composing: Boolean)
    private val past = ArrayDeque<Entry>()
    private val future = ArrayDeque<Entry>()
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun clear() { past.clear(); future.clear() }

    fun validate(current: State?) {
        val expected = past.lastOrNull()?.after ?: future.lastOrNull()?.before ?: return
        if (current != expected) clear()
    }

    fun record(before: State?, after: State?, joinWord: Boolean, composing: Boolean, learning: List<Learning>) {
        if (before == null || after == null) { clear(); return }
        validate(before)
        if (before.text == after.text) return
        future.clear()
        val previous = past.lastOrNull()
        if (joinWord && previous?.composing == true && previous.after == before) {
            past.removeLast()
            past.addLast(Entry(previous.before, after, previous.learning + learning, composing))
        } else past.addLast(Entry(before, after, learning, composing))
        while (past.size > MAX_EDITS || past.sumOf { it.before.text.length + it.after.text.length } > MAX_STORAGE) past.removeFirst()
    }

    fun move(ic: InputConnection, redo: Boolean): Boolean {
        val source = if (redo) future else past
        val entry = source.lastOrNull() ?: return false
        val expected = if (redo) entry.before else entry.after
        val target = if (redo) entry.after else entry.before
        if (State.read(ic) != expected) { clear(); return false }
        if (!replace(ic, expected, target)) { clear(); return false }
        source.removeLast()
        (if (redo) past else future).addLast(entry.copy(composing = false))
        if (redo) entry.learning.forEach { it.apply(true) }
        else entry.learning.asReversed().forEach { it.apply(false) }
        return true
    }

    /** Replace only the changed range, preserving spans and editor data outside it. */
    private fun replace(ic: InputConnection, from: State, to: State): Boolean {
        var prefix = 0
        while (prefix < minOf(from.text.length, to.text.length) && from.text[prefix] == to.text[prefix]) prefix++
        if (prefix > 0 && prefix < from.text.length && from.text[prefix].isLowSurrogate()) prefix--
        var suffix = 0
        while (suffix < minOf(from.text.length, to.text.length) - prefix &&
            from.text[from.text.lastIndex - suffix] == to.text[to.text.lastIndex - suffix]) suffix++
        val end = from.text.length - suffix
        if (end in 1 until from.text.length && from.text[end].isLowSurrogate()) suffix--
        ic.beginBatchEdit()
        return try {
            ic.finishComposingText()
            ic.setSelection(prefix, from.text.length - suffix) &&
                ic.commitText(to.text.substring(prefix, to.text.length - suffix), 1) &&
                ic.setSelection(to.start, to.end) && State.read(ic) == to
        } finally { ic.endBatchEdit() }
    }

    companion object {
        private const val MAX_EDITS = 32
        private const val MAX_TEXT = 16_384
        private const val MAX_STORAGE = 262_144
    }
}
