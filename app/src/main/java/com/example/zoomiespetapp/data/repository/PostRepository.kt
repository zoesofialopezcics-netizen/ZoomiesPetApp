package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.PetPost
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

class PostRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db,
    private val commentRepository: CommentRepository = CommentRepository(db)
) {

    private val posts
        get() = db.collection(FirebaseRefs.PET_POSTS)

    private val photos
        get() = db.collection(FirebaseRefs.POST_PHOTOS)

    private val likes
        get() = db.collection(FirebaseRefs.POST_LIKES)

    fun listenToFeed(onResult: (Result<List<PetPost>>) -> Unit): ListenerRegistration =
        posts.orderBy(PetPost.FIELD_TIMESTAMP, Query.Direction.DESCENDING)
            .limit(FEED_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    onResult(Result.success(snapshot.documents.mapNotNull(PetPost::fromSnapshot)))
                }
            }

    // Sorted on the device so this query doesn't need a composite index.
    fun listenToUserPosts(uid: String, onResult: (Result<List<PetPost>>) -> Unit): ListenerRegistration =
        posts.whereEqualTo(PetPost.FIELD_USER_ID, uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    val userPosts = snapshot.documents
                        .mapNotNull(PetPost::fromSnapshot)
                        .sortedByDescending { it.timestamp }
                    onResult(Result.success(userPosts))
                }
            }

    fun listenToPost(postId: String, onResult: (Result<PetPost?>) -> Unit): ListenerRegistration =
        posts.document(postId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onResult(Result.failure(error))
            } else if (snapshot != null) {
                onResult(Result.success(PetPost.fromSnapshot(snapshot)))
            }
        }

    fun getFullPhoto(postId: String, onResult: (Result<String?>) -> Unit) {
        photos.document(postId)
            .get()
            .addOnSuccessListener { onResult(Result.success(it.getString(FIELD_PHOTO_DATA))) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // The full-size photo is stored apart from the post so feed reads stay small.
    fun createPost(post: PetPost, fullPhoto: String, onResult: (Result<String>) -> Unit) {
        val postRef = posts.document()
        val photoData = mapOf(
            PetPost.FIELD_POST_ID to postRef.id,
            PetPost.FIELD_USER_ID to post.userId,
            FIELD_PHOTO_DATA to fullPhoto
        )
        db.batch()
            .set(postRef, post.copy(postId = postRef.id).toNewPostMap())
            .set(photos.document(postRef.id), photoData)
            .commit()
            .addOnSuccessListener { onResult(Result.success(postRef.id)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun deletePost(postId: String, onResult: (Result<Unit>) -> Unit) {
        commentRepository.deleteWithComments(
            postId,
            listOf(posts.document(postId), photos.document(postId)),
            onResult
        )
    }

    // Only posts with a tagged pet carry pet_species, so older posts won't match a filter.
    fun getPostsBySpecies(species: String, onResult: (Result<List<PetPost>>) -> Unit) {
        posts.whereEqualTo(PetPost.FIELD_PET_SPECIES, species)
            .limit(SEARCH_LIMIT)
            .get()
            .addOnSuccessListener { snapshot ->
                val matches = snapshot.documents
                    .mapNotNull(PetPost::fromSnapshot)
                    .sortedByDescending { it.timestamp }
                onResult(Result.success(matches))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun isLiked(postId: String, uid: String, onResult: (Result<Boolean>) -> Unit) {
        likes.document(likeId(postId, uid))
            .get()
            .addOnSuccessListener { onResult(Result.success(it.exists())) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // A transaction keeps likes_count accurate even if the button is tapped repeatedly.
    fun setLiked(postId: String, uid: String, liked: Boolean, onResult: (Result<Unit>) -> Unit) {
        val postRef = posts.document(postId)
        val likeRef = likes.document(likeId(postId, uid))

        db.runTransaction { transaction ->
            val alreadyLiked = transaction.get(likeRef).exists()
            if (liked && !alreadyLiked) {
                transaction.set(
                    likeRef,
                    mapOf(
                        PetPost.FIELD_POST_ID to postId,
                        PetPost.FIELD_USER_ID to uid,
                        FIELD_CREATED_AT to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(postRef, PetPost.FIELD_LIKES_COUNT, FieldValue.increment(1))
            } else if (!liked && alreadyLiked) {
                transaction.delete(likeRef)
                transaction.update(postRef, PetPost.FIELD_LIKES_COUNT, FieldValue.increment(-1))
            }
            null
        }
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun likeId(postId: String, uid: String) = "${postId}_$uid"

    private companion object {
        const val FEED_LIMIT = 30L
        const val SEARCH_LIMIT = 50L
        const val FIELD_PHOTO_DATA = "photo_data"
        const val FIELD_CREATED_AT = "created_at"
    }
}
