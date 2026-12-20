package com.example.zoomiespetapp.util

import android.content.Context
import android.util.Base64
import java.io.File
import java.io.FileOutputStream

object VideoCache {

    private const val DIR_NAME = "post_videos"
    private const val MAX_CACHE_BYTES = 50L * 1024 * 1024

    fun getCachedFile(context: Context, postId: String): File? {
        val file = videoFile(context, postId)
        if (!file.exists() || file.length() == 0L) return null
        file.setLastModified(System.currentTimeMillis())
        return file
    }

    fun saveFromChunks(context: Context, postId: String, chunks: List<String>): File {
        val dir = cacheDir(context)
        val tmp = File(dir, "$postId.tmp")
        val target = File(dir, "$postId.mp4")
        try {
            FileOutputStream(tmp).use { out ->
                for (chunk in chunks) {
                    val bytes = Base64.decode(chunk, Base64.DEFAULT)
                    out.write(bytes)
                }
                out.flush()
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            trimCache(dir, exclude = target)
            return target
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    fun saveFromFile(context: Context, postId: String, source: File): File {
        val dir = cacheDir(context)
        val target = File(dir, "$postId.mp4")
        if (source.absolutePath != target.absolutePath) {
            source.copyTo(target, overwrite = true)
        }
        trimCache(dir, exclude = target)
        return target
    }

    fun evict(context: Context, postId: String) {
        videoFile(context, postId).delete()
    }

    private fun videoFile(context: Context, postId: String): File =
        File(cacheDir(context), "$postId.mp4")

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, DIR_NAME).apply { mkdirs() }

    private fun trimCache(dir: File, exclude: File) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".mp4") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= MAX_CACHE_BYTES) return
            if (file.absolutePath == exclude.absolutePath) return@forEach
            total -= file.length()
            file.delete()
        }
    }
}
