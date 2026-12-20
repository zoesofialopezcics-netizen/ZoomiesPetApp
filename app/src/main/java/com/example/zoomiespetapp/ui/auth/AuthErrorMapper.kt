package com.example.zoomiespetapp.ui.auth

import androidx.annotation.StringRes
import com.example.zoomiespetapp.R
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

object AuthErrorMapper {

    // Wrong email and wrong password share one message so accounts can't be probed.
    @StringRes
    fun messageFor(error: Throwable): Int = when (error) {
        is FirebaseAuthUserCollisionException -> R.string.error_email_in_use
        is FirebaseAuthWeakPasswordException -> R.string.error_password_weak
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> R.string.error_invalid_login
        is FirebaseNetworkException -> R.string.error_network
        is FirebaseTooManyRequestsException -> R.string.error_too_many_requests
        else -> R.string.error_generic
    }
}
