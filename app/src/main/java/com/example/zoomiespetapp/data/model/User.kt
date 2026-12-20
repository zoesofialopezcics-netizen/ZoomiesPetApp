package com.example.zoomiespetapp.data.model

import com.google.firebase.firestore.DocumentSnapshot

data class User(
    val userId: String = "",
    val username: String = "",
    val fullname: String = "",
    val email: String = "",
    val profilePicture: String = "",
    val bio: String = "",
    val petCount: Long = 0
) {

    fun toMap(): Map<String, Any> = mapOf(
        FIELD_USER_ID to userId,
        FIELD_USERNAME to username,
        FIELD_FULLNAME to fullname,
        FIELD_EMAIL to email,
        FIELD_PROFILE_PICTURE to profilePicture,
        FIELD_BIO to bio,
        FIELD_PET_COUNT to petCount
    )

    companion object {
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_FULLNAME = "fullname"
        const val FIELD_EMAIL = "email"
        const val FIELD_PROFILE_PICTURE = "profile_picture"
        const val FIELD_BIO = "bio"
        const val FIELD_PET_COUNT = "pet_count"
        const val FIELD_CREATED_AT = "created_at"

        fun fromSnapshot(doc: DocumentSnapshot): User? {
            if (!doc.exists()) return null
            return User(
                userId = doc.getString(FIELD_USER_ID) ?: doc.id,
                username = doc.getString(FIELD_USERNAME).orEmpty(),
                fullname = doc.getString(FIELD_FULLNAME).orEmpty(),
                email = doc.getString(FIELD_EMAIL).orEmpty(),
                profilePicture = doc.getString(FIELD_PROFILE_PICTURE).orEmpty(),
                bio = doc.getString(FIELD_BIO).orEmpty(),
                petCount = doc.getLong(FIELD_PET_COUNT) ?: 0
            )
        }
    }
}
