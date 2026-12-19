package com.example.zoomiespetapp.data.model

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.Date

// One collection serves both post and tip comments; parent_type says which.
data class Comment(
    val commentId: String = "",
    val parentType: String = PARENT_POST,
    val parentId: String = "",
    val userId: String = "",
    val username: String = "",
    val content: String = "",
    val timestamp: Date? = null
) {

    fun toNewCommentMap(): Map<String, Any> = mapOf(
        FIELD_COMMENT_ID to commentId,
        FIELD_PARENT_TYPE to parentType,
        FIELD_PARENT_ID to parentId,
        FIELD_USER_ID to userId,
        FIELD_USERNAME to username,
        FIELD_CONTENT to content,
        FIELD_TIMESTAMP to FieldValue.serverTimestamp()
    )

    companion object {
        const val PARENT_POST = "post"
        const val PARENT_TIP = "tip"

        const val FIELD_COMMENT_ID = "comment_id"
        const val FIELD_PARENT_TYPE = "parent_type"
        const val FIELD_PARENT_ID = "parent_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_CONTENT = "content"
        const val FIELD_TIMESTAMP = "timestamp"

        fun fromSnapshot(doc: DocumentSnapshot): Comment? {
            if (!doc.exists()) return null
            return Comment(
                commentId = doc.id,
                parentType = doc.getString(FIELD_PARENT_TYPE) ?: PARENT_POST,
                parentId = doc.getString(FIELD_PARENT_ID).orEmpty(),
                userId = doc.getString(FIELD_USER_ID).orEmpty(),
                username = doc.getString(FIELD_USERNAME).orEmpty(),
                content = doc.getString(FIELD_CONTENT).orEmpty(),
                timestamp = doc.getTimestamp(
                    FIELD_TIMESTAMP,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDate()
            )
        }
    }
}
