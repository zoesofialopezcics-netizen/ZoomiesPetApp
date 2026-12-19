package com.example.zoomiespetapp.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.min

data class VideoInspection(
    val preview: Bitmap,
    val thumb: EncodedImage,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String
) {
    val willTrim: Boolean
        get() = durationMs > VideoProcessor.MAX_DURATION_MS

    val needsCompression: Boolean
        get() = willTrim || sizeBytes <= 0L || sizeBytes > VideoProcessor.MAX_VIDEO_BYTES
}

data class PreparedVideo(
    val chunks: List<String>,
    val durationMs: Long,
    val mimeType: String,
    val tempFile: File
)

class VideoTooLargeException : IOException("Video exceeds the maximum upload size")

object VideoProcessor {

    const val MAX_DURATION_MS = 15_000L
    const val MAX_VIDEO_BYTES = 5 * 1024 * 1024
    const val CHUNK_RAW_BYTES = 512 * 1024
    const val MAX_CHUNKS = 12

    private const val TARGET_HEIGHT = 540
    private const val TARGET_VIDEO_BITRATE = 1_600_000
    private const val FALLBACK_VIDEO_BITRATE = 900_000

    private val mainHandler = Handler(Looper.getMainLooper())

    fun isVideoUri(context: Context, uri: Uri): Boolean {
        val type = context.contentResolver.getType(uri)
        if (type != null) return type.startsWith("video/")
        return try {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != null
            } finally {
                retriever.release()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun inspectVideo(context: Context, uri: Uri): VideoInspection {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0

            val frame = extractThumbnailFrame(retriever) ?: throw IOException("Could not read video frame")
            val (width, height) = if (rawWidth > 0 && rawHeight > 0) {
                if (rotation == 90 || rotation == 270) rawHeight to rawWidth else rawWidth to rawHeight
            } else {
                frame.width to frame.height
            }

            val thumbBitmap = ImageEncoder.scaleDownIfNeeded(frame, ImageEncoder.THUMB_MAX_DIMENSION)
            val thumbEncoded = try {
                ImageEncoder.encodeBitmap(thumbBitmap, ImageEncoder.THUMB_MAX_BYTES)
            } finally {
                if (thumbBitmap !== frame) thumbBitmap.recycle()
            }

            val previewBitmap = ImageEncoder.scaleDownIfNeeded(frame, ImageEncoder.PREVIEW_MAX_DIMENSION)
            if (previewBitmap !== frame) frame.recycle()

            val sizeBytes = queryFileSize(context, uri)
            val mimeType = context.contentResolver.getType(uri) ?: MimeTypes.VIDEO_MP4

            return VideoInspection(
                preview = previewBitmap,
                thumb = thumbEncoded,
                durationMs = durationMs,
                width = width.coerceAtLeast(1),
                height = height.coerceAtLeast(1),
                sizeBytes = sizeBytes,
                mimeType = mimeType
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    @OptIn(UnstableApi::class)
    fun prepareForUpload(
        context: Context,
        uri: Uri,
        inspection: VideoInspection,
        onResult: (Result<PreparedVideo>) -> Unit
    ): () -> Unit {
        val appContext = context.applicationContext
        val outputFile = File(appContext.cacheDir, "upload_video_${System.currentTimeMillis()}.mp4")
        var cancelled = false
        var activeTransformer: Transformer? = null

        val cancel: () -> Unit = {
            cancelled = true
            mainHandler.post {
                activeTransformer?.cancel()
                activeTransformer = null
            }
            outputFile.delete()
        }

        if (!inspection.needsCompression) {
            Background.run({
                copyUriToFile(appContext, uri, outputFile)
                if (outputFile.length() > MAX_VIDEO_BYTES) throw VideoTooLargeException()
                val chunks = chunkFile(outputFile)
                PreparedVideo(
                    chunks = chunks,
                    durationMs = inspection.durationMs,
                    mimeType = inspection.mimeType,
                    tempFile = outputFile
                )
            }) { result ->
                if (cancelled) {
                    outputFile.delete()
                    return@run
                }
                if (result.isFailure) outputFile.delete()
                onResult(result)
            }
            return cancel
        }

        val targetDurationMs = if (inspection.durationMs > 0L) {
            min(inspection.durationMs, MAX_DURATION_MS)
        } else {
            MAX_DURATION_MS
        }

        transcodeVideo(
            context = appContext,
            uri = uri,
            outputFile = outputFile,
            clipToMax = inspection.willTrim,
            bitrate = TARGET_VIDEO_BITRATE,
            onTransformerCreated = { activeTransformer = it },
            onComplete = { transcodeResult ->
                if (cancelled) {
                    outputFile.delete()
                    return@transcodeVideo
                }
                transcodeResult
                    .onSuccess {
                        if (outputFile.length() <= MAX_VIDEO_BYTES) {
                            chunkPreparedFile(outputFile, targetDurationMs, onResult)
                        } else {
                            val secondPassFile = File(appContext.cacheDir, "upload_video_2_${System.currentTimeMillis()}.mp4")
                            outputFile.delete()
                            transcodeVideo(
                                context = appContext,
                                uri = uri,
                                outputFile = secondPassFile,
                                clipToMax = inspection.willTrim,
                                bitrate = FALLBACK_VIDEO_BITRATE,
                                onTransformerCreated = { activeTransformer = it },
                                onComplete = { secondResult ->
                                    if (cancelled) {
                                        secondPassFile.delete()
                                        return@transcodeVideo
                                    }
                                    secondResult
                                        .onSuccess {
                                            if (secondPassFile.length() > MAX_VIDEO_BYTES) {
                                                secondPassFile.delete()
                                                onResult(Result.failure(VideoTooLargeException()))
                                            } else {
                                                chunkPreparedFile(secondPassFile, targetDurationMs, onResult)
                                            }
                                        }
                                        .onFailure { error ->
                                            secondPassFile.delete()
                                            onResult(Result.failure(error))
                                        }
                                }
                            )
                        }
                    }
                    .onFailure { error ->
                        outputFile.delete()
                        if (!inspection.willTrim && inspection.sizeBytes in 1..MAX_VIDEO_BYTES) {
                            Background.run({
                                copyUriToFile(appContext, uri, outputFile)
                                PreparedVideo(
                                    chunks = chunkFile(outputFile),
                                    durationMs = inspection.durationMs,
                                    mimeType = inspection.mimeType,
                                    tempFile = outputFile
                                )
                            }) { fallback ->
                                if (cancelled) outputFile.delete() else onResult(fallback)
                            }
                        } else {
                            onResult(Result.failure(error))
                        }
                    }
            }
        )

        return cancel
    }

    private fun chunkPreparedFile(
        file: File,
        durationMs: Long,
        onResult: (Result<PreparedVideo>) -> Unit
    ) {
        Background.run({
            val chunks = chunkFile(file)
            PreparedVideo(
                chunks = chunks,
                durationMs = durationMs,
                mimeType = MimeTypes.VIDEO_MP4,
                tempFile = file
            )
        }) { result ->
            if (result.isFailure) file.delete()
            onResult(result)
        }
    }

    @OptIn(UnstableApi::class)
    private fun transcodeVideo(
        context: Context,
        uri: Uri,
        outputFile: File,
        clipToMax: Boolean,
        bitrate: Int,
        onTransformerCreated: (Transformer) -> Unit,
        onComplete: (Result<Unit>) -> Unit
    ) {
        mainHandler.post {
            try {
                val mediaItemBuilder = MediaItem.Builder().setUri(uri)
                if (clipToMax) {
                    mediaItemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(0L)
                            .setEndPositionMs(MAX_DURATION_MS)
                            .build()
                    )
                }

                val editedMediaItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf(Presentation.createForHeight(TARGET_HEIGHT))
                        )
                    )
                    .build()

                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(bitrate)
                            .build()
                    )
                    .build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            onComplete(Result.success(Unit))
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            onComplete(Result.failure(exportException))
                        }
                    })
                    .build()

