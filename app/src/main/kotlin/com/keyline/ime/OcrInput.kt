package com.keyline.ime

import android.net.Uri

/** A replaceable image request. Old native results cannot overwrite a newer image or hand edits. */
internal class OcrInput(private val driver: Driver, private val changed: (State, String) -> Unit) {
    enum class State { READY, READING, REVIEW, EMPTY, ERROR }
    interface Driver {
        fun read(uri: Uri, result: (Result<String>) -> Unit)
        fun cancel()
        fun close()
    }

    var text = ""
        private set
    var state = State.READY
        private set
    private var generation = 0L
    private var closed = false

    fun read(uri: Uri) {
        if (closed) return
        val token = ++generation
        driver.cancel()
        publish(State.READING)
        driver.read(uri) { result ->
            if (!closed && generation == token) {
                result.fold({
                    text = clean(it)
                    publish(if (text.isBlank()) State.EMPTY else State.REVIEW)
                }, { publish(State.ERROR) })
            }
        }
    }

    fun manual(value: String) {
        if (closed) return
        generation++
        driver.cancel()
        text = limit(value)
        publish(if (text.isBlank()) State.READY else State.REVIEW)
    }

    fun cancel() {
        if (closed) return
        generation++
        driver.cancel()
        publish(if (text.isBlank()) State.READY else State.REVIEW)
    }

    fun close() {
        if (closed) return
        closed = true
        generation++
        driver.close()
    }

    private fun publish(next: State) { state = next; changed(next, text) }

    companion object {
        const val MAX_TEXT = 16_384
        private fun limit(value: String): String = value.take(MAX_TEXT).let {
            if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it
        }
        private fun clean(value: String) = limit(value.replace("\r\n", "\n").replace('\r', '\n')
            .filter { it == '\n' || it == '\t' || !it.isISOControl() }.trim())
    }
}
