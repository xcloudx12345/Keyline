package com.keyline.ime

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import android.os.Looper
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class VoiceInputTest {
    private class Driver : VoiceInput.Driver {
        var available = true
        var starts = 0
        var closes = 0
        var finishes = 0
        var language = ""
        val results = mutableListOf<(String, Boolean) -> Unit>()
        val states = mutableListOf<(VoiceInput.State) -> Unit>()
        override fun available() = available
        override fun start(language: String, result: (String, Boolean) -> Unit, state: (VoiceInput.State) -> Unit) {
            starts++; this.language = language; results += result; states += state
        }
        override fun finish() { finishes++ }
        override fun close() { closes++ }
    }

    @Test fun permissionAndAvailabilityAreCheckedBeforeRecording() {
        val driver = Driver()
        val states = mutableListOf<VoiceInput.State>()
        var granted = false
        val voice = VoiceInput(VoiceDraft(), driver, { granted }) { states.add(it) }
        voice.start("vi-VN")
        assertEquals(VoiceInput.State.PERMISSION, states.last())
        assertEquals(0, driver.starts)
        granted = true; driver.available = false
        voice.start("vi-VN")
        assertEquals(VoiceInput.State.UNAVAILABLE, states.last())
        assertEquals(0, driver.starts)
    }

    @Test fun finalResultReplacesPartialAndStopWaitsForFinal() {
        val draft = VoiceDraft()
        val driver = Driver()
        val states = mutableListOf<VoiceInput.State>()
        val voice = VoiceInput(draft, driver, { true }) { states.add(it) }
        voice.start("vi-VN")
        assertEquals("vi-VN", driver.language)
        driver.results[0]("xin chào", false)
        voice.finish()
        assertEquals(1, driver.finishes)
        assertEquals(VoiceInput.State.PROCESSING, states.last())
        driver.results[0]("xin chào bạn dấu chấm", true)
        assertEquals("xin chào bạn.", draft.getText())
        assertEquals(VoiceInput.State.READY, states.last())
    }

    @Test fun oldPartialFinalAndErrorsCannotChangeNewRecording() {
        val draft = VoiceDraft()
        val driver = Driver()
        val states = mutableListOf<VoiceInput.State>()
        val voice = VoiceInput(draft, driver, { true }) { states.add(it) }
        voice.start("en-US")
        voice.cancel()
        voice.start("vi-VN")
        driver.results[0]("stale", false)
        driver.states[0](VoiceInput.State.ERROR)
        driver.results[0]("stale", true)
        driver.results[1]("đúng rồi", true)
        assertEquals("đúng rồi", draft.getText())
        assertFalse(VoiceInput.State.ERROR in states)
    }

    @Test fun manualEditAndCloseInvalidateAllInFlightCallbacks() {
        val draft = VoiceDraft()
        val driver = Driver()
        val states = mutableListOf<VoiceInput.State>()
        val voice = VoiceInput(draft, driver, { true }) { states.add(it) }
        voice.start("vi-VN")
        driver.results[0]("ban đầu", false)
        voice.manual("tôi đã sửa")
        driver.results[0]("sai rồi", true)
        assertEquals("tôi đã sửa", draft.getText())
        voice.start("vi-VN")
        voice.close()
        val count = states.size
        driver.results[1]("sai tiếp", true)
        driver.states[1](VoiceInput.State.ERROR)
        voice.start("vi-VN")
        assertEquals(2, driver.starts)
        assertEquals(count, states.size)
        assertEquals("tôi đã sửa", draft.getText())
    }

    @Test fun engineErrorKeepsPartialAndReleasesRecorder() {
        val draft = VoiceDraft()
        val driver = Driver()
        val voice = VoiceInput(draft, driver, { true }) {}
        voice.start("vi-VN")
        driver.results[0]("bản nháp", false)
        val closes = driver.closes
        driver.states[0](VoiceInput.State.NETWORK)
        driver.results[0]("muộn", true)
        assertTrue(driver.closes > closes)
        assertEquals("bản nháp", draft.getText())
    }

    @Test fun naturalEndOfSpeechCannotHoldMicrophoneOrAcceptResultsIndefinitely() {
        val draft = VoiceDraft()
        val driver = Driver()
        val voice = VoiceInput(draft, driver, { true }) {}
        voice.start("vi-VN")
        driver.results[0]("bản nháp", false)
        driver.states[0](VoiceInput.State.PROCESSING)
        val closes = driver.closes
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
        driver.results[0]("kết quả quá muộn", true)
        assertTrue(driver.closes > closes)
        assertEquals("bản nháp", draft.getText())
    }
}
