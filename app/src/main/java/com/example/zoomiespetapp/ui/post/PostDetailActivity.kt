package com.example.zoomiespetapp.ui.post

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Comment
import com.example.zoomiespetapp.data.model.PetPost
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.ui.comments.CommentsActivity
import com.example.zoomiespetapp.ui.common.Base64ImageLoader
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.ui.profile.UserProfileActivity
import com.example.zoomiespetapp.util.Background
import com.example.zoomiespetapp.util.VideoCache
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.io.File
import java.text.DateFormat
import kotlin.math.roundToInt

class PostDetailActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val postRepository = PostRepository()
    private var postListener: ListenerRegistration? = null

    private lateinit var postId: String
    private var currentPost: PetPost? = null
    private var isLiked = false
    private var likeRequestInFlight = false
    private var fullPhotoRequested = false
    private var fullPhotoShown = false
    private var videoRequested = false
    private var loadedVideoFile: File? = null
    private var exoPlayer: ExoPlayer? = null
    private var savedPlaybackPosition = 0L

    private lateinit var mediaContainer: View
    private lateinit var ivPhoto: ImageView
    private lateinit var playerVideo: PlayerView
    private lateinit var progressVideo: ProgressBar
    private lateinit var btnRetryVideo: MaterialButton
    private lateinit var tvUsername: TextView
    private lateinit var tvPet: TextView
    private lateinit var tvCaption: TextView
    private lateinit var tvDate: TextView
    private lateinit var tvLikes: TextView
    private lateinit var tvComments: TextView
    private lateinit var btnLike: MaterialButton
    private lateinit var btnShare: MaterialButton
    private lateinit var btnOptions: MaterialButton
    private lateinit var btnComments: MaterialButton
    private lateinit var btnViewProfile: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val id = intent.getStringExtra(EXTRA_POST_ID)
        if (id.isNullOrBlank()) {
            finish()
            return
        }
        postId = id

        enableLightEdgeToEdge()
        setContentView(R.layout.activity_post_detail)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.post_title)

        mediaContainer = findViewById(R.id.media_detail_container)
        ivPhoto = findViewById(R.id.iv_detail_photo)
        playerVideo = findViewById(R.id.player_detail_video)
        progressVideo = findViewById(R.id.progress_detail_video)
        btnRetryVideo = findViewById(R.id.btn_retry_video)
        tvUsername = findViewById(R.id.tv_detail_username)
        tvPet = findViewById(R.id.tv_detail_pet)
        tvCaption = findViewById(R.id.tv_detail_caption)
        tvDate = findViewById(R.id.tv_detail_date)
        tvLikes = findViewById(R.id.tv_detail_likes)
        btnLike = findViewById(R.id.btn_like)
        btnShare = findViewById(R.id.btn_share)
        btnOptions = findViewById(R.id.btn_post_options)
        tvComments = findViewById(R.id.tv_detail_comments)
        btnComments = findViewById(R.id.btn_comments)
        btnViewProfile = findViewById(R.id.btn_view_profile)

        btnLike.setOnClickListener { toggleLike() }
        btnShare.setOnClickListener { sharePost() }
        btnOptions.setOnClickListener { showOwnerOptions() }
        btnComments.setOnClickListener { openComments() }
        tvComments.setOnClickListener { openComments() }
        btnRetryVideo.setOnClickListener {
            currentPost?.let {
                videoRequested = false
                loadVideoIfNeeded(it)
            }
        }
        btnViewProfile.setOnClickListener {
            currentPost?.let { startActivity(UserProfileActivity.newIntent(this, it.userId)) }
        }

        loadLikeState()
    }

    override fun onStart() {
        super.onStart()
        postListener = postRepository.listenToPost(postId) { result ->
            result
                .onSuccess { post ->
                    if (post == null) {
                        Toast.makeText(this, R.string.error_post_not_found, Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        showPost(post)
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Post listener failed", error)
                    Toast.makeText(this, R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
        loadedVideoFile?.let { file ->
            if (file.exists()) attachVideoPlayer(file)
        }
    }

    override fun onStop() {
        super.onStop()
        postListener?.remove()
        postListener = null
        releaseVideoPlayer()
    }

    private fun showPost(post: PetPost) {
        currentPost = post

        if (post.isVideo) {
            if (loadedVideoFile == null) {
                Base64ImageLoader.load(ivPhoto, post.photoThumb)
            }
            loadVideoIfNeeded(post)
        } else {
            // The small feed thumbnail fills in until the full photo arrives.
            if (!fullPhotoShown) Base64ImageLoader.load(ivPhoto, post.photoThumb)
            if (!fullPhotoRequested) loadFullPhoto()
        }

        val username = post.username.ifBlank { getString(R.string.unknown_user) }
        tvUsername.text = getString(R.string.username_handle, username)

        tvPet.visibility = if (post.petName.isBlank()) View.GONE else View.VISIBLE
        tvPet.text = getString(R.string.post_with_pet, post.petName)

        tvCaption.visibility = if (post.description.isBlank()) View.GONE else View.VISIBLE
        tvCaption.text = post.description

        tvDate.visibility = if (post.timestamp == null) View.GONE else View.VISIBLE
        post.timestamp?.let { date ->
            val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)
            tvDate.text = getString(R.string.posted_on, formatted)
        }

        val likes = post.likesCount.coerceAtLeast(0).toInt()
        tvLikes.text = resources.getQuantityString(R.plurals.likes_count, likes, likes)

        val comments = post.commentsCount.coerceAtLeast(0).toInt()
        tvComments.text = resources.getQuantityString(R.plurals.comments_count, comments, comments)
        btnViewProfile.visibility = if (post.userId.isBlank()) View.GONE else View.VISIBLE

        btnOptions.visibility = if (post.userId == authRepository.currentUser?.uid) View.VISIBLE else View.GONE
    }

    private fun loadFullPhoto() {
        fullPhotoRequested = true
        postRepository.getFullPhoto(postId) { result ->
            val photo = result.getOrNull()
            if (!photo.isNullOrBlank()) {
                fullPhotoShown = true
                Base64ImageLoader.load(ivPhoto, photo)
            }
        }
    }

    private fun loadVideoIfNeeded(post: PetPost) {
        if (videoRequested) return
        videoRequested = true
        sizeVideoPlayer(post.photoRatio)
        btnRetryVideo.visibility = View.GONE
        progressVideo.visibility = View.VISIBLE

        val appContext = applicationContext
        Background.run({ VideoCache.getCachedFile(appContext, post.postId) }) { cacheResult ->
            if (isFinishing || isDestroyed) return@run
            val cached = cacheResult.getOrNull()
            if (cached != null) {
                progressVideo.visibility = View.GONE
                loadedVideoFile = cached
                attachVideoPlayer(cached)
                return@run
            }

            postRepository.getVideoChunks(post.postId) { chunkResult ->
                if (isFinishing || isDestroyed) return@getVideoChunks
                chunkResult
                    .onSuccess { chunks ->
                        if (chunks.isEmpty()) {
                            showVideoLoadError()
                            return@onSuccess
                        }
                        Background.run({ VideoCache.saveFromChunks(appContext, post.postId, chunks) }) { saveResult ->
                            if (isFinishing || isDestroyed) return@run
                            progressVideo.visibility = View.GONE
                            saveResult
                                .onSuccess { file ->
                                    loadedVideoFile = file
                                    attachVideoPlayer(file)
                                }
                                .onFailure { error ->
                                    Log.w(TAG, "Video assembly failed", error)
                                    showVideoLoadError()
                                }
                        }
                    }
                    .onFailure { error ->
                        Log.w(TAG, "Video chunks fetch failed", error)
                        showVideoLoadError()
                    }
            }
        }
    }

    private fun sizeVideoPlayer(photoRatio: Double) {
        val ratio = photoRatio.toFloat().coerceIn(0.6f, 1.5f)
        val containerWidth = mediaContainer.width.takeIf { it > 0 }
            ?: (resources.displayMetrics.widthPixels - (40 * resources.displayMetrics.density).roundToInt())
        val minH = (240 * resources.displayMetrics.density).roundToInt()
        val maxH = (460 * resources.displayMetrics.density).roundToInt()
        playerVideo.layoutParams = playerVideo.layoutParams.apply {
            height = (containerWidth * ratio).roundToInt().coerceIn(minH, maxH)
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachVideoPlayer(file: File) {
        if (exoPlayer != null) return
        val player = ExoPlayer.Builder(this).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_ONE
            seekTo(savedPlaybackPosition)
            playWhenReady = true
            prepare()
        }
        exoPlayer = player
        playerVideo.player = player
        playerVideo.visibility = View.VISIBLE
        ivPhoto.visibility = View.GONE
        progressVideo.visibility = View.GONE
        btnRetryVideo.visibility = View.GONE
    }

    private fun releaseVideoPlayer() {
        exoPlayer?.let { player ->
            savedPlaybackPosition = player.currentPosition
            playerVideo.player = null
            player.release()
        }
        exoPlayer = null
    }

    private fun showVideoLoadError() {
        progressVideo.visibility = View.GONE
        btnRetryVideo.visibility = View.VISIBLE
        Toast.makeText(this, R.string.error_video_load_failed, Toast.LENGTH_LONG).show()
    }

    private fun loadLikeState() {
        val uid = authRepository.currentUser?.uid ?: return
        postRepository.isLiked(postId, uid) { result ->
            result.onSuccess { liked ->
                isLiked = liked
                renderLikeButton()
            }
        }
    }

    // The heart updates immediately and rolls back if the write fails.
    private fun toggleLike() {
        val uid = authRepository.currentUser?.uid ?: return
        if (likeRequestInFlight) return

        val target = !isLiked
        isLiked = target
        likeRequestInFlight = true
        renderLikeButton()

        postRepository.setLiked(postId, uid, target) { result ->
            likeRequestInFlight = false
            result.onFailure { error ->
                Log.w(TAG, "Like update failed", error)
                isLiked = !target
                renderLikeButton()
                Toast.makeText(this, R.string.error_like_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderLikeButton() {
        btnLike.setIconResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
        btnLike.contentDescription = getString(if (isLiked) R.string.cd_unlike else R.string.cd_like)
    }

    private fun openComments() {
        val post = currentPost ?: return
        startActivity(CommentsActivity.newIntent(this, Comment.PARENT_POST, post.postId, post.description))
    }

    private fun sharePost() {
        val post = currentPost ?: return
        val username = post.username.ifBlank { getString(R.string.unknown_user) }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_post_subject))
            putExtra(Intent.EXTRA_TEXT, getString(R.string.share_post_text, username, post.description))
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_post_chooser)))
    }

    private fun showOwnerOptions() {
        PopupMenu(this, btnOptions).apply {
            menuInflater.inflate(R.menu.menu_post_owner, menu)
            setOnMenuItemClickListener { item ->
                if (item.itemId == R.id.action_delete_post) confirmDelete()
                true
            }
        }.show()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_post_title)
            .setMessage(R.string.delete_post_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> deletePost() }
            .show()
    }

    private fun deletePost() {
        postListener?.remove()
        postListener = null
        releaseVideoPlayer()
        postRepository.deletePost(postId) { result ->
            result
                .onSuccess {
                    VideoCache.evict(applicationContext, postId)
                    Toast.makeText(this, R.string.message_post_deleted, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { error ->
                    Log.w(TAG, "Delete failed", error)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    companion object {
        private const val TAG = "PostDetailActivity"
        private const val EXTRA_POST_ID = "extra_post_id"

        fun newIntent(context: Context, postId: String): Intent =
            Intent(context, PostDetailActivity::class.java).putExtra(EXTRA_POST_ID, postId)
    }
}
