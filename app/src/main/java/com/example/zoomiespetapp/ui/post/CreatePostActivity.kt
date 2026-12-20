package com.example.zoomiespetapp.ui.post

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.widget.doAfterTextChanged
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Pet
import com.example.zoomiespetapp.data.model.PetPost
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.Base64ImageLoader
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.formatDuration
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.util.Background
import com.example.zoomiespetapp.util.EncodedPostPhotos
import com.example.zoomiespetapp.util.ImageEncoder
import com.example.zoomiespetapp.util.VideoCache
import com.example.zoomiespetapp.util.VideoInspection
import com.example.zoomiespetapp.util.VideoProcessor
import com.example.zoomiespetapp.util.VideoTooLargeException
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlin.math.roundToInt

class CreatePostActivity : AppCompatActivity() {

    private sealed class InspectedMedia {
        data class Photo(val encoded: EncodedPostPhotos) : InspectedMedia()
        data class Video(val inspection: VideoInspection) : InspectedMedia()
    }

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val petRepository = PetRepository()
    private val postRepository = PostRepository()

    private var selectedMediaUri: Uri? = null
    private var preparedPhoto: EncodedPostPhotos? = null
    private var inspectedVideo: VideoInspection? = null
    private var isInspectingMedia = false
    private var pendingSubmit = false
    private var mediaGeneration = 0
    private var previewPlayer: ExoPlayer? = null
    private var cancelVideoPrep: (() -> Unit)? = null

    private var username = ""
    private var pets: List<Pet> = emptyList()
    private var selectedPet: Pet? = null

