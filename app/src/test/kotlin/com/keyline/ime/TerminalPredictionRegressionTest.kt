package com.keyline.ime

import android.text.InputType
import android.text.Selection
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.inputmethodservice.InputMethodService
import com.keyline.engine.GlideDecoder
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TerminalPredictionRegressionTest {
    private lateinit var kb: RunningKeyboard

    @Before fun start() {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), Language.VIETNAMESE)
        kb = RunningKeyboard()
        kb.forgetLearning()
    }

    /** Like z2term: composing stays local; commits are sent and the editable is cleared. */
    private class Stream(view: View) : BaseInputConnection(view, true) {
        val sent = StringBuilder()
        override fun commitText(text: CharSequence?, cursor: Int): Boolean {
            val ok = super.commitText(text, cursor)
            flush()
            return ok
        }
        override fun finishComposingText(): Boolean {
            val ok = super.finishComposingText()
            flush()
            return ok
        }
        private fun flush() {
            sent.append(editable)
            editable!!.clear()
            Selection.setSelection(editable!!, 0)
        }
        override fun deleteSurroundingText(before: Int, after: Int): Boolean {
            assertTrue("never delete unknown terminal text", before <= sent.length)
            sent.delete(sent.length - before, sent.length)
            return super.deleteSurroundingText(before, after)
        }
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DEL && sent.isNotEmpty()) {
                sent.delete(sent.offsetByCodePoints(sent.length, -1), sent.length)
            }
            return true
        }
    }

    private fun terminal(options: Int = 0): Stream {
        kb.field(RunningKeyboard.TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, pkg = "com.zerotoship.z2term", options = options)
        val stream = Stream(View(kb.app))
        InputMethodService::class.java.getDeclaredField("mInputConnection").apply { isAccessible = true }.set(kb.service, stream)
        val info = EditorInfo().apply {
            inputType = RunningKeyboard.TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            packageName = "com.zerotoship.z2term"
            privateImeOptions = "com.zerotoship.z2term.terminal"
            imeOptions = options
        }
        kb.service.onStartInputView(info, false)
        kb.view.setBase(Base.FULL)
        return stream
    }

    private fun glide(word: String) {
        val centers = buildMap {
            for ((r, row) in KeySets.LETTER_ROWS.withIndex()) {
                val left = (10 - row.length) / 2f
                row.forEachIndexed { i, c -> put(c, GlideDecoder.Point(left + i + 0.5f, r.toFloat())) }
            }
        }
        kb.service.onGlide(word.map { centers.getValue(it) }, centers)
    }

    @Test fun z2termAllowsExplicitGlideAndKeepsContextAfterTheEditorFlushes() {
        Prefs.setGlide(kb.app, true)
        val stream = terminal()
        assertTrue(kb.view.glideEnabled)
        glide("xin")
        assertEquals("xin ", stream.sent.toString())
        assertEquals("", stream.getTextBeforeCursor(64, 0).toString())
        assertTrue(kb.bar().toString(), "chào" in kb.bar())
        kb.service.onSuggestion(kb.bar().indexOf("chào"))
        assertEquals("xin chào ", stream.sent.toString())
        kb.service.onText(",")
        assertEquals("xin chào, ", stream.sent.toString())
    }

    @Test fun z2termDoesNotAutocorrectCommandsOrPersistTheirWords() {
        val stream = terminal()
        val lm = kb.engine.decoder!!.languageModel
        val before = java.io.StringWriter().also(lm::writeUserData).toString()
        kb.keys("git status ")
        assertEquals("git status ", stream.sent.toString())
        kb.keys("tiếp ")
        assertTrue(kb.bar().toString(), "theo" in kb.bar().take(3))
        assertEquals(before, java.io.StringWriter().also(lm::writeUserData).toString())
    }

    @Test fun switchingEditorsDropsTheTerminalShadowContext() {
        terminal().also { kb.keys("xin ") }
        val other = terminal()
        assertFalse("old predictions must not leak to a new session", "chào" in kb.bar())
        kb.service.onText(".")
        assertEquals(".", other.sent.toString())
    }

    @Test fun suggestionsAfterTiepWorkWithoutPressingSpace() {
        val field = kb.field()
        kb.keys("tiếp")
        val phrase = kb.bar().indexOf("tiếp theo")
        assertTrue(kb.bar().toString(), phrase in 0..2)
        assertEquals("tiếp", field.toString())
        kb.service.onSuggestion(phrase)
        assertEquals("tiếp theo ", field.toString())
    }

    @Test fun suggestionsAfterTiepSpaceKeepTheoAmongTheThreeVisibleWords() {
        kb.field()
        kb.keys("tiếp ")
        assertTrue(kb.bar().toString(), "theo" in kb.bar().take(3))
    }

    @Test fun punctuationAttachesToExistingTextEvenWithoutARecentCommit() {
        for (mark in listOf(".", ",")) {
            val field = kb.field()
            field.commitText("xin ", 1)
            kb.service.onText(mark)
            assertEquals("xin$mark ", field.toString())
        }
    }

    @Test fun punctuationAfterPredictionAndGlideHasNoLeadingSpace() {
        for (useGlide in listOf(false, true)) {
            Prefs.setGlide(kb.app, true)
            val field = kb.field()
            if (useGlide) glide("xin") else kb.keys("xin ")
            kb.service.onText(",")
            assertFalse(field.toString(), " ," in field.toString())
            assertEquals("xin, ", field.toString())
        }
    }

    @Test fun punctuationDoesNotEatIndentationOrExactFieldSpacing() {
        val prose = kb.field()
        prose.commitText("\n    ", 1)
        kb.service.onText(".")
        assertEquals("\n    .", prose.toString())
        val uri = kb.field(RunningKeyboard.TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        kb.keys("example ")
        kb.service.onText(".")
        assertEquals("example .", uri.toString())
    }
}
