package com.example.zoomiespetapp.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

data class EncodedImage(val base64: String, val width: Int, val height: Int)

// Photos are kept in Firestore as base64 JPEG, so they must stay well under the 1 MiB document limit.
object ImageEncoder {

    const val FULL_MAX_DIMENSION = 1080
    const val FULL_MAX_BYTES = 600 * 1024
    const val THUMB_MAX_DIMENSION = 480
    const val THUMB_MAX_BYTES = 60 * 1024

    private const val START_QUALITY = 85
    private const val MIN_QUALITY = 50
    private const val MIN_DIMENSION = 120

    fun encode(context: Context, uri: Uri, maxDimension: Int, maxBytes: Int): EncodedImage {
        val bitmap = decodeScaled(context, uri, maxDimension)
        try {
            val (bytes, width, height) = compress(bitmap, maxBytes)
            return EncodedImage(Base64.encodeToString(bytes, Base64.NO_WRAP), width, height)
        } finally {
            bitmap.recycle()
        }
    }

    fun decodeScaled(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported image")

        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Could not read image")

        val rotation = readRotation(context, uri)
        val scale = min(1f, maxDimension.toFloat() / max(decoded.width, decoded.height))
        if (scale == 1f && rotation == 0) return decoded

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation.toFloat())
        }
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) decoded.recycle()
        return transformed
    }

    private fun readRotation(context: Context, uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (e: IOException) {
        0
    }

    // Lowers JPEG quality first, then shrinks the image, until it fits within maxBytes.
    private fun compress(source: Bitmap, maxBytes: Int): Triple<ByteArray, Int, Int> {
        var current = flattenOnWhite(source)
        var quality = START_QUALITY
        while (true) {
            val bytes = ByteArrayOutputStream().use { stream ->
                current.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                stream.toByteArray()
            }
            val tooSmallToShrink = min(current.width, current.height) <= MIN_DIMENSION
            if (bytes.size <= maxBytes || tooSmallToShrink) {
                val result = Triple(bytes, current.width, current.height)
                if (current !== source) current.recycle()
                return result
            }
            if (quality > MIN_QUALITY) {
                quality -= 10
            } else {
                val smaller = current.scale((current.width * 0.8f).toInt(), (current.height * 0.8f).toInt())
                if (current !== source) current.recycle()
                current = smaller
            }
        }
    }

    // JPEG has no transparency, so transparent PNG areas would otherwise turn black.
    private fun flattenOnWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val flat = createBitmap(source.width, source.height)
        Canvas(flat).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        return flat
    }
}