    private lateinit var cardPickPhoto: MaterialCardView
    private lateinit var layoutPhotoPrompt: LinearLayout
    private lateinit var ivPreview: ImageView
    private lateinit var playerPreview: PlayerView
    private lateinit var tvVideoBadge: TextView
    private lateinit var btnChangeMedia: MaterialButton
    private lateinit var progressMediaPreview: ProgressBar
    private lateinit var tvMediaNotice: TextView
    private lateinit var actvTagPet: MaterialAutoCompleteTextView
    private lateinit var tilCaption: TextInputLayout
    private lateinit var etCaption: TextInputEditText
    private lateinit var btnSubmit: MaterialButton
    private lateinit var progress: ProgressBar
    private lateinit var tvUploadStatus: TextView

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadSelectedMedia(uri)
    }

    private val openMediaDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadSelectedMedia(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_create_post)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.create_post_title)

        cardPickPhoto = findViewById(R.id.card_pick_photo)
        layoutPhotoPrompt = findViewById(R.id.layout_photo_prompt)
        ivPreview = findViewById(R.id.iv_photo_preview)
        playerPreview = findViewById(R.id.player_media_preview)
        tvVideoBadge = findViewById(R.id.tv_preview_video_badge)
        btnChangeMedia = findViewById(R.id.btn_change_media)
        progressMediaPreview = findViewById(R.id.progress_media_preview)
        tvMediaNotice = findViewById(R.id.tv_media_notice)
        actvTagPet = findViewById(R.id.actv_tag_pet)
        tilCaption = findViewById(R.id.til_caption)
        etCaption = findViewById(R.id.et_caption)
        btnSubmit = findViewById(R.id.btn_submit_post)
        progress = findViewById(R.id.progress_create_post)
        tvUploadStatus = findViewById(R.id.tv_upload_status)

        cardPickPhoto.setOnClickListener {
            if (inspectedVideo == null) launchMediaPicker()
        }
        btnChangeMedia.setOnClickListener { launchMediaPicker() }
        etCaption.doAfterTextChanged { tilCaption.error = null }
        btnSubmit.setOnClickListener { submitPost() }

        savedInstanceState
            ?.let { BundleCompat.getParcelable(it, STATE_MEDIA_URI, Uri::class.java) }
            ?.let(::loadSelectedMedia)

        loadAuthorDetails()
    }

    override fun onStop() {
        super.onStop()
        previewPlayer?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelVideoPrep?.invoke()
        cancelVideoPrep = null
        releasePreviewPlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedMediaUri?.let { outState.putParcelable(STATE_MEDIA_URI, it) }
    }

    private fun launchMediaPicker() {
        try {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        } catch (_: ActivityNotFoundException) {
            try {
                openMediaDocument.launch(arrayOf("image/*", "video/*"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.error_no_media_picker, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadAuthorDetails() {
        val uid = authRepository.currentUser?.uid ?: return finish()
        userRepository.getUser(uid) { result ->
            username = result.getOrNull()?.username.orEmpty()
        }
        petRepository.getUserPets(uid) { result ->
            pets = result.getOrDefault(emptyList())
            bindPetOptions()
        }
    }

    private fun bindPetOptions() {
        val labels = listOf(getString(R.string.no_pet_tagged)) + pets.map { it.name }
        actvTagPet.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        actvTagPet.setOnItemClickListener { _, _, position, _ ->
            selectedPet = if (position == 0) null else pets[position - 1]
        }
    }

    private fun loadSelectedMedia(uri: Uri) {
        val generation = ++mediaGeneration
        selectedMediaUri = uri
        preparedPhoto = null
        inspectedVideo = null
        pendingSubmit = false
        isInspectingMedia = true

        releasePreviewPlayer()
        layoutPhotoPrompt.visibility = View.GONE
        ivPreview.visibility = View.GONE
        playerPreview.visibility = View.GONE
        tvVideoBadge.visibility = View.GONE
        tvMediaNotice.visibility = View.GONE
        btnChangeMedia.visibility = View.GONE
        progressMediaPreview.visibility = View.VISIBLE

        val appContext = applicationContext
        Background.run<InspectedMedia>({
            if (VideoProcessor.isVideoUri(appContext, uri)) {
                InspectedMedia.Video(VideoProcessor.inspectVideo(appContext, uri))
            } else {
                InspectedMedia.Photo(ImageEncoder.encodePostPhotos(appContext, uri))
            }
        }) { result ->
            if (isFinishing || isDestroyed || generation != mediaGeneration) return@run
            isInspectingMedia = false
            progressMediaPreview.visibility = View.GONE

            result
                .onSuccess { media ->
                    when (media) {
                        is InspectedMedia.Photo -> showPhotoPreview(media.encoded)
                        is InspectedMedia.Video -> showVideoPreview(uri, media.inspection)
                    }
                    if (pendingSubmit) {
                        pendingSubmit = false
                        submitPost()
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Media inspection failed", error)
                    selectedMediaUri = null
                    pendingSubmit = false
                    setLoading(false)
                    layoutPhotoPrompt.visibility = View.VISIBLE
                    val errorRes = if (VideoProcessor.isVideoUri(appContext, uri)) {
                        R.string.error_video_unreadable
                    } else {
                        R.string.error_photo_unreadable
                    }
                    Toast.makeText(this, errorRes, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun showPhotoPreview(encoded: EncodedPostPhotos) {
        preparedPhoto = encoded
        Base64ImageLoader.putCache(encoded.thumb.base64, encoded.preview)
        ivPreview.setImageBitmap(encoded.preview)
        ivPreview.visibility = View.VISIBLE
        btnChangeMedia.visibility = View.VISIBLE
    }

    @OptIn(UnstableApi::class)
    private fun showVideoPreview(uri: Uri, inspection: VideoInspection) {
        inspectedVideo = inspection
        Base64ImageLoader.putCache(inspection.thumb.base64, inspection.preview)

        val ratio = (inspection.height.toFloat() / inspection.width.toFloat()).coerceIn(0.6f, 1.5f)
        val containerWidth = cardPickPhoto.width.takeIf { it > 0 }
            ?: (resources.displayMetrics.widthPixels - (40 * resources.displayMetrics.density).roundToInt())
        val minH = (240 * resources.displayMetrics.density).roundToInt()
        val maxH = (420 * resources.displayMetrics.density).roundToInt()
        playerPreview.layoutParams = playerPreview.layoutParams.apply {
            height = (containerWidth * ratio).roundToInt().coerceIn(minH, maxH)
        }

        val player = ExoPlayer.Builder(this).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
            prepare()
        }
        previewPlayer = player
        playerPreview.player = player
        playerPreview.visibility = View.VISIBLE
        btnChangeMedia.visibility = View.VISIBLE

        if (inspection.durationMs > 0L) {
            tvVideoBadge.text = formatDuration(inspection.durationMs)
            tvVideoBadge.visibility = View.VISIBLE
        }
        tvMediaNotice.visibility = if (inspection.willTrim) View.VISIBLE else View.GONE
    }

    private fun releasePreviewPlayer() {
        playerPreview.player = null
        previewPlayer?.release()
        previewPlayer = null
    }

    private fun submitPost() {
        val uid = authRepository.currentUser?.uid ?: return
        val mediaUri = selectedMediaUri
        val caption = etCaption.text.toString().trim()

        if (mediaUri == null) {
            Toast.makeText(this, R.string.error_photo_required, Toast.LENGTH_SHORT).show()
            return
        }
        if (caption.length > MAX_CAPTION_LENGTH) {
            tilCaption.error = getString(R.string.error_caption_too_long)
            return
        }

        if (isInspectingMedia) {
            pendingSubmit = true
            setLoading(true)
            return
        }

        val photo = preparedPhoto
        if (photo != null) {
            setLoading(true)
            val post = PetPost(
                userId = uid,
                username = username,
                petId = selectedPet?.petId.orEmpty(),
                petName = selectedPet?.name.orEmpty(),
                petSpecies = selectedPet?.species.orEmpty(),
                description = caption,
                mediaType = PetPost.MEDIA_PHOTO,
                photoThumb = photo.thumb.base64,
                photoRatio = photo.full.height.toDouble() / photo.full.width
            )
            savePhotoPost(post, photo.full.base64)
            return
        }

        val video = inspectedVideo
        if (video != null) {
            submitVideoPost(uid, caption, mediaUri, video)
        }
    }

    private fun savePhotoPost(post: PetPost, fullPhoto: String) {
        postRepository.createPost(post, fullPhoto) { result ->
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_post_created, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { error ->
                    Log.w(TAG, "Saving post failed", error)
                    setLoading(false)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun submitVideoPost(uid: String, caption: String, uri: Uri, inspection: VideoInspection) {
        previewPlayer?.pause()
        setLoading(true, getString(R.string.video_preparing))

        cancelVideoPrep?.invoke()
        cancelVideoPrep = VideoProcessor.prepareForUpload(this, uri, inspection) { prepResult ->
            cancelVideoPrep = null
            if (isFinishing || isDestroyed) {
                prepResult.getOrNull()?.tempFile?.delete()
                return@prepareForUpload
            }
            prepResult
                .onSuccess { prepared ->
                    val post = PetPost(
                        userId = uid,
                        username = username,
                        petId = selectedPet?.petId.orEmpty(),
                        petName = selectedPet?.name.orEmpty(),
                        petSpecies = selectedPet?.species.orEmpty(),
                        description = caption,
                        mediaType = PetPost.MEDIA_VIDEO,
                        photoThumb = inspection.thumb.base64,
                        photoRatio = inspection.height.toDouble() / inspection.width,
                        videoDurationMs = prepared.durationMs,
                        videoChunkCount = prepared.chunks.size,
                        videoMimeType = prepared.mimeType
                    )
                    tvUploadStatus.text = getString(R.string.video_uploading, 0, prepared.chunks.size)
                    postRepository.createVideoPost(
                        post = post,
                        chunks = prepared.chunks,
                        onProgress = { done, total ->
                            if (!isFinishing && !isDestroyed) {
                                tvUploadStatus.text = getString(R.string.video_uploading, done, total)
                            }
                        },
                        onResult = { uploadResult ->
                            uploadResult
                                .onSuccess { postId ->
                                    val appContext = applicationContext
                                    Background.run({
                                        VideoCache.saveFromFile(appContext, postId, prepared.tempFile)
                                        prepared.tempFile.delete()
                                    }) { }
                                    Toast.makeText(this, R.string.message_post_created, Toast.LENGTH_SHORT).show()
                                    finish()
                                }
                                .onFailure { error ->
                                    prepared.tempFile.delete()
                                    Log.w(TAG, "Saving video post failed", error)
                                    setLoading(false)
                                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                                }
                        }
                    )
                }
                .onFailure { error ->
                    Log.w(TAG, "Preparing video failed", error)
                    setLoading(false)
                    val messageRes = if (error is VideoTooLargeException) {
                        R.string.error_video_too_large
                    } else {
                        R.string.error_video_unreadable
                    }
                    Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun setLoading(isLoading: Boolean, statusText: String? = null) {
        progress.visibility = if (isLoading) View.VISIBLE else View.GONE
        tvUploadStatus.visibility = if (isLoading && !statusText.isNullOrBlank()) View.VISIBLE else View.GONE
        tvUploadStatus.text = statusText.orEmpty()
        btnSubmit.isEnabled = !isLoading
        cardPickPhoto.isEnabled = !isLoading
        btnChangeMedia.isEnabled = !isLoading
        actvTagPet.isEnabled = !isLoading
        etCaption.isEnabled = !isLoading
    }

    private companion object {
        const val TAG = "CreatePostActivity"
        const val STATE_MEDIA_URI = "state_media_uri"
        const val MAX_CAPTION_LENGTH = 500
    }
}
