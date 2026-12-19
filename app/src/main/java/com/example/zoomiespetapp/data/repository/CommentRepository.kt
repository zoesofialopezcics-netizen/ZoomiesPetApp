package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.Comment
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class CommentRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db
) {

    private val comments
        get() = db.collection(FirebaseRefs.COMMENTS)

    // Sorted on the device so this query doesn't need a composite index.
    fun listenToComments(parentId: String, onResult: (Result<List<Comment>>) -> Unit): ListenerRegistration =
        comments.whereEqualTo(Comment.FIELD_PARENT_ID, parentId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    val sorted = snapshot.documents
                        .mapNotNull(Comment::fromSnapshot)
                        .sortedBy { it.timestamp }
                    onResult(Result.success(sorted))
                }
            }

    // comments_count on the post or tip is kept in step inside the same batch.
    fun addComment(comment: Comment, onResult: (Result<Unit>) -> Unit) {
        val commentRef = comments.document()
        db.batch()
            .set(commentRef, comment.copy(commentId = commentRef.id).toNewCommentMap())
            .update(parentRef(comment), FIELD_COMMENTS_COUNT, FieldValue.increment(1))
            .commit()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun deleteComment(comment: Comment, onResult: (Result<Unit>) -> Unit) {
        db.batch()
            .delete(comments.document(comment.commentId))
            .update(parentRef(comment), FIELD_COMMENTS_COUNT, FieldValue.increment(-1))
            .commit()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // Deletes the given documents together with every comment left under parentId.
    fun deleteWithComments(parentId: String, documents: List<DocumentReference>, onResult: (Result<Unit>) -> Unit) {
        comments.whereEqualTo(Comment.FIELD_PARENT_ID, parentId)
            .get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                documents.forEach { batch.delete(it) }
                snapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnSuccessListener { onResult(Result.success(Unit)) }
                    .addOnFailureListener { onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun parentRef(comment: Comment): DocumentReference {
        val collection = if (comment.parentType == Comment.PARENT_TIP) FirebaseRefs.TIPS else FirebaseRefs.PET_POSTS
        return db.collection(collection).document(comment.parentId)
    }

    private companion object {
        const val FIELD_COMMENTS_COUNT = "comments_count"
    }
}
