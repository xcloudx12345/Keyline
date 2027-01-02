package com.keyline.ime

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.FileProvider
import com.keyline.R
import java.io.File

/** A private, explicit image-to-text utility. It never writes to another app's editor. */
internal class OcrActivity : Screen() {
    private lateinit var input: OcrInput
    private lateinit var preview: EditText
    private lateinit var status: TextView
    private lateinit var copy: Button
    private lateinit var stop: Button
    private var updating = false
    private var restoring = true
    private var reading: Uri? = null
    private var capture: File? = null
    private var waitingForCamera = false
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable {
        input.cancel()
        status.setText(R.string.ocr_timeout)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        input = OcrInput(OcrEngine(this), ::render)
        val captures = File(cacheDir, "ocr-capture").apply { mkdirs() }
        // Only this app's temporary capture files, never the user's image library.
        captures.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        savedInstanceState?.getString("capture")?.let { name ->
            if (name.matches(Regex("scan-[A-Za-z0-9-]+\\.jpg"))) capture = File(captures, name)
        }
        waitingForCamera = savedInstanceState?.getBoolean("camera") ?: false
        show(R.string.keyboard_scan) {
            addView(note(R.string.ocr_note), inset())
            addView(Button(context).apply {
                tag = "ocr_pick"
                setText(R.string.ocr_pick)
                setOnClickListener { chooseImage() }
            }, inset())
            addView(Button(context).apply {
                tag = "ocr_camera"
                setText(R.string.ocr_camera)
                setOnClickListener { takePhoto() }
            }, inset())
            status = label("", 14, regular) { it.dim }.apply {
                tag = "ocr_status"
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            addView(status, inset(top = 12))
            stop = Button(context).apply {
                tag = "ocr_stop"
                setText(R.string.voice_stop)
                setOnClickListener { input.cancel() }
            }
            addView(stop, inset())
            preview = EditText(context).apply {
                tag = "ocr_preview"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                filters = arrayOf(InputFilter.LengthFilter(OcrInput.MAX_TEXT))
                minLines = 5
                maxLines = 12
                setTextColor(palette.text)
                setHintTextColor(palette.dim)
                setHint(R.string.ocr_preview)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun afterTextChanged(s: Editable?) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        if (!updating) input.manual(s.toString())
                    }
                })
            }
            addView(preview, inset(top = 8))
            copy = Button(context).apply {
                tag = "ocr_copy"
                setText(R.string.ocr_copy)
                setOnClickListener {
                    val clipboard = getSystemService(ClipboardManager::class.java)
                    if (clipboard == null) status.setText(R.string.ocr_error)
                    else {
                        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.keyboard_scan), preview.text.toString()))
                        status.setText(R.string.ocr_copied)
                    }
                }
            }
            addView(copy, inset())
            addView(Button(context).apply { setText(R.string.back); setOnClickListener { finish() } }, inset())
        }
        input.manual(savedInstanceState?.getString("draft").orEmpty())
        savedInstanceState?.getString("reading")?.let { raw ->
            Uri.parse(raw).takeIf { it.scheme == "content" }?.let(::recognize)
        }
        restoring = false
        if (reading == null && !waitingForCamera) clearCapture()
    }

    @Suppress("DEPRECATION")
    private fun chooseImage() {
        input.cancel()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivityForResult(intent, PICK) }
        catch (_: ActivityNotFoundException) { status.setText(R.string.ocr_picker_missing) }
    }

    @Suppress("DEPRECATION")
    private fun takePhoto() {
        input.cancel()
        clearCapture()
        try {
            val file = File.createTempFile("scan-", ".jpg", File(cacheDir, "ocr-capture"))
            capture = file
            val uri = captureUri(file)
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            waitingForCamera = true
            startActivityForResult(intent, CAMERA)
        } catch (_: ActivityNotFoundException) {
            waitingForCamera = false
            clearCapture()
            status.setText(R.string.ocr_camera_missing)
        } catch (_: Exception) {
            waitingForCamera = false
            clearCapture()
            status.setText(R.string.ocr_error)
        }
    }

    @Deprecated("Activity result boundary for the platform image picker and camera")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == CAMERA) waitingForCamera = false
        if (resultCode != Activity.RESULT_OK) { if (requestCode == CAMERA) clearCapture(); return }
        when (requestCode) {
            PICK -> data?.data?.takeIf { it.scheme == "content" }?.let(::recognize)
            CAMERA -> capture?.takeIf { it.isFile && it.length() > 0 }?.let { recognize(captureUri(it)) }
                ?: run { clearCapture(); status.setText(R.string.ocr_error) }
        }
    }

    private fun recognize(uri: Uri) {
        reading = uri
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 60_000)
        input.read(uri)
    }

    private fun render(state: OcrInput.State, text: String) {
        updating = true
        if (preview.text.toString() != text) { preview.setText(text); preview.setSelection(preview.length()) }
        updating = false
        if (state != OcrInput.State.READING) { reading = null; handler.removeCallbacks(timeout); if (!restoring && !waitingForCamera) clearCapture() }
        status.setText(when (state) {
            OcrInput.State.READY -> R.string.ocr_ready
            OcrInput.State.READING -> R.string.ocr_reading
            OcrInput.State.REVIEW -> R.string.ocr_review
            OcrInput.State.EMPTY -> R.string.ocr_empty
            OcrInput.State.ERROR -> R.string.ocr_error
        })
        stop.visibility = if (state == OcrInput.State.READING) View.VISIBLE else View.GONE
        copy.isEnabled = state != OcrInput.State.READING && text.isNotBlank()
    }

    private fun captureUri(file: File) = FileProvider.getUriForFile(this, "$packageName.ocr-images", file)

    private fun clearCapture() {
        capture?.let { file ->
            runCatching { revokeUriPermission(captureUri(file), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            file.delete()
        }
        capture = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("draft", preview.text.toString())
        outState.putString("reading", reading?.toString())
        outState.putString("capture", capture?.name)
        outState.putBoolean("camera", waitingForCamera)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        input.close()
        if (!isChangingConfigurations && !waitingForCamera) clearCapture()
        super.onDestroy()
    }

    private companion object { const val PICK = 21; const val CAMERA = 22 }
}
