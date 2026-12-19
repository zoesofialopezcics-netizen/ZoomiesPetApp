package com.example.zoomiespetapp.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.Date

data class PetEvent(
    val eventId: String = "",
    val userId: String = "",
    val username: String = "",
    val title: String = "",
    val category: String = "",
    val location: String = "",
    val details: String = "",
    val eventDate: Date? = null,
    val attendeeIds: List<String> = emptyList()
) {

    fun isAttendedBy(uid: String?): Boolean = uid != null && uid in attendeeIds

    // The organizer is added as the first attendee.
    fun toNewEventMap(): Map<String, Any> = mapOf(
        FIELD_EVENT_ID to eventId,
        FIELD_USER_ID to userId,
        FIELD_USERNAME to username,
        FIELD_TITLE to title,
        FIELD_CATEGORY to category,
        FIELD_LOCATION to location,
        FIELD_DETAILS to details,
        FIELD_EVENT_DATE to Timestamp(requireNotNull(eventDate)),
        FIELD_ATTENDEE_IDS to listOf(userId),
        FIELD_CREATED_AT to FieldValue.serverTimestamp()
    )

    companion object {
        const val FIELD_EVENT_ID = "event_id"
        const val FIELD_USER_ID = "user_id"
        const val FIELD_USERNAME = "username"
        const val FIELD_TITLE = "title"
        const val FIELD_CATEGORY = "category"
        const val FIELD_LOCATION = "location"
        const val FIELD_DETAILS = "details"
        const val FIELD_EVENT_DATE = "event_date"
        const val FIELD_ATTENDEE_IDS = "attendee_ids"
        const val FIELD_CREATED_AT = "created_at"

        fun fromSnapshot(doc: DocumentSnapshot): PetEvent? {
            if (!doc.exists()) return null
            return PetEvent(
                eventId = doc.id,
                userId = doc.getString(FIELD_USER_ID).orEmpty(),
                username = doc.getString(FIELD_USERNAME).orEmpty(),
                title = doc.getString(FIELD_TITLE).orEmpty(),
                category = doc.getString(FIELD_CATEGORY).orEmpty(),
                location = doc.getString(FIELD_LOCATION).orEmpty(),
                details = doc.getString(FIELD_DETAILS).orEmpty(),
                eventDate = doc.getTimestamp(FIELD_EVENT_DATE)?.toDate(),
                attendeeIds = (doc.get(FIELD_ATTENDEE_IDS) as? List<*>)?.filterIsInstance<String>().orEmpty()
            )
        }
    }
}
