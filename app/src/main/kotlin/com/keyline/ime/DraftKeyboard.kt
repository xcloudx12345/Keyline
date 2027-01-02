package com.keyline.ime

import android.icu.text.BreakIterator
import android.widget.EditText
import com.keyline.engine.GlideDecoder
import com.keyline.engine.VietnameseInput
import com.keyline.engine.VietnameseMode

/** A preview's keys edit only its local Editable; they never reach the app's InputConnection. */
internal class DraftKeyboard(
    private val editor: EditText,
    private val keys: KeylineView,
    private val mode: VietnameseMode,
    private val done: () -> Unit,
) : KeylineView.Listener {
    private var raw = ""
    private var rendered = ""
    private var rawStart = -1
    private val start get() = minOf(editor.selectionStart, editor.selectionEnd).coerceIn(0, editor.length())
    private val end get() = maxOf(editor.selectionStart, editor.selectionEnd).coerceIn(start, editor.length())

    private fun forget() { raw = ""; rendered = ""; rawStart = -1 }
    private fun replace(text: String) {
        val at = start
        editor.text.replace(at, end, text)
        editor.setSelection((at + text.length).coerceAtMost(editor.length()))
    }

    private fun stillComposing() = rawStart >= 0 && start == end && end == rawStart + rendered.length &&
        end <= editor.length() && editor.text.substring(rawStart, end) == rendered

    private fun type(text: String) {
        if (mode == VietnameseMode.PREDICT || !text.all { it.isLetter() || mode == VietnameseMode.VNI && it.isDigit() }) {
            forget(); replace(text); return
        }
        if (!stillComposing()) { forget(); rawStart = start }
        val previousEnd = if (rendered.isEmpty()) end else rawStart + rendered.length
        raw += text
        rendered = VietnameseInput.compose(raw, mode)
        editor.text.replace(rawStart, previousEnd, rendered)
        editor.setSelection((rawStart + rendered.length).coerceAtMost(editor.length()))
    }

    override fun onKeyLetter(letter: Char) {
        type(if (keys.shift == Shift.OFF) letter.lowercase() else letter.uppercase())
        if (keys.shift == Shift.ONCE) keys.shift = Shift.OFF
    }
    override fun onExactLetter(letter: Char) { forget(); replace(letter.toString()) }
    override fun onText(text: String) = type(text)
    override fun onPaste(text: String) { forget(); replace(text) }
    override fun onEmoji(emoji: String) = onPaste(emoji)
    override fun onSpace() { forget(); replace(" ") }
    override fun onEnter() { forget(); replace("\n") }
    override fun onBackspace() {
        if (raw.isNotEmpty() && stillComposing()) {
            val to = end
            raw = raw.dropLast(1)
            rendered = VietnameseInput.compose(raw, mode)
            editor.text.replace(rawStart, to, rendered)
            editor.setSelection(rawStart + rendered.length)
            if (raw.isEmpty()) forget()
        } else {
            forget()
            if (start != end) replace("") else if (start > 0) {
                val at = start
                val boundary = BreakIterator.getCharacterInstance().apply { setText(editor.text.toString()) }.preceding(at)
                editor.text.delete(boundary.coerceAtLeast(0), at)
                editor.setSelection(boundary.coerceAtLeast(0))
            }
        }
    }
    override fun onDeleteWord() {
        forget()
        if (start != end) replace("") else {
            val at = start
            val match = Regex("\\S+\\s*$").find(editor.text.substring(0, at)) ?: return
            editor.text.delete(match.range.first, at)
            editor.setSelection(match.range.first)
        }
    }
    override fun onCursor(dir: Int) {
        forget()
        val at = if (dir < 0) start else end
        val iterator = BreakIterator.getCharacterInstance().apply { setText(editor.text.toString()) }
        val next = if (dir < 0) iterator.preceding(at) else iterator.following(at)
        if (next != BreakIterator.DONE) editor.setSelection(next)
    }
    override fun onShift() { keys.shift = when (keys.shift) { Shift.OFF -> Shift.ONCE; Shift.ONCE -> Shift.LOCK; Shift.LOCK -> Shift.OFF } }
    override fun onHide() = done()
    override fun onSettings() = done()
    override fun onVoice() = done()
    override fun onSpaceLongPress() = Unit
    override fun onCursorDone() = Unit
    override fun onUndo() = false
    override fun onRedo() = false
    override fun onLetterTap(x: Float) = Unit
    override fun onSuggestion(slot: Int) = Unit
    override fun onSuggestionLongPress(slot: Int) = Unit
    override fun onGlide(points: List<GlideDecoder.Point>, centers: Map<Char, GlideDecoder.Point>) = Unit
}
