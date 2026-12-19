package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class UserRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db
) {

    private val users
        get() = db.collection(FirebaseRefs.USERS)

    // The document id is the Auth uid so security rules can match on request.auth.uid.
    fun createProfile(user: User, onResult: (Result<Unit>) -> Unit) {
        val data = user.toMap() + (User.FIELD_CREATED_AT to FieldValue.serverTimestamp())
        users.document(user.userId)
            .set(data)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // Prefix match: usernames are stored lowercase, and \uf8ff sorts after every normal character.
    fun searchByUsername(prefix: String, onResult: (Result<List<User>>) -> Unit) {
        users.orderBy(User.FIELD_USERNAME)
            .startAt(prefix)
            .endAt(prefix + "\uf8ff")
            .limit(SEARCH_LIMIT)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(Result.success(snapshot.documents.mapNotNull(User::fromSnapshot)))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun isUsernameTaken(username: String, onResult: (Result<Boolean>) -> Unit) {
        users.whereEqualTo(User.FIELD_USERNAME, username)
            .limit(1)
            .get()
            .addOnSuccessListener { onResult(Result.success(!it.isEmpty)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun getUser(uid: String, onResult: (Result<User?>) -> Unit) {
        users.document(uid)
            .get()
            .addOnSuccessListener { onResult(Result.success(User.fromSnapshot(it))) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private companion object {
        const val SEARCH_LIMIT = 20L
    }
}
