package com.example.zoomiespetapp.ui.pets

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.widget.doAfterTextChanged
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Pet
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.ui.common.Base64ImageLoader
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.util.Background
import com.example.zoomiespetapp.util.ImageEncoder
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class PetEditorActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val petRepository = PetRepository()

    private var editingPetId: String? = null
    private var existingPet: Pet? = null
    private var pickedPhotoUri: Uri? = null
    private var pickedPhotoData: String? = null
    private var photoPickGeneration = 0

    private lateinit var ivPhoto: ShapeableImageView
    private lateinit var tilName: TextInputLayout
    private lateinit var tilSpecies: TextInputLayout
    private lateinit var tilBreed: TextInputLayout
    private lateinit var etName: TextInputEditText
    private lateinit var actvSpecies: MaterialAutoCompleteTextView
    private lateinit var etBreed: TextInputEditText
    private lateinit var btnSave: MaterialButton
    private lateinit var btnDelete: MaterialButton
    private lateinit var progress: ProgressBar

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) encodePickedPhoto(uri)
    }

    private val openPhotoDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) encodePickedPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_pet_editor)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()

        editingPetId = intent.getStringExtra(EXTRA_PET_ID)
        setUpScreenHeader(if (editingPetId == null) R.string.pet_editor_new_title else R.string.pet_editor_edit_title)

        ivPhoto = findViewById(R.id.iv_pet_editor_photo)
        tilName = findViewById(R.id.til_pet_name)
        tilSpecies = findViewById(R.id.til_species)
        tilBreed = findViewById(R.id.til_breed)
        etName = findViewById(R.id.et_pet_name)
        actvSpecies = findViewById(R.id.actv_species)
        etBreed = findViewById(R.id.et_breed)
        btnSave = findViewById(R.id.btn_save_pet)
        btnDelete = findViewById(R.id.btn_delete_pet)
        progress = findViewById(R.id.progress_pet_editor)

        Base64ImageLoader.load(ivPhoto, null)
        ivPhoto.setOnClickListener { launchPhotoPicker() }
        etName.doAfterTextChanged { tilName.error = null }
        actvSpecies.doAfterTextChanged { tilSpecies.error = null }
        etBreed.doAfterTextChanged { tilBreed.error = null }
        btnSave.setOnClickListener { savePet() }
        btnDelete.setOnClickListener { confirmDelete() }

        val restoring = savedInstanceState != null
        savedInstanceState
            ?.let { BundleCompat.getParcelable(it, STATE_PHOTO_URI, Uri::class.java) }
            ?.let(::encodePickedPhoto)

        editingPetId?.let { loadPet(it, fillFields = !restoring) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pickedPhotoUri?.let { outState.putParcelable(STATE_PHOTO_URI, it) }
    }

    private fun launchPhotoPicker() {
        try {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            try {
                openPhotoDocument.launch(arrayOf("image/*"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.error_no_media_picker, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadPet(petId: String, fillFields: Boolean) {
        setLoading(true)
        petRepository.getPet(petId) { result ->
            setLoading(false)
            val pet = result.getOrNull()
            if (pet == null || pet.userId != authRepository.currentUser?.uid) {
                Toast.makeText(this, R.string.error_pet_not_found, Toast.LENGTH_SHORT).show()
                finish()
                return@getPet
            }
            existingPet = pet
            btnDelete.visibility = View.VISIBLE
            if (pickedPhotoUri == null) Base64ImageLoader.load(ivPhoto, pet.photoData)
            if (fillFields) {
                etName.setText(pet.name)
                actvSpecies.setText(PetSpecies.displayName(pet.species), false)
                etBreed.setText(pet.breed)
            }
        }
    }

    private fun encodePickedPhoto(uri: Uri) {
        val generation = ++photoPickGeneration
        pickedPhotoUri = uri
        pickedPhotoData = null
        progress.visibility = View.VISIBLE
        Background.run({
            ImageEncoder.encodeWithPreview(
                applicationContext,
                uri,
                ImageEncoder.THUMB_MAX_DIMENSION,
                ImageEncoder.THUMB_MAX_BYTES
            )
        }) { result ->
            if (isFinishing || isDestroyed || generation != photoPickGeneration) return@run
            progress.visibility = View.GONE
            result
                .onSuccess { (encoded, preview) ->
                    pickedPhotoData = encoded.base64
                    Base64ImageLoader.putCache(encoded.base64, preview)
                    ivPhoto.setTag(R.id.tag_image_key, null)
                    ivPhoto.scaleType = ImageView.ScaleType.CENTER_CROP
                    ivPhoto.setImageBitmap(preview)
                }
                .onFailure { error ->
                    Log.w(TAG, "Pet photo encoding failed", error)
                    pickedPhotoUri = null
                    Toast.makeText(this, R.string.error_photo_unreadable, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun savePet() {
        val uid = authRepository.currentUser?.uid ?: return
        // The picked photo is still being compressed.
        if (pickedPhotoUri != null && pickedPhotoData == null) return
        val name = etName.text.toString().trim()
        val speciesInput = actvSpecies.text.toString().trim()
        val breed = etBreed.text.toString().trim()
        val allowedSpecies = resources.getStringArray(R.array.pet_species).toList()

        val checks = listOf(
            tilName to PetValidator.validateName(name),
            tilSpecies to PetValidator.validateSpecies(speciesInput, allowedSpecies),
            tilBreed to PetValidator.validateBreed(breed)
        )
        checks.forEach { (field, error) -> field.error = error?.let(::getString) }
        if (checks.any { (_, error) -> error != null }) return

        val base = existingPet ?: Pet(userId = uid)
        val pet = base.copy(
            name = name,
            species = PetSpecies.toStored(speciesInput),
            breed = breed,
            photoData = pickedPhotoData ?: base.photoData
        )

        setLoading(true)
        val onSaved: (Result<Unit>) -> Unit = { result ->
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_pet_saved, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { error ->
                    Log.w(TAG, "Saving pet failed", error)
                    setLoading(false)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
        if (existingPet == null) petRepository.addPet(pet, onSaved) else petRepository.updatePet(pet, onSaved)
    }

    private fun confirmDelete() {
        val pet = existingPet ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_pet_title, pet.name))
            .setMessage(R.string.delete_pet_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> deletePet(pet) }
            .show()
    }

    private fun deletePet(pet: Pet) {
        setLoading(true)
        petRepository.deletePet(pet) { result ->
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_pet_deleted, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { error ->
                    Log.w(TAG, "Deleting pet failed", error)
                    setLoading(false)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        progress.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnSave.isEnabled = !isLoading
        btnDelete.isEnabled = !isLoading
        ivPhoto.isEnabled = !isLoading
        etName.isEnabled = !isLoading
        actvSpecies.isEnabled = !isLoading
        etBreed.isEnabled = !isLoading
    }

    companion object {
        private const val TAG = "PetEditorActivity"
        private const val EXTRA_PET_ID = "extra_pet_id"
        private const val STATE_PHOTO_URI = "state_photo_uri"

        fun newIntent(context: Context, petId: String?): Intent =
            Intent(context, PetEditorActivity::class.java).apply {
                if (petId != null) putExtra(EXTRA_PET_ID, petId)
            }
    }
}
