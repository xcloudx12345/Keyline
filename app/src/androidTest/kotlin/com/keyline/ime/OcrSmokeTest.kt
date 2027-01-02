package com.keyline.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the packaged native engine and Vietnamese data, without a server or fake recognizer. */
@RunWith(AndroidJUnit4::class)
class OcrSmokeTest {
    @Test fun packagedEngineReadsVietnameseTextThroughTheContentUriDecoder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1800, 480, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 100f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            drawText("Xin chào Việt Nam", 80f, 160f, paint)
            drawText("Một hai ba bốn năm", 80f, 330f, paint)
        }
        val directory = File(context.cacheDir, "ocr-capture").apply { mkdirs() }
        val image = File(directory, "smoke.png")
        image.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val done = CountDownLatch(1)
        val recognized = AtomicReference<String>()
        val error = AtomicReference<String>()
        val engine = OcrEngine(context)
        val started = System.nanoTime()
        try {
            engine.read(FileProvider.getUriForFile(context, "${context.packageName}.ocr-images", image)) { result ->
                result.onSuccess { recognized.set(it) }.onFailure { error.set(it.toString()) }
                done.countDown()
            }
            assertTrue("Native recognition did not finish", done.await(60, TimeUnit.SECONDS))
            assertNull(error.get(), error.get())
            val text = recognized.get().orEmpty()
            val evidence = "model_sha256=${OcrEngine.MODEL_SHA256}\nrecognition_ms=${(System.nanoTime() - started) / 1e6}\n$text\n"
            File(context.cacheDir, "ocr-smoke.txt").writeText(evidence)
            assertTrue(evidence, text.contains("Xin chào Việt Nam"))
            assertTrue(evidence, text.contains("Một hai ba bốn năm"))
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { engine.close() }
            image.delete()
        }
    }
}
