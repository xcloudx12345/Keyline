package com.keyline.ime

import android.net.Uri
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OcrInputTest {
    private class Driver : OcrInput.Driver {
        val callbacks = mutableListOf<(Result<String>) -> Unit>()
        val images = mutableListOf<Uri>()
        var cancels = 0
        var closes = 0
        override fun read(uri: Uri, result: (Result<String>) -> Unit) { images += uri; callbacks += result }
        override fun cancel() { cancels++ }
        override fun close() { closes++ }
    }

    @Test fun changingImageRejectsAnOlderRecognitionResult() {
        val driver = Driver()
        val changes = mutableListOf<Pair<OcrInput.State, String>>()
        val input = OcrInput(driver) { state, text -> changes += state to text }
        input.read(Uri.parse("content://photos/first"))
        input.read(Uri.parse("content://photos/second"))
        driver.callbacks[0](Result.success("cũ"))
        assertEquals(OcrInput.State.READING, input.state)
        driver.callbacks[1](Result.success("  Tiếng Việt\r\nXin chào\u0000  "))
        assertEquals(OcrInput.State.REVIEW, input.state)
        assertEquals("Tiếng Việt\nXin chào", input.text)
        assertEquals(OcrInput.State.REVIEW to "Tiếng Việt\nXin chào", changes.last())
    }

    @Test fun manualCorrectionWinsOverAnInFlightRecognition() {
        val driver = Driver()
        val input = OcrInput(driver) { _, _ -> }
        input.read(Uri.parse("content://photos/one"))
        input.manual("chỉnh dấu bằng tay")
        driver.callbacks.single()(Result.success("kết quả muộn"))
        assertEquals("chỉnh dấu bằng tay", input.text)
        assertEquals(OcrInput.State.REVIEW, input.state)
    }

    @Test fun cancelAndCloseRejectLateCallbacksAndReleaseTheDriverOnce() {
        val driver = Driver()
        var renders = 0
        val input = OcrInput(driver) { _, _ -> renders++ }
        input.manual("giữ lại")
        input.read(Uri.parse("content://photos/one"))
        input.cancel()
        driver.callbacks[0](Result.failure(IllegalStateException()))
        assertEquals("giữ lại", input.text)
        assertEquals(OcrInput.State.REVIEW, input.state)
        input.read(Uri.parse("content://photos/two"))
        input.close()
        input.close()
        val atClose = renders
        driver.callbacks[1](Result.success("không hiện"))
        input.manual("không sửa")
        input.read(Uri.parse("content://photos/three"))
        assertEquals(atClose, renders)
        assertEquals(1, driver.closes)
        assertEquals(2, driver.images.size)
    }

    @Test fun failureKeepsTheDraftAndNoTextIsAnExplicitState() {
        val driver = Driver()
        val input = OcrInput(driver) { _, _ -> }
        input.manual("bản nháp trước")
        input.read(Uri.parse("content://photos/broken"))
        driver.callbacks[0](Result.failure(SecurityException()))
        assertEquals(OcrInput.State.ERROR, input.state)
        assertEquals("bản nháp trước", input.text)
        input.read(Uri.parse("content://photos/empty"))
        driver.callbacks[1](Result.success(" \n \t"))
        assertEquals(OcrInput.State.EMPTY, input.state)
        assertEquals("", input.text)
    }

    @Test fun resultsAreBoundedWithoutCuttingASupplementaryCharacter() {
        val driver = Driver()
        val input = OcrInput(driver) { _, _ -> }
        input.read(Uri.parse("content://photos/large"))
        driver.callbacks[0](Result.success("a".repeat(16_383) + "😀tail"))
        assertEquals(16_383, input.text.length)
        assertFalse(input.text.last().isSurrogate())
    }
}
