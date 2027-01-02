package com.keyline.ime

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import android.widget.Button
import android.widget.EditText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OcrActivityTest {
    private fun <T : View> OcrActivity.item(tag: String): T = window.decorView.findViewWithTag(tag)

    @Test fun choosingAnImageIsExplicitAndLimitedToAnOpenableImage() {
        val controller = Robolectric.buildActivity(OcrActivity::class.java).setup()
        val activity = controller.get()
        assertNull(shadowOf(activity).nextStartedActivity)
        assertFalse(activity.item<Button>("ocr_copy").isEnabled)
        activity.item<Button>("ocr_pick").performClick()
        val request = shadowOf(activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.action)
        assertEquals("image/*", request.type)
        assertTrue(Intent.CATEGORY_OPENABLE in request.categories)
        controller.pause().stop().destroy()
    }

    @Test fun onlyTheCopyButtonPublishesTheEditedDraftAndRotationKeepsIt() {
        val controller = Robolectric.buildActivity(OcrActivity::class.java).setup()
        var activity = controller.get()
        val clipboard = activity.getSystemService(ClipboardManager::class.java)!!
        clipboard.clearPrimaryClip()
        activity.item<EditText>("ocr_preview").setText("Tiếng Việt đã chỉnh")
        assertFalse(clipboard.hasPrimaryClip())
        controller.recreate()
        activity = controller.get()
        assertEquals("Tiếng Việt đã chỉnh", activity.item<EditText>("ocr_preview").text.toString())
        assertTrue(activity.item<Button>("ocr_copy").isEnabled)
        activity.item<Button>("ocr_copy").performClick()
        assertEquals("Tiếng Việt đã chỉnh", clipboard.primaryClip!!.getItemAt(0).text.toString())
        controller.pause().stop().destroy()
    }

    @Suppress("DEPRECATION")
    @Test fun cameraGetsOnlyATemporaryContentUriAndCancellationRemovesIt() {
        val controller = Robolectric.buildActivity(OcrActivity::class.java).setup()
        val activity = controller.get()
        activity.item<Button>("ocr_camera").performClick()
        val request = shadowOf(activity).nextStartedActivityForResult.intent
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, request.action)
        val uri = request.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT)!!
        assertEquals("content", uri.scheme)
        assertEquals("com.keyline.ocr-images", uri.authority)
        assertEquals(uri, request.clipData!!.getItemAt(0).uri)
        assertTrue(request.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
        val directory = java.io.File(activity.cacheDir, "ocr-capture")
        assertEquals(1, directory.listFiles()!!.size)
        shadowOf(activity).receiveResult(request, android.app.Activity.RESULT_CANCELED, null)
        assertTrue(directory.listFiles()!!.isEmpty())
        controller.pause().stop().destroy()
    }
}
