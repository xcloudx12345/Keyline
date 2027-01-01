package com.keyline.ime

import com.keyline.ime.RunningKeyboard.Companion.TEXT
import com.keyline.ime.RunningKeyboard.Companion.PASSWORD
import com.keyline.ime.RunningKeyboard.Companion.INCOGNITO
import com.keyline.ime.RunningKeyboard.Companion.waitFor
import java.io.StringWriter
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VietnameseTypingTest {
    private lateinit var kb: RunningKeyboard

    @Before fun start() {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), Language.VIETNAMESE)
        kb = RunningKeyboard()
        kb.forgetLearning()
    }

    private val lm get() = kb.engine.decoder!!.languageModel

    @Test fun theBarPredictsAfterACommittedSyllable() {
        val field = kb.field(TEXT)
        kb.keys("xin ")
        assertEquals("xin ", field.toString())
        assertTrue(kb.bar().toString(), "chào" in kb.bar())
        kb.service.onSuggestion(kb.bar().indexOf("chào"))
        assertEquals("xin chào ", field.toString())
        assertTrue(kb.bar().toString(), "bạn" in kb.bar())
    }

    @Test fun fullKeyboardRestoresDStrokeAndTones() {
        val field = kb.field(TEXT)
        kb.keys("di hoc tieng viet ")
        assertEquals("đi học tiếng việt ", field.toString())
    }

    @Test fun theStripDecodesVietnameseWithoutAccentTaps() {
        val field = kb.field(TEXT, full = false)
        kb.strip("tieng")
        kb.service.onSpace()
        kb.strip("viet")
        kb.service.onSpace()
        assertEquals("tiếng việt ", field.toString())
    }

    @Test fun undoRestorationKeepsTheOriginalUnaccentedInput() {
        val field = kb.field(TEXT)
        kb.keys("tieng ")
        assertEquals("tiếng ", field.toString())
        kb.service.onBackspace()
        assertEquals("tieng", field.toString())
        kb.service.onSpace()
        assertEquals("tieng ", field.toString())
    }

    @Test fun autocorrectCanBeDisabled() {
        Prefs.setAutocorrect(kb.app, false)
        val field = kb.field(TEXT)
        kb.keys("tieng viet ")
        assertEquals("tieng viet ", field.toString())
    }

    @Test fun explicitToneIsNotReplaced() {
        val field = kb.field(TEXT)
        kb.keys("bàn ")
        assertEquals("bàn ", field.toString())
    }

    @Test fun allTonesAndVowelShapesAreAvailableByHoldingKeys() {
        val offered = "aeiouyd".flatMap { Language.VIETNAMESE.alternates(it.toString()) }.joinToString("")
        for (c in "ăâđêôơưằắẳẵặầấẩẫậềếểễệờớởỡợừứửữựỳýỷỹỵ") assertTrue(c.toString(), c in offered)
        assertFalse("English alternates unchanged", "đ" in Language.ENGLISH.alternates("d"))
    }

    @Test fun everyAccentChoiceFitsAndCanBeReached() {
        kb.field(TEXT)
        kb.layOut()
        val popups = KeylineView::class.java.getDeclaredField("popups").apply { isAccessible = true }.get(kb.view) as Popups
        val density = kb.app.resources.displayMetrics.density
        val anchor = android.graphics.RectF(50 * density, 90 * density, 90 * density, 130 * density)
        val pointer = Pointer(Region.KEY, null, anchor.centerX(), anchor.centerY(), 0)
        val items = listOf("o") + Language.VIETNAMESE.alternates("o")
        popups.open(Popups.Kind.KEY, pointer, items, 0, anchor, 40 * density) {}
        val row = popups.choices!!
        assertTrue(row.rows >= 2)
        assertTrue(row.left + row.columns * row.cell + 8 * density <= kb.view.width)
        assertTrue(row.rowHeight >= 30 * density)
        for (i in items.indices) {
            pointer.x = row.left + 4 * density + (i % row.columns + 0.5f) * row.cell
            pointer.y = row.bottom - (i / row.columns + 0.5f) * row.rowHeight
            assertTrue(popups.follow(pointer))
            assertEquals(items[i], i, row.selected)
        }
    }

    @Test fun contextStopsAtPunctuationAndKeepsOnlyTwoSyllables() {
        assertEquals("chào bạn", previousWordsIn("tôi chào bạn "))
        assertEquals("bạn", previousWordsIn("xin chào, bạn "))
        assertNull(previousWordsIn("xin chào. "))
        assertNull(previousWordsIn(""))
    }

    @Test fun vietnameseLearningHasItsOwnBackupSection() {
        lm.learn("từriêng", "xin chào")
        val data = StringWriter().also(lm::writeUserData).toString()
        val backup = Backup(mapOf(Prefs.LANGUAGE to "vietnamese"), "", mapOf(Language.VIETNAMESE to data), emptyList(), emptyList())
        assertTrue(backup.write().contains("[words vi]"))
        assertEquals(data.trim(), Backup.read(backup.write())!!.words[Language.VIETNAMESE]!!.trim())
        Prefs.setLanguage(kb.app, Language.ENGLISH)
        waitFor { kb.engine.language == Language.ENGLISH && kb.engine.decoder != null }
        assertFalse(kb.engine.decoder!!.languageModel.knows("từriêng"))
    }

    @Test fun privateFieldsDoNotLearn() {
        val before = StringWriter().also(lm::writeUserData).toString()
        val password = kb.field(PASSWORD)
        kb.keys("tieng ")
        assertEquals("tieng ", password.toString())
        assertEquals(before, StringWriter().also(lm::writeUserData).toString())
        kb.field(TEXT, options = INCOGNITO)
        kb.keys("xin chao ")
        assertEquals(before, StringWriter().also(lm::writeUserData).toString())
    }
}
