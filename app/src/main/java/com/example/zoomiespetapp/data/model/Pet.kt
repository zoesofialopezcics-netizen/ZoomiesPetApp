package com.example.zoomiespetapp.data.model

import com.google.firebase.firestore.DocumentSnapshot

data class Pet(
    val petId: String = "",
    val userId: String = "",
    val name: String = "",
    val species: String = "",
    val breed: String = "",
    val photoUrl: String = "",
    val photoData: String = ""
) {

    fun toMap(): Map<String, Any> = mapOf(
        FIELD_PET_ID to petId,
        FIELD_USER_ID to userId,
        FIELD_NAME to name,
        FIELD_SPECIES to species,
        FIELD_BREED to breed,
        FIELD_PHOTO_URL to photoUrl,
        FIELD_PHOTO_DATA to photoData
    )

    companion object {
        const val FIELD_PET_ID = "pet_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_NAME = "name"
        const val FIELD_SPECIES = "species"
        const val FIELD_BREED = "breed"
        const val FIELD_PHOTO_URL = "photo_url"
        const val FIELD_PHOTO_DATA = "photo_data"

        fun fromSnapshot(doc: DocumentSnapshot): Pet? {
            if (!doc.exists()) return null
            return Pet(
                petId = doc.id,
                userId = doc.getString(FIELD_USER_ID).orEmpty(),
                name = doc.getString(FIELD_NAME).orEmpty(),
                species = doc.getString(FIELD_SPECIES).orEmpty(),
                breed = doc.getString(FIELD_BREED).orEmpty(),
                photoUrl = doc.getString(FIELD_PHOTO_URL).orEmpty(),
                photoData = doc.getString(FIELD_PHOTO_DATA).orEmpty()
            )
        }
    }
}
