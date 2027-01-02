package com.keyline.ime

import org.junit.Assert.*
import org.junit.Test

/** Real draft policy, with reflection only so the test-first commit can compile before it exists. */
class VoiceDraftTest {
    private fun draft(text: String = ""): Any {
        val type = runCatching { Class.forName("com.keyline.ime.VoiceDraft") }.getOrNull()
        assertNotNull("Voice needs a lifecycle-aware editable draft", type)
        return type!!.getConstructor(String::class.java).newInstance(text)
    }
    private fun Any.call(name: String, vararg args: Any): Any? = javaClass.methods.single {
        it.name == name && it.parameterCount == args.size
    }.invoke(this, *args)
    private fun Any.text() = call("getText") as String

    @Test fun finalReplacesPartialWithoutRepeatingWords() {
        val draft = draft("xin")
        val token = draft.call("begin")!!
        draft.call("partial", token, "chào")
        assertEquals("xin chào", draft.text())
        draft.call("partial", token, "chào bạn")
        draft.call("finish", token, "chào bạn dấu chấm")
        assertEquals("xin chào bạn.", draft.text())
        draft.call("finish", token, "chào bạn dấu chấm")
        assertEquals("xin chào bạn.", draft.text())
    }

    @Test fun manualEditsInvalidateLateRecognizerCallbacks() {
        val draft = draft()
        val token = draft.call("begin")!!
        draft.call("partial", token, "tôi đang học")
        draft.call("manual", "tôi đang làm việc")
        draft.call("finish", token, "tôi đang học tiếng anh")
        assertEquals("tôi đang làm việc", draft.text())
    }

    @Test fun cancelledSessionCannotOverwriteANewSession() {
        val draft = draft("nội dung")
        val old = draft.call("begin")!!
        draft.call("partial", old, "bỏ đi")
        draft.call("cancel")
        assertEquals("nội dung", draft.text())
        val current = draft.call("begin")!!
        draft.call("finish", old, "kết quả cũ")
        draft.call("finish", current, "mới")
        assertEquals("nội dung mới", draft.text())
    }

    @Test fun punctuationAndSpeechEditsWorkOnThePreview() {
        val draft = draft()
        draft.call("finish", draft.call("begin")!!, "xin chào dấu phẩy bạn khỏe không dấu chấm hỏi")
        assertEquals("xin chào, bạn khỏe không?", draft.text())
        draft.call("finish", draft.call("begin")!!, "xóa từ cuối")
        assertEquals("xin chào, bạn khỏe", draft.text())
        draft.call("finish", draft.call("begin")!!, "thay khỏe bằng vui")
        assertEquals("xin chào, bạn vui", draft.text())
    }

    @Test fun stoppingKeepsTheCurrentPartialButRejectsLateResults() {
        val draft = draft("đã có")
        val token = draft.call("begin")!!
        draft.call("partial", token, "bản nháp")
        draft.call("stop")
        draft.call("finish", token, "kết quả khác")
        assertEquals("đã có bản nháp", draft.text())
    }

    @Test fun punctuationCommandsDoNotLeaveSpacesBeforeMarks() {
        val draft = draft()
        draft.call("finish", draft.call("begin")!!, "hello comma world full stop")
        assertEquals("hello, world.", draft.text())
        draft.call("finish", draft.call("begin")!!, "new line next sentence question mark")
        assertEquals("hello, world.\nnext sentence?", draft.text())
    }
}
