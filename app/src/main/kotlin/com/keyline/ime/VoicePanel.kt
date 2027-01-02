package com.keyline.ime

import android.content.Context
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.keyline.R
import com.keyline.engine.VietnameseMode

/** Opening this preview never starts the microphone or writes to the editor. */
internal class VoicePanel(
    context: Context, language: Language,
    private val requestPermission: () -> Unit,
    private val insert: (String) -> Boolean,
    private val dismiss: () -> Unit,
) : LinearLayout(context) {
    private val draft = VoiceDraft()
    private var updating = false
    private var state = VoiceInput.State.READY
    private val status = TextView(context)
    internal val preview = EditText(context).apply {
        tag = "voice_preview"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        setHint(R.string.voice_preview)
        minLines = 2
        maxLines = 4
        filters = arrayOf(InputFilter.LengthFilter(16_384))
        showSoftInputOnFocus = false
    }
    private val languagePicker = Spinner(context)
    private val listen = Button(context)
    private val apply = Button(context)
    private val edit = Button(context)
    private var editing = false
    internal val editKeys = KeylineView(context).apply {
        this.language = language
        setBase(Base.FULL)
        incognito = true
        glideEnabled = false
        visibility = View.GONE
    }
    private val voice = VoiceInput.android(context, draft, ::render)

    init {
        orientation = VERTICAL
        val pad = (12 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
        val colors = SetupColors.of(KeylineColors.of(context))
        setBackgroundColor(colors.bg)
        status.setTextColor(colors.text)
        preview.setTextColor(colors.text)
        preview.setHintTextColor(colors.dim)
        addView(TextView(context).apply {
            setText(R.string.keyboard_voice)
            setTextColor(colors.text)
            textSize = 18f
        })
        addView(TextView(context).apply { setText(R.string.voice_provider_note); setTextColor(colors.dim) })
        languagePicker.adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, listOf("Tiếng Việt", "English", "Español"))
        languagePicker.setSelection(when (language) { Language.VIETNAMESE -> 0; Language.ENGLISH -> 1; Language.SPANISH -> 2 })
        addView(languagePicker)
        addView(status)
        addView(preview)
        preview.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!updating) voice.manual(s.toString())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER
            listen.tag = "voice_listen"
            listen.setOnClickListener {
                when (state) {
                    VoiceInput.State.LISTENING -> voice.finish()
                    VoiceInput.State.PROCESSING -> voice.stop()
                    VoiceInput.State.PERMISSION -> requestPermission()
                    else -> voice.start(listOf("vi-VN", "en-US", "es-ES")[languagePicker.selectedItemPosition])
                }
            }
            addView(listen, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(Button(context).apply {
                setText(R.string.voice_discard_session)
                setOnClickListener { voice.cancel() }
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        })
        addView(LinearLayout(context).apply {
            apply.tag = "voice_insert"
            apply.setText(R.string.voice_insert)
            apply.setOnClickListener {
                voice.stop(notify = false)
                if (insert(preview.text.toString())) dismiss()
                else status.setText(R.string.voice_editor_changed)
            }
            addView(apply, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(Button(context).apply {
                setText(R.string.back)
                setOnClickListener { dismiss() }
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        })
        edit.tag = "voice_edit"
        edit.setText(R.string.voice_edit)
        edit.setOnClickListener { setEditing(!editing) }
        addView(edit)
        editKeys.listener = DraftKeyboard(preview, editKeys,
            if (language == Language.VIETNAMESE) Prefs.vietnameseInput(context) else VietnameseMode.PREDICT,
        ) { setEditing(false) }
        addView(editKeys)
        render(VoiceInput.State.READY)
    }

    private fun render(next: VoiceInput.State) {
        state = next
        updating = true
        if (preview.text.toString() != draft.getText()) { preview.setText(draft.getText()); preview.setSelection(preview.length()) }
        updating = false
        status.setText(when (next) {
            VoiceInput.State.LISTENING -> R.string.voice_listening
            VoiceInput.State.PROCESSING -> R.string.voice_processing
            VoiceInput.State.PERMISSION -> R.string.voice_permission
            VoiceInput.State.UNAVAILABLE -> R.string.voice_unavailable
            VoiceInput.State.NETWORK -> R.string.voice_network
            VoiceInput.State.NO_MATCH -> R.string.voice_no_match
            VoiceInput.State.BUSY -> R.string.voice_busy
            VoiceInput.State.ERROR -> R.string.voice_error
            else -> R.string.voice_ready
        })
        listen.setText(when (next) {
            VoiceInput.State.LISTENING, VoiceInput.State.PROCESSING -> R.string.voice_stop
            VoiceInput.State.PERMISSION -> R.string.voice_grant_permission
            else -> R.string.voice_start
        })
        apply.isEnabled = preview.length() > 0
        languagePicker.isEnabled = next !in setOf(VoiceInput.State.LISTENING, VoiceInput.State.PROCESSING)
    }

    private fun setEditing(on: Boolean) {
        voice.stop(notify = false)
        editing = on
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.visibility = when (child) {
                edit, preview -> View.VISIBLE
                editKeys -> if (on) View.VISIBLE else View.GONE
                else -> if (on) View.GONE else View.VISIBLE
            }
        }
        edit.setText(if (on) R.string.voice_edit_done else R.string.voice_edit)
        if (!on) render(VoiceInput.State.READY)
    }

    fun close() { voice.close(); editKeys.listener = null }

    fun back() { if (editing) setEditing(false) else dismiss() }
}
