package com.example.zoomiespetapp.ui.auth

import android.app.Activity
import android.os.CancellationSignal
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.User
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

// Shows the welcome or error toast for a Google sign-in and reports whether the user is now signed in.
fun Activity.showGoogleSignInOutcome(result: GoogleSignInResult): Boolean = when (result) {
    is GoogleSignInResult.Success -> {
        val message = if (result.isNewAccount) R.string.message_welcome_new else R.string.message_welcome_back
        Toast.makeText(this, getString(message, result.user.username), Toast.LENGTH_SHORT).show()
        true
    }
    is GoogleSignInResult.Failure -> {
        Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
        false
    }
    GoogleSignInResult.Cancelled -> false
}

sealed class GoogleSignInResult {
    data class Success(val user: User, val isNewAccount: Boolean) : GoogleSignInResult()
    object Cancelled : GoogleSignInResult()
    data class Failure(@StringRes val message: Int) : GoogleSignInResult()
}

// Shared by the sign-in and sign-up screens: shows Google's account sheet, signs in to Firebase,
// and creates a tbl_users profile the first time someone uses Google.
class GoogleSignInHelper(
    private val activity: Activity,
    private val authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) {

    private val credentialManager = CredentialManager.create(activity)

    fun signIn(onResult: (GoogleSignInResult) -> Unit) {
        val googleOption = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        credentialManager.getCredentialAsync(
            activity,
            request,
            CancellationSignal(),
            ContextCompat.getMainExecutor(activity),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) = handleCredential(result, onResult)
                override fun onError(e: GetCredentialException) = onResult(mapCredentialError(e))
            }
        )
    }

    private fun handleCredential(response: GetCredentialResponse, onResult: (GoogleSignInResult) -> Unit) {
        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Log.w(TAG, "Unexpected credential type: ${credential.type}")
            onResult(GoogleSignInResult.Failure(R.string.error_google_failed))
            return
        }

        val googleCredential = try {
            GoogleIdTokenCredential.createFrom(credential.data)
        } catch (e: Exception) {
            Log.w(TAG, "Google ID token could not be read", e)
            onResult(GoogleSignInResult.Failure(R.string.error_google_failed))
            return
        }

        authRepository.signInWithGoogle(googleCredential.idToken) { result ->
            result
                .onSuccess { firebaseUser -> loadOrCreateProfile(firebaseUser, googleCredential, onResult) }
                .onFailure { error ->
                    Log.w(TAG, "Firebase Google sign-in failed", error)
                    onResult(GoogleSignInResult.Failure(AuthErrorMapper.messageFor(error)))
                }
        }
    }

    private fun loadOrCreateProfile(
        firebaseUser: FirebaseUser,
        googleCredential: GoogleIdTokenCredential,
        onResult: (GoogleSignInResult) -> Unit
    ) {
        userRepository.getUser(firebaseUser.uid) { result ->
            result
                .onSuccess { existing ->
                    if (existing != null) {
                        onResult(GoogleSignInResult.Success(existing, isNewAccount = false))
                    } else {
                        val email = firebaseUser.email ?: googleCredential.id
                        val base = baseUsername(email, googleCredential.displayName.orEmpty())
                        pickUsername(base, attempt = 0) { username ->
                            if (username == null) {
                                failAndSignOut(R.string.error_profile_save_failed, onResult)
                            } else {
                                createProfile(firebaseUser, googleCredential, email, username, onResult)
                            }
                        }
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Profile lookup failed", error)
                    failAndSignOut(R.string.error_generic, onResult)
                }
        }
    }

    // Tries the plain username first, then a few with a random number added.
    private fun pickUsername(base: String, attempt: Int, onPicked: (String?) -> Unit) {
        if (attempt > MAX_USERNAME_ATTEMPTS) {
            onPicked(null)
            return
        }
        val candidate = if (attempt == 0) base else base + (100..9999).random()
        userRepository.isUsernameTaken(candidate) { result ->
            result
                .onSuccess { taken -> if (taken) pickUsername(base, attempt + 1, onPicked) else onPicked(candidate) }
                .onFailure { error ->
                    Log.w(TAG, "Username check failed", error)
                    onPicked(null)
                }
        }
    }

    private fun createProfile(
        firebaseUser: FirebaseUser,
        googleCredential: GoogleIdTokenCredential,
        email: String,
        username: String,
        onResult: (GoogleSignInResult) -> Unit
    ) {
        val user = User(
            userId = firebaseUser.uid,
            username = username,
            fullname = googleCredential.displayName?.take(AuthValidator.MAX_FULLNAME_LENGTH) ?: username,
            email = email
        )
        userRepository.createProfile(user) { result ->
            result
                .onSuccess { onResult(GoogleSignInResult.Success(user, isNewAccount = true)) }
                .onFailure { error ->
                    Log.w(TAG, "Saving Google profile failed", error)
                    failAndSignOut(R.string.error_profile_save_failed, onResult)
                }
        }
    }

    // Without a profile the app can't show the account, so the sign-in is undone and can be retried.
    private fun failAndSignOut(@StringRes message: Int, onResult: (GoogleSignInResult) -> Unit) {
        authRepository.signOut()
        onResult(GoogleSignInResult.Failure(message))
    }

    private fun mapCredentialError(e: GetCredentialException): GoogleSignInResult {
        Log.w(TAG, "Credential Manager error: ${e.type}", e)
        return when (e) {
            is GetCredentialCancellationException -> GoogleSignInResult.Cancelled
            is NoCredentialException -> GoogleSignInResult.Failure(R.string.error_google_no_account)
            is GetCredentialProviderConfigurationException -> GoogleSignInResult.Failure(R.string.error_google_unavailable)
            else -> GoogleSignInResult.Failure(R.string.error_google_failed)
        }
    }

    companion object {
        private const val TAG = "GoogleSignInHelper"
        private const val MAX_USERNAME_ATTEMPTS = 5
        private const val MAX_BASE_LENGTH = 16

        // Turns "Juan.Dela-Cruz@gmail.com" into "juan.delacruz" so it passes the username rules.
        fun baseUsername(email: String, displayName: String): String {
            val source = email.substringBefore('@').ifBlank { displayName }
            val cleaned = source.lowercase(Locale.ROOT)
                .filter { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '_' }
                .trim('.')
                .take(MAX_BASE_LENGTH)
            return if (cleaned.length >= 3) cleaned else (cleaned + "pet").take(MAX_BASE_LENGTH)
        }
    }
}
