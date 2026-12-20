package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.PetEvent
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.util.Calendar

class EventRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db
) {

    private val events
        get() = db.collection(FirebaseRefs.EVENTS)

    // Range filter and sort use the same field, so no composite index is needed.
    fun listenToUpcomingEvents(onResult: (Result<List<PetEvent>>) -> Unit): ListenerRegistration =
        events.whereGreaterThanOrEqualTo(PetEvent.FIELD_EVENT_DATE, startOfToday())
            .orderBy(PetEvent.FIELD_EVENT_DATE, Query.Direction.ASCENDING)
            .limit(EVENTS_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    onResult(Result.success(snapshot.documents.mapNotNull(PetEvent::fromSnapshot)))
                }
            }

    fun createEvent(event: PetEvent, onResult: (Result<Unit>) -> Unit) {
        val eventRef = events.document()
        eventRef.set(event.copy(eventId = eventRef.id).toNewEventMap())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun setAttending(eventId: String, uid: String, attending: Boolean, onResult: (Result<Unit>) -> Unit) {
        val change = if (attending) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
        events.document(eventId)
            .update(PetEvent.FIELD_ATTENDEE_IDS, change)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun deleteEvent(eventId: String, onResult: (Result<Unit>) -> Unit) {
        events.document(eventId)
            .delete()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun startOfToday(): Timestamp {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return Timestamp(calendar.time)
    }

    private companion object {
        const val EVENTS_LIMIT = 50L
    }
}
