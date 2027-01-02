package com.keyline.ime

import android.view.MotionEvent
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KeyboardBalanceHideTest {
    private lateinit var kb: RunningKeyboard
    @Before fun start() { kb = RunningKeyboard() }

    private fun keys(): KeyLayout = KeylineView::class.java.getDeclaredField("layout")
        .apply { isAccessible = true }.get(kb.view) as KeyLayout

    @Test fun fullSpaceAndItsHitTargetStayCenteredWithOrWithoutComma() {
        for (width in listOf(840, 1176, 1800)) for (hideComma in listOf(false, true)) {
            Prefs.setHideComma(kb.app, hideComma)
            kb.field()
            kb.layOut(width)
            val layout = keys()
            val space = layout.keys.single { it.action == Action.SPACE }
            assertEquals("width=$width hideComma=$hideComma", width / 2f, space.rect.centerX(), 1f)
            assertSame(space, layout.at(width / 2f, space.rect.centerY()))
            assertTrue(space.rect.width() > width * 0.3f)
        }
    }

    @Test fun fullHasASeparateHideKeyButStripLayoutsUseAGesture() {
        kb.field()
        kb.layOut()
        assertEquals(1, keys().keys.count { it.action?.name == "HIDE" })
        for (compact in listOf(false, true)) {
            Prefs.setCompact(kb.app, compact)
            kb.field(full = false)
            kb.layOut()
            assertFalse(keys().keys.any { it.action?.name == "HIDE" })
        }
    }

    @Test fun swipingDownOnTheSuggestionBarHidesBothStripLayoutsWithoutTyping() {
        var hides = 0
        kb.view.listener = Proxy.newProxyInstance(KeylineView.Listener::class.java.classLoader,
            arrayOf(KeylineView.Listener::class.java)) { _, method, args ->
            if (method.name == "onHide") { hides++; null }
            else method.invoke(kb.service, *(args ?: emptyArray()))
        } as KeylineView.Listener
        for (compact in listOf(false, true)) {
            Prefs.setCompact(kb.app, compact)
            val field = kb.field(full = false)
            kb.keys("hello")
            kb.layOut()
            val bar = KeylineView::class.java.getDeclaredField("suggestions")
                .apply { isAccessible = true }.get(kb.view) as SuggestionBar
            val sizes = Look(kb.app).sizes
            val x = bar.area.centerX()
            val y = sizes.band + bar.area.centerY()
            kb.touch(MotionEvent.ACTION_DOWN, x, y)
            kb.touch(MotionEvent.ACTION_MOVE, x, y + sizes.swipe * 2)
            kb.touch(MotionEvent.ACTION_UP, x, y + sizes.swipe * 2)
            assertEquals("hello", field.toString())
        }
        assertEquals(2, hides)
    }
}
