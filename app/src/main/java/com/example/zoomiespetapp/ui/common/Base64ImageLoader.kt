package com.example.zoomiespetapp.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import android.widget.ImageView
import androidx.annotation.DrawableRes
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.util.Background

object Base64ImageLoader {

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(view: ImageView, base64: String?, @DrawableRes placeholder: Int = R.drawable.ic_paw) {
        if (base64.isNullOrBlank()) {
            view.setTag(R.id.tag_image_key, null)
            showPlaceholder(view, placeholder)
            return
        }

        val key = "${base64.length}:${base64.hashCode()}"
        view.setTag(R.id.tag_image_key, key)

        val cached = cache.get(key)
        if (cached != null) {
            showBitmap(view, cached)
            return
        }

        showPlaceholder(view, placeholder)
        Background.run({ decode(base64) }) { result ->
            val bitmap = result.getOrNull() ?: return@run
            cache.put(key, bitmap)
            // A recycled list row may already be showing a different image.
            if (view.getTag(R.id.tag_image_key) == key) showBitmap(view, bitmap)
        }
    }

    fun decode(base64: String): Bitmap? = try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun showBitmap(view: ImageView, bitmap: Bitmap) {
        view.scaleType = ImageView.ScaleType.CENTER_CROP
        view.setImageBitmap(bitmap)
    }

    private fun showPlaceholder(view: ImageView, @DrawableRes placeholder: Int) {
        view.scaleType = ImageView.ScaleType.CENTER
        view.setImageResource(placeholder)
    }

    private fun cacheSizeKb(): Int = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
}