                onTransformerCreated(transformer)
                transformer.start(editedMediaItem, outputFile.absolutePath)
            } catch (e: Exception) {
                onComplete(Result.failure(e))
            }
        }
    }

    private fun extractThumbnailFrame(retriever: MediaMetadataRetriever): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                retriever.getScaledFrameAtTime(
                    -1L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ImageEncoder.PREVIEW_MAX_DIMENSION,
                    ImageEncoder.PREVIEW_MAX_DIMENSION
                )
            }.getOrNull()?.let { return it }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { retriever.getFrameAtIndex(0) }.getOrNull()?.let { return it }
        }
        return runCatching { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
            ?: runCatching { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST) }.getOrNull()
            ?: runCatching { retriever.getFrameAtTime(-1L) }.getOrNull()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                val size = cursor.getLong(index)
                if (size > 0L) return size
            }
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun copyUriToFile(context: Context, uri: Uri, dest: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: throw IOException("Could not open video")
    }

    private fun chunkFile(file: File): List<String> {
        val length = file.length()
        if (length <= 0L) throw IOException("Video file is empty")
        if (length > MAX_VIDEO_BYTES) throw VideoTooLargeException()

        val chunks = ArrayList<String>(((length + CHUNK_RAW_BYTES - 1) / CHUNK_RAW_BYTES).toInt())
        val buffer = ByteArray(CHUNK_RAW_BYTES)
        FileInputStream(file).use { input ->
            while (true) {
                var offset = 0
                while (offset < buffer.size) {
                    val read = input.read(buffer, offset, buffer.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                if (offset == 0) break
                chunks.add(Base64.encodeToString(buffer, 0, offset, Base64.NO_WRAP))
                if (chunks.size > MAX_CHUNKS) throw VideoTooLargeException()
            }
        }
        return chunks
    }
}
