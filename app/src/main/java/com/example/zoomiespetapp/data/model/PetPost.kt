package com.example.zoomiespetapp.data.model

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.Date

// username, pet_name and pet_species are copied onto the post so the feed needs no extra lookups.
data class PetPost(
    val postId: String = "",
    val userId: String = "",
    val username: String = "",
    val petId: String = "",
    val petName: String = "",
    val petSpecies: String = "",
    val description: String = "",
    val photoThumb: String = "",
    val photoRatio: Double = 1.0,
    val likesCount: Long = 0,
    val commentsCount: Long = 0,
    val timestamp: Date? = null
) {

    fun toNewPostMap(): Map<String, Any> = mapOf(
        FIELD_POST_ID to postId,
        FIELD_USER_ID to userId,
        FIELD_USERNAME to username,
        FIELD_PET_ID to petId,
        FIELD_PET_NAME to petName,
        FIELD_PET_SPECIES to petSpecies,
        FIELD_DESCRIPTION to description,
        FIELD_PHOTO_THUMB to photoThumb,
        FIELD_PHOTO_RATIO to photoRatio,
        FIELD_LIKES_COUNT to 0L,
        FIELD_COMMENTS_COUNT to 0L,
        FIELD_TIMESTAMP to FieldValue.serverTimestamp()
    )

    companion object {
        const val FIELD_POST_ID = "post_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_PET_ID = "pet_id"
        const val FIELD_PET_NAME = "pet_name"
        const val FIELD_PET_SPECIES = "pet_species"
        const val FIELD_DESCRIPTION = "description"
        const val FIELD_PHOTO_THUMB = "photo_thumb"
        const val FIELD_PHOTO_RATIO = "photo_ratio"
        const val FIELD_LIKES_COUNT = "likes_count"
        const val FIELD_COMMENTS_COUNT = "comments_count"
        const val FIELD_TIMESTAMP = "timestamp"

        fun fromSnapshot(doc: DocumentSnapshot): PetPost? {
            if (!doc.exists()) return null
            return PetPost(
                postId = doc.id,
                userId = doc.getString(FIELD_USER_ID).orEmpty(),
                username = doc.getString(FIELD_USERNAME).orEmpty(),
                petId = doc.getString(FIELD_PET_ID).orEmpty(),
                petName = doc.getString(FIELD_PET_NAME).orEmpty(),
                petSpecies = doc.getString(FIELD_PET_SPECIES).orEmpty(),
                description = doc.getString(FIELD_DESCRIPTION).orEmpty(),
                photoThumb = doc.getString(FIELD_PHOTO_THUMB).orEmpty(),
                photoRatio = doc.getDouble(FIELD_PHOTO_RATIO) ?: 1.0,
                likesCount = doc.getLong(FIELD_LIKES_COUNT) ?: 0,
                commentsCount = doc.getLong(FIELD_COMMENTS_COUNT) ?: 0,
                timestamp = doc.getTimestamp(
                    FIELD_TIMESTAMP,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDate()
            )
        }
    }
}
