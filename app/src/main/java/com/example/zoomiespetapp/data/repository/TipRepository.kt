package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.Tip
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

class TipRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db,
    private val commentRepository: CommentRepository = CommentRepository(db)
) {

    private val tips
        get() = db.collection(FirebaseRefs.TIPS)

    fun listenToTips(onResult: (Result<List<Tip>>) -> Unit): ListenerRegistration =
        tips.orderBy(Tip.FIELD_TIMESTAMP, Query.Direction.DESCENDING)
            .limit(TIPS_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    onResult(Result.success(snapshot.documents.mapNotNull(Tip::fromSnapshot)))
                }
            }

    fun createTip(tip: Tip, onResult: (Result<Unit>) -> Unit) {
        val tipRef = tips.document()
        tipRef.set(tip.copy(tipId = tipRef.id).toNewTipMap())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun deleteTip(tipId: String, onResult: (Result<Unit>) -> Unit) {
        commentRepository.deleteWithComments(tipId, listOf(tips.document(tipId)), onResult)
    }

    private companion object {
        const val TIPS_LIMIT = 50L
    }
}
