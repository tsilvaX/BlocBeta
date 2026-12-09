package com.example.blocbeta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.Executors

class ClimbCameraProvider : FileProvider()

/** Private JPEG copies keep saved photos independent of gallery permissions. */
object ClimbPhotos {
    private const val MAX_EDGE = 1440
    private const val PREVIEW_EDGE = 768
    private val imageName = Regex("[0-9a-f-]{36}\\.jpg")
    private val captures = "climb-camera"
    private val previews = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val previewRequests = WeakHashMap<ImageView, Any>()

    fun isPhotoName(name: String): Boolean = imageName.matches(name)

    private fun photo(context: Context, name: String): File {
        require(isPhotoName(name))
        return File(File(context.filesDir, "climb-photos"), name)
    }

    fun exists(context: Context, name: String): Boolean =
        isPhotoName(name) && photo(context, name).isFile

    fun delete(context: Context, name: String?) {
        if (name != null && isPhotoName(name)) photo(context, name).delete()
    }

    private fun cameraFile(context: Context, name: String): File {
        require(isPhotoName(name))
        return File(File(context.cacheDir, captures), name)
    }

    fun newCapture(context: Context): String {
        val name = "${UUID.randomUUID()}.jpg"
        val file = cameraFile(context, name)
        if ((!file.parentFile!!.isDirectory && !file.parentFile!!.mkdirs()) ||
            !file.createNewFile()
        ) throw IOException("Could not prepare a camera file.")
        return name
    }

    fun captureUri(context: Context, name: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.climb-camera", cameraFile(context, name))

    fun discardCapture(context: Context, name: String) {
        if (isPhotoName(name)) cameraFile(context, name).delete()
    }

    /** Read only a sampled bitmap, orient it, and write a fresh JPEG without source metadata. */
    fun importPhoto(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not a readable image.")

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample(bounds.outWidth, bounds.outHeight, MAX_EDGE)
        }
        val original = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IOException("Could not open the photo.")

        var image = original
        var output: File? = null
        try {
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                2 -> matrix.setScale(-1f, 1f)
                3 -> matrix.setRotate(180f)
                4 -> matrix.setScale(1f, -1f)
                5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
                6 -> matrix.setRotate(90f)
                7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
                8 -> matrix.setRotate(-90f)
            }
            val scale = minOf(1f, MAX_EDGE.toFloat() / maxOf(original.width, original.height))
            matrix.postScale(scale, scale)
            if (!matrix.isIdentity) {
                image = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
            }

            val file = photo(context, "${UUID.randomUUID()}.jpg")
            output = file
            if (!file.parentFile!!.isDirectory && !file.parentFile!!.mkdirs()) {
                throw IOException("Could not prepare photo storage.")
            }
            file.outputStream().use {
                if (!image.compress(Bitmap.CompressFormat.JPEG, 86, it)) {
                    throw IOException("Could not save the photo.")
                }
            }
            return file.name
        } catch (error: Exception) {
            output?.delete()
            throw error
        } finally {
            if (image !== original) image.recycle()
            original.recycle()
        }
    }

    /** Must be called on the main thread. A reused view cannot receive an older request. */
    fun loadPreview(
        context: Context, photoName: String?, imageView: ImageView, maxEdge: Int = PREVIEW_EDGE
    ) {
        val app = context.applicationContext
        val previewLimit = maxEdge.coerceIn(64, PREVIEW_EDGE)
        val request = Any()
        previewRequests[imageView] = request
        imageView.setImageDrawable(null)
        if (photoName == null || !isPhotoName(photoName)) return
        val image = java.lang.ref.WeakReference(imageView)
        previews.execute {
            val bitmap = runCatching {
                val file = photo(app, photoName)
                val path = file.absolutePath
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                    inSampleSize = sample(bounds.outWidth, bounds.outHeight, previewLimit)
                }) ?: return@runCatching null
                val scale = minOf(1f, previewLimit.toFloat() / maxOf(decoded.width, decoded.height))
                if (scale == 1f) decoded
                else Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            }.getOrNull()
            main.post {
                val target = image.get()
                if (target != null && previewRequests[target] === request) target.setImageBitmap(bitmap)
                else bitmap?.recycle()
            }
        }
    }

    internal fun sample(width: Int, height: Int, limit: Int): Int {
        var size = 1
        val longest = maxOf(width, height)
        // Keep the decode below twice the target edge, then scale precisely.
        while (longest / size >= limit * 2) size *= 2
        return size
    }
}
