package ua.kpi.attachments

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

class ProcessedImage(val bytes: ByteArray, val mimeType: String, val extension: String)

fun interface ImageProcessor {
    fun process(bytes: ByteArray): ProcessedImage?
}

object NoImageProcessing : ImageProcessor {
    override fun process(bytes: ByteArray): ProcessedImage = ProcessedImage(bytes, "image/jpeg", "jpg")
}

object PhotoProcessor : ImageProcessor {
    const val MAX_SIDE = 1600
    private const val QUALITY = 85

    override fun process(bytes: ByteArray): ProcessedImage? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE, MAX_SIDE)
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val target = ImageSizing.fitWithin(decoded.width, decoded.height, MAX_SIDE)
        val rotation = ImageSizing.rotationFor(orientationOf(bytes))
        val matrix = Matrix()
        if (target.first != decoded.width) {
            matrix.postScale(target.first.toFloat() / decoded.width, target.second.toFloat() / decoded.height)
        }
        if (rotation != 0) matrix.postRotate(rotation.toFloat())

        val result = if (matrix.isIdentity) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }
        val output = ByteArrayOutputStream()
        val compressed = result.compress(Bitmap.CompressFormat.JPEG, QUALITY, output)
        if (result !== decoded) decoded.recycle()
        result.recycle()
        if (!compressed) return null
        return ProcessedImage(output.toByteArray(), "image/jpeg", "jpg")
    }

    fun decodeFile(file: File, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight, maxSide, maxSide)
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun orientationOf(bytes: ByteArray): Int =
        try {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
}
