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
    val mediaType: String = MEDIA_PHOTO,
    val photoThumb: String = "",
    val photoRatio: Double = 1.0,
    val videoDurationMs: Long = 0L,
    val videoChunkCount: Int = 0,
    val videoMimeType: String = "",
    val likesCount: Long = 0,
    val commentsCount: Long = 0,
    val timestamp: Date? = null
) {

    val isVideo: Boolean
        get() = mediaType == MEDIA_VIDEO

    fun toNewPostMap(): Map<String, Any> = buildMap {
        put(FIELD_POST_ID, postId)
        put(FIELD_USER_ID, userId)
        put(FIELD_USERNAME, username)
        put(FIELD_PET_ID, petId)
        put(FIELD_PET_NAME, petName)
        put(FIELD_PET_SPECIES, petSpecies)
        put(FIELD_DESCRIPTION, description)
        put(FIELD_MEDIA_TYPE, mediaType)
        put(FIELD_PHOTO_THUMB, photoThumb)
        put(FIELD_PHOTO_RATIO, photoRatio)
        if (isVideo) {
            put(FIELD_VIDEO_DURATION_MS, videoDurationMs)
            put(FIELD_VIDEO_CHUNK_COUNT, videoChunkCount)
            put(FIELD_VIDEO_MIME_TYPE, videoMimeType)
        }
        put(FIELD_LIKES_COUNT, 0L)
        put(FIELD_COMMENTS_COUNT, 0L)
        put(FIELD_TIMESTAMP, FieldValue.serverTimestamp())
    }

    companion object {
        const val FIELD_POST_ID = "post_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_PET_ID = "pet_id"
        const val FIELD_PET_NAME = "pet_name"
        const val FIELD_PET_SPECIES = "pet_species"
        const val FIELD_DESCRIPTION = "description"
        const val FIELD_MEDIA_TYPE = "media_type"
        const val FIELD_PHOTO_THUMB = "photo_thumb"
        const val FIELD_PHOTO_RATIO = "photo_ratio"
        const val FIELD_VIDEO_DURATION_MS = "video_duration_ms"
        const val FIELD_VIDEO_CHUNK_COUNT = "video_chunk_count"
        const val FIELD_VIDEO_MIME_TYPE = "video_mime_type"
        const val FIELD_LIKES_COUNT = "likes_count"
        const val FIELD_COMMENTS_COUNT = "comments_count"
        const val FIELD_TIMESTAMP = "timestamp"

        const val MEDIA_PHOTO = "photo"
        const val MEDIA_VIDEO = "video"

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
                mediaType = doc.getString(FIELD_MEDIA_TYPE) ?: MEDIA_PHOTO,
                photoThumb = doc.getString(FIELD_PHOTO_THUMB).orEmpty(),
                photoRatio = doc.getDouble(FIELD_PHOTO_RATIO) ?: 1.0,
                videoDurationMs = doc.getLong(FIELD_VIDEO_DURATION_MS) ?: 0L,
                videoChunkCount = (doc.getLong(FIELD_VIDEO_CHUNK_COUNT) ?: 0L).toInt(),
                videoMimeType = doc.getString(FIELD_VIDEO_MIME_TYPE).orEmpty(),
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
