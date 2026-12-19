package com.example.zoomiespetapp.ui.post

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.widget.doAfterTextChanged
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Pet
import com.example.zoomiespetapp.data.model.PetPost
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.util.Background
import com.example.zoomiespetapp.util.EncodedImage
import com.example.zoomiespetapp.util.ImageEncoder
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class CreatePostActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val petRepository = PetRepository()
    private val postRepository = PostRepository()

    private var selectedPhoto: Uri? = null
    private var username = ""
    private var pets: List<Pet> = emptyList()
    private var selectedPet: Pet? = null

    private lateinit var cardPickPhoto: MaterialCardView
    private lateinit var layoutPhotoPrompt: LinearLayout
    private lateinit var ivPreview: ImageView
    private lateinit var actvTagPet: MaterialAutoCompleteTextView
    private lateinit var tilCaption: TextInputLayout
    private lateinit var etCaption: TextInputEditText
    private lateinit var btnSubmit: MaterialButton
    private lateinit var progress: ProgressBar

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) showPreview(uri)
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
        actvTagPet = findViewById(R.id.actv_tag_pet)
        tilCaption = findViewById(R.id.til_caption)
        etCaption = findViewById(R.id.et_caption)
        btnSubmit = findViewById(R.id.btn_submit_post)
        progress = findViewById(R.id.progress_create_post)

        cardPickPhoto.setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        etCaption.doAfterTextChanged { tilCaption.error = null }
        btnSubmit.setOnClickListener { submitPost() }

        savedInstanceState
            ?.let { BundleCompat.getParcelable(it, STATE_PHOTO_URI, Uri::class.java) }
            ?.let(::showPreview)

        loadAuthorDetails()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedPhoto?.let { outState.putParcelable(STATE_PHOTO_URI, it) }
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

    private fun showPreview(uri: Uri) {
        selectedPhoto = uri
        Background.run({ ImageEncoder.decodeScaled(this, uri, ImageEncoder.FULL_MAX_DIMENSION) }) { result ->
            result
                .onSuccess { bitmap ->
                    ivPreview.setImageBitmap(bitmap)
                    ivPreview.visibility = View.VISIBLE
                    layoutPhotoPrompt.visibility = View.GONE
                }
                .onFailure { error ->
                    Log.w(TAG, "Preview failed", error)
                    selectedPhoto = null
                    Toast.makeText(this, R.string.error_photo_unreadable, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun submitPost() {
        val uid = authRepository.currentUser?.uid ?: return
        val photo = selectedPhoto
        val caption = etCaption.text.toString().trim()

        if (photo == null) {
            Toast.makeText(this, R.string.error_photo_required, Toast.LENGTH_SHORT).show()
            return
        }
        if (caption.length > MAX_CAPTION_LENGTH) {
            tilCaption.error = getString(R.string.error_caption_too_long)
            return
        }

        setLoading(true)
        Background.run({ encodePhotos(photo) }) { result ->
            result
                .onSuccess { (full, thumb) ->
                    val post = PetPost(
                        userId = uid,
                        username = username,
                        petId = selectedPet?.petId.orEmpty(),
                        petName = selectedPet?.name.orEmpty(),
                        petSpecies = selectedPet?.species.orEmpty(),
                        description = caption,
                        photoThumb = thumb.base64,
                        photoRatio = full.height.toDouble() / full.width
                    )
                    savePost(post, full.base64)
                }
                .onFailure { error ->
                    Log.w(TAG, "Encoding failed", error)
                    setLoading(false)
                    Toast.makeText(this, R.string.error_photo_unreadable, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun encodePhotos(photo: Uri): Pair<EncodedImage, EncodedImage> {
        val full = ImageEncoder.encode(this, photo, ImageEncoder.FULL_MAX_DIMENSION, ImageEncoder.FULL_MAX_BYTES)
        val thumb = ImageEncoder.encode(this, photo, ImageEncoder.THUMB_MAX_DIMENSION, ImageEncoder.THUMB_MAX_BYTES)
        return full to thumb
    }

    private fun savePost(post: PetPost, fullPhoto: String) {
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

    private fun setLoading(isLoading: Boolean) {
        progress.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnSubmit.isEnabled = !isLoading
        cardPickPhoto.isEnabled = !isLoading
        actvTagPet.isEnabled = !isLoading
        etCaption.isEnabled = !isLoading
    }

    private companion object {
        const val TAG = "CreatePostActivity"
        const val STATE_PHOTO_URI = "state_photo_uri"
        const val MAX_CAPTION_LENGTH = 500
    }
}
