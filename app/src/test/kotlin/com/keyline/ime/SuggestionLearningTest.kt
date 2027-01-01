package com.keyline.ime

import android.app.AlertDialog
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.keyline.ime.RunningKeyboard.Companion.TEXT
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class SuggestionLearningTest {
    private lateinit var kb: RunningKeyboard
    @Before fun start() {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), Language.VIETNAMESE)
        kb = RunningKeyboard()
    }
    private inline fun <reified T> part(name: String): T =
        KeylineView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(kb.view) as T

    private fun swipe(from: Key, dx: Float) {
        val x = from.rect.centerX()
        val y = from.rect.centerY() + Look(kb.app).sizes.band
        kb.touch(MotionEvent.ACTION_DOWN, x, y)
        kb.touch(MotionEvent.ACTION_MOVE, x + dx, y)
        kb.touch(MotionEvent.ACTION_UP, x + dx, y)
        kb.idle(700)
    }

    @Test fun fullControlKeysHaveNoHorizontalSpaceOrWordDeleteGesture() {
        for (action in listOf(Action.SPACE, Action.SHIFT, Action.SETTINGS, Action.MODE)) {
            for (dx in listOf(-180f, 180f)) {
                val field = kb.field(TEXT)
                field.commitText("xin chào ", 1)
                kb.layOut()
                swipe(part<KeyLayout>("layout").keys.first { it.action == action }, dx)
                assertEquals("$action $dx", "xin chào ", field.toString())
            }
        }
    }

    @Test fun fullSymbolsHaveNoHorizontalSpaceOrWordDeleteGesture() {
        for (dx in listOf(-180f, 180f)) {
            val field = kb.field(TEXT)
            field.commitText("xin chào ", 1)
            kb.view.setSymbols(true)
            kb.layOut()
            swipe(part<KeyLayout>("layout").keys.first { it.text == "5" }, dx)
            assertEquals("xin chào ", field.toString())
        }
    }

    @Test fun bestPredictionIsInTheMiddleAndSidesKeepTheirOriginalActions() {
        kb.field(TEXT)
        kb.layOut()
        kb.view.setSuggestions(arrayOf("giống như", "giống nhau", "mình", "tiếp"), -1, 3)
        val bar = part<SuggestionBar>("suggestions")
        assertEquals(0, bar.at(bar.area.centerX()))
        assertEquals(1, bar.at(bar.area.left + bar.area.width() / 6))
        assertEquals(2, bar.at(bar.area.right - bar.area.width() / 6))
        assertTrue(bar.maxScroll > 0)
        bar.scroll.position = bar.maxScroll
        assertEquals(3, bar.at(bar.area.right - bar.area.width() / 6))
    }

    @Test fun aLongBestPhraseStillOccupiesTheMiddleSlot() {
        kb.field(TEXT)
        kb.layOut()
        kb.view.setSuggestions(arrayOf("một cụm từ dài để kiểm tra thanh gợi ý", "trái", "phải"), -1, 3)
        val bar = part<SuggestionBar>("suggestions")
        assertEquals(1, bar.at(bar.area.left + bar.area.width() / 6))
        assertEquals(0, bar.at(bar.area.centerX()))
        assertEquals(2, bar.at(bar.area.right - bar.area.width() / 6))
    }

    @Test fun aSinglePredictionIsCenteredAndEmptySidesDoNothing() {
        kb.field(TEXT)
        kb.layOut()
        kb.view.setSuggestions(arrayOf("chào"), -1, 3)
        val bar = part<SuggestionBar>("suggestions")
        assertEquals(0, bar.at(bar.area.centerX()))
        assertEquals(-1, bar.at(bar.area.left + bar.area.width() / 6))
        assertEquals(-1, bar.at(bar.area.right - bar.area.width() / 6))
    }

    @Test fun tappingTheCenteredPredictionInsertsItsOwnWord() {
        val field = kb.field(TEXT)
        kb.keys("xin ")
        val best = kb.bar().first()
        kb.layOut()
        val bar = part<SuggestionBar>("suggestions")
        val y = bar.area.centerY() + Look(kb.app).sizes.band
        kb.touch(MotionEvent.ACTION_DOWN, bar.area.centerX(), y)
        kb.touch(MotionEvent.ACTION_UP, bar.area.centerX(), y)
        assertEquals("xin $best ", field.toString())
    }

    @Test fun acceptingUnknownVietnameseDoesNotTeachOneOffGarbage() {
        Prefs.setAutocorrect(kb.app, false)
        for (word in listOf("thqí", "vsò", "trqng", "vuot")) {
            val field = kb.field(TEXT)
            kb.keys("$word ")
            assertEquals("$word ", field.toString())
            assertFalse(word, kb.engine.decoder!!.languageModel.knows(word))
        }
        assertTrue(kb.engine.decoder!!.languageModel.addedWords().isEmpty())
    }

    @Test fun generatedPhraseCommitsAndUndoRestoresItsLearning() {
        val field = kb.field(TEXT)
        kb.keys("xin ")
        val lm = kb.engine.decoder!!.languageModel
        lm.loadTrigrams("xin\tchào\t1000\tbạn\t1000\n".reader())
        // Refresh from the current editor context, then select the generated phrase.
        kb.synced(field)
        val refresh = KeylineService::class.java.getDeclaredMethod("refresh").apply { isAccessible = true }
        refresh.invoke(kb.service)
        val phrase = kb.bar().indexOf("chào bạn")
        assertTrue(kb.bar().toString(), phrase >= 0)
        val before = java.io.StringWriter().also(lm::writeUserData).toString()
        kb.service.onSuggestion(phrase)
        assertEquals("xin chào bạn ", field.toString())
        kb.service.onBackspace()
        assertEquals("xin ", field.toString())
        assertEquals(before, java.io.StringWriter().also(lm::writeUserData).toString())
    }

    private fun views(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()

    @Test fun aNameCanBeAddedIntentionallyInYourWords() {
        val activity = Robolectric.buildActivity(WordsActivity::class.java).setup().get()
        kb.idle()
        val labels = views(activity.window.decorView).filterIsInstance<TextView>()
        assertTrue("Explicit Add a word entry exists", labels.any { it.text.toString() == "Add a word" })
        var button: View = labels.first { it.text.toString() == "Add a word" }
        while (!button.hasOnClickListeners()) button = button.parent as View
        button.performClick()
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        views(dialog.window!!.decorView).filterIsInstance<EditText>().single().setText("Zorblax")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        assertTrue(kb.engine.decoder!!.languageModel.knows("Zorblax"))
    }
}
