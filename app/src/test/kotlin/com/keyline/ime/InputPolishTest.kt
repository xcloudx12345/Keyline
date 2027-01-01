package com.keyline.ime

import android.view.MotionEvent
import com.keyline.engine.GlideDecoder
import com.keyline.ime.RunningKeyboard.Companion.SENTENCES
import com.keyline.ime.RunningKeyboard.Companion.TEXT
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class InputPolishTest {
    private lateinit var kb: RunningKeyboard

    @Before fun start() {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), Language.VIETNAMESE)
        kb = RunningKeyboard()
        kb.forgetLearning()
    }

    private inline fun <reified T> part(name: String): T =
        KeylineView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(kb.view) as T

    private val band get() = Look(kb.app).sizes.band

    private fun tap(x: Float, y: Float) {
        kb.touch(MotionEvent.ACTION_DOWN, x, y + band)
        kb.touch(MotionEvent.ACTION_UP, x, y + band)
    }

    private fun gesture(points: List<GlideDecoder.Point>, cancel: Boolean = false) {
        kb.touch(MotionEvent.ACTION_DOWN, points.first().x, points.first().y + band)
        points.drop(1).forEach { kb.touch(MotionEvent.ACTION_MOVE, it.x, it.y + band) }
        kb.touch(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP, points.last().x, points.last().y + band)
    }

    private fun fullPath(word: String): Pair<List<GlideDecoder.Point>, Map<Char, GlideDecoder.Point>> {
        val centers = buildMap {
            for ((r, row) in KeySets.LETTER_ROWS.withIndex()) {
                val left = (10 - row.length) / 2f
                row.forEachIndexed { i, c -> put(c, GlideDecoder.Point(left + i + 0.5f, r.toFloat())) }
            }
        }
        return word.map { centers.getValue(it) } to centers
    }

    @Test fun sentenceStartsStayLowercaseUntilShiftIsChosen() {
        val field = kb.field(SENTENCES)
        assertEquals(Shift.OFF, kb.view.shift)
        kb.keys("xin ")
        assertEquals("xin ", field.toString())
        kb.service.onText(".")
        assertEquals(Shift.OFF, kb.view.shift)
        kb.service.onShift()
        kb.keys("chao ")
        assertTrue(field.toString(), field.toString().endsWith("Chào "))
    }

    @Test fun automaticCapitalsCanBeRestoredAndBackedUp() {
        Prefs.prefs(kb.app).edit().putBoolean("auto_capitalize", true).apply()
        val saved = Prefs.export(kb.app)
        Prefs.prefs(kb.app).edit().putBoolean("auto_capitalize", false).apply()
        Prefs.restore(kb.app, saved)
        kb.field(SENTENCES)
        assertEquals(Shift.ONCE, kb.view.shift)
    }

    @Test fun glideImmediatelyOffersTheNextWordAndPickingItAppends() {
        Prefs.setGlide(kb.app, true)
        val field = kb.field(TEXT)
        val (path, centers) = fullPath("xin")
        kb.service.onGlide(path, centers)
        assertEquals("xin ", field.toString())
        assertEquals("lỗi", kb.bar().first())
        assertTrue(kb.bar().toString(), "chào" in kb.bar().take(3))
        kb.service.onSuggestion(kb.bar().indexOf("chào"))
        assertEquals("xin chào ", field.toString())
    }

    @Test fun predictionsHaveThreeReadableSlotsAfterTyping() {
        kb.field(TEXT)
        kb.keys("xin ")
        assertTrue(kb.bar().toString(), "chào" in kb.bar().take(3))
        kb.layOut()
        val bar = part<SuggestionBar>("suggestions")
        assertEquals(listOf(0, 1, 2), listOf(1, 3, 5).map { bar.at(bar.area.left + bar.area.width() * it / 6) })
    }

    @Test fun aHorizontalLetterSwipeNeverInsertsSpaceOrDeletesTextWithGlideOff() {
        for (right in listOf(false, true)) {
            val field = kb.field(TEXT)
            field.commitText("xin ", 1)
            kb.layOut()
            val keys = part<KeyLayout>("layout").keys
            val a = keys.first { it.text == if (right) "a" else "l" }.rect
            val b = keys.first { it.text == if (right) "l" else "a" }.rect
            gesture(listOf(GlideDecoder.Point(a.centerX(), a.centerY()), GlideDecoder.Point(b.centerX(), b.centerY())))
            assertEquals("right=$right", "xin ", field.toString())
        }
    }

    private fun stripPath(word: String): List<GlideDecoder.Point> {
        val area = part<Strip>("strip").area
        val density = kb.app.resources.displayMetrics.density
        val layout = Language.VIETNAMESE.layout
        val margin = 10 * density
        val middle = (area.top + margin + 9 * density + area.bottom - 10.5f * density) / 2f
        return word.map { c ->
            val i = layout.index(c)
            GlideDecoder.Point(margin + layout.x(i) / 10 * (kb.view.width - 2 * margin), middle + (layout.row(i) - 1) * 6.5f * density)
        }
    }

    @Test fun glideWorksOnBothStripLayoutsWithoutDeletingThePreviousWord() {
        for (compact in listOf(false, true)) {
            Prefs.setCompact(kb.app, compact)
            Prefs.setGlide(kb.app, true)
            val field = kb.field(TEXT, full = false)
            field.commitText("bạn ", 1)
            kb.layOut()
            gesture(stripPath("xin"))
            assertEquals("compact=$compact", "bạn xin ", field.toString())
        }
    }

    @Test fun canceledCompactGlideCommitsNothing() {
        Prefs.setCompact(kb.app, true)
        Prefs.setGlide(kb.app, true)
        val field = kb.field(TEXT, full = false)
        kb.layOut()
        gesture(stripPath("xin"), cancel = true)
        kb.idle(1000)
        assertEquals("", field.toString())
    }

    @Test fun compactShiftMenuOpensClipboardAndPastesAStoredCopy() {
        Prefs.setCompact(kb.app, true)
        val field = kb.field(TEXT, full = false)
        kb.copy("nội dung đã sao chép")
        kb.layOut()
        val shift = part<KeyLayout>("layout").keys.first { it.action == Action.SHIFT }.rect
        kb.touch(MotionEvent.ACTION_DOWN, shift.centerX(), shift.centerY() + band)
        kb.idle(650)
        kb.touch(MotionEvent.ACTION_UP, shift.centerX(), shift.centerY() + band)
        kb.idle(500)
        kb.layOut()
        assertTrue("Clipboard panel opens from compact Shift hold", kb.view.canGoBack())
        val clips = part<ClipPanel>("clips")
        tap(clips.listArea.centerX(), clips.listArea.top + 28 * kb.app.resources.displayMetrics.density)
        assertEquals("nội dung đã sao chép", field.toString())
        assertTrue(kb.view.back())
        kb.idle(500)
        assertFalse("Back restores letters", part<Boolean>("symbols"))
    }

    @Test fun compactSettingsNoLongerOccupyTheSuggestionBar() {
        Prefs.setCompact(kb.app, true)
        kb.field(TEXT, full = false)
        kb.layOut()
        val keys = part<KeyLayout>("layout").keys
        assertFalse(keys.any { it.action == Action.SETTINGS })
        val bar = part<SuggestionBar>("suggestions")
        val area = bar.area
        val barKey = Look(kb.app).sizes.barKey
        assertEquals(kb.view.width - 3 * barKey, area.width(), 1f)
    }
}
