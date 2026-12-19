package com.example.zoomiespetapp.data.model

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.Date

data class Tip(
    val tipId: String = "",
    val userId: String = "",
    val username: String = "",
    val type: String = TYPE_TIP,
    val content: String = "",
    val commentsCount: Long = 0,
    val timestamp: Date? = null
) {

    val isQuestion: Boolean
        get() = type == TYPE_QUESTION

    fun toNewTipMap(): Map<String, Any> = mapOf(
        FIELD_TIP_ID to tipId,
        FIELD_USER_ID to userId,
        FIELD_USERNAME to username,
        FIELD_TYPE to type,
        FIELD_CONTENT to content,
        FIELD_COMMENTS_COUNT to 0L,
        FIELD_TIMESTAMP to FieldValue.serverTimestamp()
    )

    companion object {
        const val TYPE_TIP = "tip"
        const val TYPE_QUESTION = "question"

        const val FIELD_TIP_ID = "tip_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_TYPE = "type"
        const val FIELD_CONTENT = "content"
        const val FIELD_COMMENTS_COUNT = "comments_count"
        const val FIELD_TIMESTAMP = "timestamp"

        fun fromSnapshot(doc: DocumentSnapshot): Tip? {
            if (!doc.exists()) return null
            return Tip(
                tipId = doc.id,
                userId = doc.getString(FIELD_USER_ID).orEmpty(),
                username = doc.getString(FIELD_USERNAME).orEmpty(),
                type = doc.getString(FIELD_TYPE) ?: TYPE_TIP,
                content = doc.getString(FIELD_CONTENT).orEmpty(),
                commentsCount = doc.getLong(FIELD_COMMENTS_COUNT) ?: 0,
                timestamp = doc.getTimestamp(
                    FIELD_TIMESTAMP,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDate()
            )
        }
    }
}
