package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseRefs.auth
) {

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun isSignedIn(): Boolean = auth.currentUser != null

    fun signUp(email: String, password: String, onResult: (Result<FirebaseUser>) -> Unit) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { onResult(it.toUserResult()) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun signIn(email: String, password: String, onResult: (Result<FirebaseUser>) -> Unit) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { onResult(it.toUserResult()) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // The ID token comes from Credential Manager's Google sign-in sheet.
    fun signInWithGoogle(idToken: String, onResult: (Result<FirebaseUser>) -> Unit) {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .addOnSuccessListener { onResult(it.toUserResult()) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun sendPasswordReset(email: String, onResult: (Result<Unit>) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // Used to roll back a sign-up when the profile document could not be saved.
    fun deleteCurrentUser(onComplete: () -> Unit) {
        val user = auth.currentUser
        if (user == null) {
            onComplete()
            return
        }
        user.delete().addOnCompleteListener {
            auth.signOut()
            onComplete()
        }
    }

    fun signOut() {
        auth.signOut()
    }

    private fun AuthResult.toUserResult(): Result<FirebaseUser> {
        val user = user ?: return Result.failure(IllegalStateException("Auth result has no user"))
        return Result.success(user)
    }
}
