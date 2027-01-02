package com.keyline.ime

/**
 * Lifecycle-safe speech text staging. Android's recognizer may deliver partial and
 * final callbacks after stop, rotation or a manual edit; a token makes those
 * callbacks harmless. This class is independent of the recognizer and editor so
 * tests can exercise the real merge and speech-edit policy.
 */
internal class VoiceDraft(initial: String = "") {
    private var value = initial
    private var generation = 0L
    private var active: Session? = null

    private data class Session(val token: Long, val base: String, var preview: String = "", var stopped: Boolean = false)

    fun getText(): String = value

    fun begin(): Long {
        val token = ++generation
        active = Session(token, value)
        return token
    }

    fun partial(token: Long, transcript: String): Boolean {
        val session = active?.takeIf { it.token == token && !it.stopped } ?: return false
        session.preview = merge(session.base, transcript, partial = true)
        value = session.preview
        return true
    }

    fun finish(token: Long, transcript: String): Boolean {
        val session = active?.takeIf { it.token == token && !it.stopped } ?: return false
        value = merge(session.base, transcript, partial = false)
        active = null
        return true
    }

    /** A manual editor change wins over every recognizer callback in flight. */
    fun manual(text: String) {
        value = text
        generation++
        active = null
    }

    /** Keep the visible partial draft, but invalidate its recognizer session. */
    fun stop() {
        active?.stopped = true
        active = null
        generation++
    }

    /** Discard the visible partial and restore the text from before the session. */
    fun cancel() {
        active?.let { value = it.base }
        active = null
        generation++
    }

    private fun merge(base: String, raw: String, partial: Boolean): String {
        val command = raw.trim()
        if (!partial && command.matches(Regex("(?i)(xóa từ cuối|delete last word|remove last word)"))) {
            return base.trimEnd().replace(Regex("\\S+\\s*$"), "").trimEnd()
        }
        if (!partial) {
            val replace = Regex("(?i)^(?:thay|replace)\\s+(.+?)\\s+(?:bằng|with)\\s+(.+)$").find(command)
            if (replace != null) {
                val old = replace.groupValues[1]
                val at = base.lastIndexOf(old, ignoreCase = true)
                return if (at >= 0) base.replaceRange(at, at + old.length, replace.groupValues[2]) else base
            }
        }
        val transcript = speechEdits(raw.take(16_384))
        if (transcript.isEmpty()) return base
        val separator = if (base.isEmpty() || base.last().isWhitespace() || transcript.startsWith('\n') ||
            transcript.first() in ",.?!:;") "" else " "
        return (base + separator + transcript).take(16_384).trimEnd()
    }

    /** Turns common voice commands into text edits before the preview is shown. */
    private fun speechEdits(raw: String): String {
        var text = raw.trim()
        if (text.isEmpty()) return ""
        text = text.replace(Regex("(?i)\\b(new line|xuống dòng)\\b"), "\n")
        text = text.replace(Regex("(?i)\\b(comma|dấu phẩy)\\b"), ",")
        text = text.replace(Regex("(?i)\\b(question mark|dấu chấm hỏi)\\b"), "?")
        text = text.replace(Regex("(?i)\\b(exclamation mark|dấu chấm than)\\b"), "!")
        text = text.replace(Regex("(?i)\\b(colon|dấu hai chấm)\\b"), ":")
        text = text.replace(Regex("(?i)\\b(full stop|period|dấu chấm)\\b"), ".")
        text = text.replace(Regex("[ \\t]+([,.?!:;])"), "$1")
        text = text.replace(Regex("([,.?!:;])(?![\n ]|$)"), "$1 ")
        return text.replace(Regex(" +"), " ").replace(Regex(" *\n *"), "\n").trim(' ')
    }
}
