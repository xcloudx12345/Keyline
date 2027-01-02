package com.keyline.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

/** No network or shared storage scanning. One bounded, selected image at a time. */
internal class OcrEngine(context: Context) : OcrInput.Driver {
    private val app = context.applicationContext
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var task: Future<*>? = null
    private var canceled = AtomicBoolean(false)
    private var active: TessBaseAPI? = null
    private var closed = false

    override fun read(uri: Uri, result: (Result<String>) -> Unit) {
        if (closed) return
        cancel()
        val stopped = AtomicBoolean(false).also { canceled = it }
        task = worker.submit {
            val answer: Result<String> = try {
                val data = provision(app)
                check(!stopped.get())
                val bitmap = image(app, uri)
                try {
                    val api = TessBaseAPI()
                    try {
                        check(api.init(data.absolutePath, "vie", TessBaseAPI.OEM_LSTM_ONLY))
                        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
                        api.setImage(bitmap)
                        synchronized(lock) {
                            check(!stopped.get())
                            active = api
                        }
                        // This recognition path supports stop(); getUTF8Text alone does not.
                        api.getHOCRText(0)
                        check(!stopped.get())
                        Result.success(api.getUTF8Text().orEmpty())
                    } finally {
                        synchronized(lock) {
                            if (active === api) active = null
                            api.recycle()
                        }
                    }
                } finally { bitmap.recycle() }
            } catch (_: OutOfMemoryError) {
                Result.failure(IOException("Image exceeds memory allowance"))
            } catch (_: LinkageError) {
                Result.failure(IOException("OCR engine unavailable on this device"))
            } catch (e: Exception) {
                Result.failure(e)
            }
            main.post { if (!closed && !stopped.get()) result(answer) }
        }
    }

    override fun cancel() {
        canceled.set(true)
        synchronized(lock) { active?.stop() }
        task?.cancel(true)
        task = null
    }

    override fun close() {
        if (closed) return
        closed = true
        cancel()
        worker.shutdownNow()
    }

    companion object {
        const val MODEL_SHA256 = "79df64caf7bcfb2a27df5042ecb6121e196eada34da774956995747636d5bfa1"
        private const val MAX_BYTES = 25L * 1024 * 1024

        /** Only a hash-checked, atomically installed open-source model is used. */
        @Synchronized internal fun provision(context: Context): File {
            val root = File(context.noBackupFilesDir, "ocr")
            val dir = File(root, "tessdata").apply { check(isDirectory || mkdirs()) }
            val model = File(dir, "vie.traineddata")
            fun digest(file: File): String {
                val hash = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { stream ->
                    val bytes = ByteArray(8192)
                    while (true) { val n = stream.read(bytes); if (n < 0) break; hash.update(bytes, 0, n) }
                }
                return hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            }
            if (model.isFile && digest(model) == MODEL_SHA256) return root
            val temp = File(dir, "vie.tmp")
            try {
                context.assets.open("ocr/vie.traineddata").use { input -> temp.outputStream().use { input.copyTo(it) } }
                check(digest(temp) == MODEL_SHA256)
                check(temp.renameTo(model))
            } finally { temp.delete() }
            return root
        }

        /** Copy under a byte cap; sample before decoding and apply all EXIF orientations. */
        internal fun image(context: Context, uri: Uri): Bitmap {
            require(uri.scheme == "content")
            val temp = File.createTempFile("ocr-input-", ".image", context.cacheDir)
            try {
                val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Image unavailable")
                stream.use { input -> temp.outputStream().use { out ->
                    val bytes = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw InterruptedException()
                        val n = input.read(bytes)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES)
                        out.write(bytes, 0, n)
                    }
                } }
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.path, options)
                require(options.outWidth > 0 && options.outHeight > 0)
                require(options.outWidth.toLong() * options.outHeight <= 100_000_000L)
                options.inSampleSize = 1
                while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 2560 ||
                    options.outWidth.toLong() * options.outHeight / options.inSampleSize / options.inSampleSize > 4_000_000L) options.inSampleSize *= 2
                options.inJustDecodeBounds = false
                options.inPreferredConfig = Bitmap.Config.ARGB_8888
                val bitmap = BitmapFactory.decodeFile(temp.path, options) ?: throw IOException("Cannot decode image")
                val orientation = runCatching { ExifInterface(temp.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
                val matrix = Matrix().apply {
                    when (orientation) {
                        2 -> setScale(-1f, 1f)
                        3 -> setRotate(180f)
                        4 -> setScale(1f, -1f)
                        5 -> { setRotate(90f); postScale(-1f, 1f) }
                        6 -> setRotate(90f)
                        7 -> { setRotate(-90f); postScale(-1f, 1f) }
                        8 -> setRotate(-90f)
                    }
                }
                return try {
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }
                } catch (error: Throwable) { bitmap.recycle(); throw error }
            } finally { temp.delete() }
        }
    }
}
