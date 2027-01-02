package com.keyline.ime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** One microphone session at a time. Every callback belongs to its original draft token. */
internal class VoiceInput(
    private val draft: VoiceDraft,
    private val driver: Driver,
    private val permission: () -> Boolean,
    private val changed: (State) -> Unit,
) {
    enum class State { READY, LISTENING, PROCESSING, STOPPED, PERMISSION, UNAVAILABLE, NETWORK, NO_MATCH, BUSY, ERROR }

    interface Driver {
        fun available(): Boolean
        fun start(language: String, result: (String, Boolean) -> Unit, state: (State) -> Unit)
        fun finish()
        fun close()
    }

    private val handler = Handler(Looper.getMainLooper())
    private var active: Long? = null
    private var closed = false
    private val timeout = Runnable { stop() }

    fun start(language: String) {
        if (closed) return
        stop(notify = false)
        if (!permission()) { changed(State.PERMISSION); return }
        if (!driver.available()) { changed(State.UNAVAILABLE); return }
        val token = draft.begin()
        active = token
        changed(State.LISTENING)
        try {
            driver.start(language, { text, final ->
                if (!closed && active == token) {
                    if (final) {
                        draft.finish(token, text)
                        active = null
                        handler.removeCallbacks(timeout)
                        driver.close()
                        changed(State.READY)
                    } else if (draft.partial(token, text)) changed(State.LISTENING)
                }
            }, { state ->
                if (!closed && active == token) {
                    if (state == State.PROCESSING) {
                        handler.removeCallbacks(timeout)
                        handler.postDelayed(timeout, 5_000)
                    }
                    if (state !in setOf(State.LISTENING, State.PROCESSING)) stop(notify = false)
                    changed(state)
                }
            })
        } catch (_: SecurityException) {
            stop(notify = false)
            changed(State.PERMISSION)
        } catch (_: RuntimeException) {
            stop(notify = false)
            changed(State.ERROR)
        }
    }

    /** Let Android return a final result, with a bound if the recognition service stalls. */
    fun finish() {
        if (active == null || closed) return
        changed(State.PROCESSING)
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 5_000)
        try { driver.finish() } catch (_: RuntimeException) { stop() }
    }

    fun manual(text: String) {
        stop(notify = false)
        draft.manual(text)
        changed(State.READY)
    }

    fun cancel() {
        draft.cancel()
        stop(notify = false)
        changed(State.READY)
    }

    fun stop(notify: Boolean = true) {
        active = null
        handler.removeCallbacks(timeout)
        draft.stop()
        driver.close()
        if (notify && !closed) changed(State.STOPPED)
    }

    fun close() { closed = true; stop(notify = false) }

    companion object {
        fun android(context: Context, draft: VoiceDraft, changed: (State) -> Unit) = VoiceInput(
            draft, AndroidDriver(context),
            { context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED }, changed,
        )
    }

    /** Uses the device's configured speech service; it may send audio to its online provider. */
    private class AndroidDriver(private val context: Context) : Driver {
        private var recognizer: SpeechRecognizer? = null
        override fun available() = SpeechRecognizer.isRecognitionAvailable(context)

        override fun start(language: String, result: (String, Boolean) -> Unit, state: (State) -> Unit) {
            check(Looper.myLooper() == Looper.getMainLooper())
            close()
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                throw SecurityException("Microphone permission is required")
            }
            val speech = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = speech
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = state(State.LISTENING)
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = state(State.PROCESSING)
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onPartialResults(partialResults: Bundle?) {
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { result(it, false) }
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (text == null) state(State.NO_MATCH) else result(text, true)
                }
                override fun onError(error: Int) = state(when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> State.PERMISSION
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> State.NETWORK
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> State.NO_MATCH
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> State.BUSY
                    else -> State.ERROR
                })
            })
            speech.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        }

        override fun finish() { recognizer?.stopListening() }
        override fun close() {
            val old = recognizer
            recognizer = null
            if (old != null) try { old.cancel() } finally { old.destroy() }
        }
    }
}
