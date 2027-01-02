package com.keyline.ime

import android.content.ClipboardManager
import android.inputmethodservice.InputMethodService
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
class FeatureIntegrationTest {
    private lateinit var kb: RunningKeyboard
    @Before fun start() { kb = RunningKeyboard() }

    @Test fun clipboardRetentionFollowsTheSelectedWindowAndNeverStillKeepsPins() {
        val now = ShadowSystemClock.currentTimeMillis()
        val history = ClipHistory.get(kb.app)
        Prefs.prefs(kb.app).edit().putString("clipboard_retention", "week").apply()
        history.add("keep for a week", now)
        history.save()
        assertEquals(listOf("keep for a week"), history.items(now + 2 * 24 * ClipHistory.LIFETIME_MS).map { it.text })
        assertEquals(now + 7 * 24 * ClipHistory.LIFETIME_MS, history.nextExpiry())
        Prefs.prefs(kb.app).edit().putString("clipboard_retention", "forever").apply()
        assertNull(history.nextExpiry())
        assertEquals(1, history.items(now + 90 * 24 * ClipHistory.LIFETIME_MS).size)
        Prefs.prefs(kb.app).edit().putString("clipboard_retention", "hour").apply()
        assertTrue(history.items(now + 90 * 24 * ClipHistory.LIFETIME_MS).isEmpty())
    }

    @Test fun clipboardCapacityIsConfigurableAndDoesNotEvictPins() {
        val now = ShadowSystemClock.currentTimeMillis()
        val history = ClipHistory.get(kb.app)
        Prefs.prefs(kb.app).edit().putString("clipboard_capacity", "hundred").apply()
        history.add("pinned", now)
        history.setPinned(history.items(now).first(), true)
        repeat(105) { history.add("clip$it", now) }
        assertEquals(100, history.items(now).count { !it.pinned })
        assertEquals("pinned", history.pinned.single().text)
        Prefs.prefs(kb.app).edit().putString("clipboard_capacity", "thirty").apply()
        assertEquals(30, history.items(now).count { !it.pinned })
        assertEquals("pinned", history.pinned.single().text)
    }

    @Test fun emojiFrequentAndRecentSwitchWithoutStaleOrderingAndSurviveReload() {
        val data = EmojiData.load(kb.app)
        repeat(3) { data.use(kb.app, "😊") }
        data.use(kb.app, "🚀")
        assertEquals("🚀", data.items(kb.app, 0).first())
        Prefs.prefs(kb.app).edit().putString("emoji_order", "frequent").apply()
        assertEquals("😊", data.items(kb.app, 0).first())
        val saved = Prefs.export(kb.app)
        Prefs.prefs(kb.app).edit().putString("emoji_order", "recent").apply()
        assertEquals("🚀", data.items(kb.app, 0).first())
        Prefs.restore(kb.app, saved)
        assertEquals("😊", EmojiData.load(kb.app).items(kb.app, 0).first())
    }

    @Test fun foregroundClipboardRefreshRecoversAMissedOemCallback() {
        kb.field()
        val listener = KeylineService::class.java.getDeclaredField("clipListener")
            .apply { isAccessible = true }.get(kb.service) as ClipboardManager.OnPrimaryClipChangedListener
        kb.clipboard.removePrimaryClipChangedListener(listener)
        kb.copy("copied while callback was suppressed")
        val info = kb.service.currentInputEditorInfo
        kb.service.onStartInputView(info, false)
        assertTrue(kb.bar().toString(), "copied while callback was suppressed" in kb.bar())
        assertEquals(1, ClipHistory.get(kb.app).items(ShadowSystemClock.currentTimeMillis()).count { it.text == "copied while callback was suppressed" })
    }

    @Test fun deliberatelyAddedWordsKeepTheirExactSpellingOnSpace() {
        val lm = kb.engine.decoder!!.languageModel
        assertTrue(lm.addWord("zorblax"))
        val field = kb.field()
        kb.keys("zorblax ")
        assertEquals("zorblax ", field.toString())
    }
}
