package com.keyline.ime

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OcrEntryTest {
    private fun scan(kb: RunningKeyboard) {
        // Resolve the new action at runtime so this regression can run before
        // the action exists, alongside the existing IME suite.
        kb.service.javaClass.getMethod("onScan").invoke(kb.service)
    }

    @Test fun scanOpensAPreviewWithoutChangingOrSubmittingTheTerminalField() {
        val kb = RunningKeyboard()
        val field = kb.field(pkg = "com.zerotoship.z2term")
        kb.service.onPaste("giữ nguyên")
        scan(kb)
        assertEquals("com.keyline.ime.OcrActivity", shadowOf(kb.service).nextStartedActivity.component!!.className)
        assertEquals("giữ nguyên", field.toString())
        assertTrue(field.actions.isEmpty())
    }

    @Test fun privateFieldsDoNotLaunchAnImageCaptureFlow() {
        val kb = RunningKeyboard()
        kb.field(RunningKeyboard.PASSWORD)
        scan(kb)
        assertNull(shadowOf(kb.service).nextStartedActivity)
        kb.field(options = RunningKeyboard.INCOGNITO)
        scan(kb)
        assertNull(shadowOf(kb.service).nextStartedActivity)
    }
}
