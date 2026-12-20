package com.example.zoomiespetapp.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class EncodedImage(val base64: String, val width: Int, val height: Int)

data class EncodedImageWithPreview(val encoded: EncodedImage, val preview: Bitmap)

data class EncodedPostPhotos(val full: EncodedImage, val thumb: EncodedImage, val preview: Bitmap)

// Photos are kept in Firestore as base64 JPEG, so they must stay well under the 1 MiB document limit.
object ImageEncoder {

    const val FULL_MAX_DIMENSION = 1080
    const val FULL_MAX_BYTES = 600 * 1024
    const val THUMB_MAX_DIMENSION = 480
    const val THUMB_MAX_BYTES = 60 * 1024
    const val PREVIEW_MAX_DIMENSION = 720

    private const val START_QUALITY = 82
    private const val MIN_QUALITY = 50
    private const val MIN_DIMENSION = 120

    fun encode(context: Context, uri: Uri, maxDimension: Int, maxBytes: Int): EncodedImage {
        val bitmap = decodeScaled(context, uri, maxDimension)
        try {
            return encodeBitmap(bitmap, maxBytes)
        } finally {
            bitmap.recycle()
        }
    }

    fun encodeWithPreview(context: Context, uri: Uri, maxDimension: Int, maxBytes: Int): EncodedImageWithPreview {
        val bitmap = decodeScaled(context, uri, maxDimension)
        val encoded = encodeBitmap(bitmap, maxBytes)
        return EncodedImageWithPreview(encoded = encoded, preview = bitmap)
    }

    fun encodePostPhotos(context: Context, uri: Uri): EncodedPostPhotos {
        val fullBitmap = decodeScaled(context, uri, FULL_MAX_DIMENSION)
        val fullEncoded = encodeBitmap(fullBitmap, FULL_MAX_BYTES)

        val thumbBitmap = scaleDownIfNeeded(fullBitmap, THUMB_MAX_DIMENSION)
        val thumbEncoded = try {
            encodeBitmap(thumbBitmap, THUMB_MAX_BYTES)
        } finally {
            if (thumbBitmap !== fullBitmap) thumbBitmap.recycle()
        }

        val previewBitmap = scaleDownIfNeeded(fullBitmap, PREVIEW_MAX_DIMENSION)
        if (previewBitmap !== fullBitmap) fullBitmap.recycle()

        return EncodedPostPhotos(
            full = fullEncoded,
            thumb = thumbEncoded,
            preview = previewBitmap
        )
    }

    fun encodeBitmap(bitmap: Bitmap, maxBytes: Int): EncodedImage {
        val (bytes, width, height) = compress(bitmap, maxBytes)
        return EncodedImage(Base64.encodeToString(bytes, Base64.NO_WRAP), width, height)
    }

    fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val scale = maxDimension.toFloat() / longest
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        return source.scale(targetWidth, targetHeight)
    }

    fun decodeScaled(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return decodeWithImageDecoder(context, uri, maxDimension)
        }
        return decodeWithBitmapFactory(context, uri, maxDimension)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val width = info.size.width
            val height = info.size.height
            val longest = max(width, height)
            if (longest > maxDimension && width > 0 && height > 0) {
                val scale = maxDimension.toFloat() / longest
                val targetW = (width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (height * scale).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(targetW, targetH)
            }
        }
    }

    private fun decodeWithBitmapFactory(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported image")

        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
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
        val buffer = ByteArrayOutputStream(maxBytes.coerceAtMost(256 * 1024))
        while (true) {
            buffer.reset()
            current.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
            val size = buffer.size()
            val tooSmallToShrink = min(current.width, current.height) <= MIN_DIMENSION
            if (size <= maxBytes || tooSmallToShrink) {
                val result = Triple(buffer.toByteArray(), current.width, current.height)
                if (current !== source) current.recycle()
                return result
            }
            if (quality > MIN_QUALITY) {
                val step = if (size > maxBytes * 2) 20 else 12
                quality = (quality - step).coerceAtLeast(MIN_QUALITY)
            } else {
                val smaller = current.scale(
                    (current.width * 0.8f).roundToInt().coerceAtLeast(1),
                    (current.height * 0.8f).roundToInt().coerceAtLeast(1)
                )
                if (current !== source) current.recycle()
                current = smaller
            }
        }
    }

    // JPEG has no transparency, so transparent PNG areas would otherwise turn black.
    private fun flattenOnWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val flat = createBitmap(source.width, source.height, Bitmap.Config.RGB_565)
        Canvas(flat).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        return flat
    }
}
