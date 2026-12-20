package com.example.zoomiespetapp.ui.auth

import androidx.annotation.StringRes
import com.example.zoomiespetapp.R

// Each check returns the error message to show, or null when the input is valid.
object AuthValidator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_FULLNAME_LENGTH = 50

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,20}$")

    @StringRes
    fun validateFullname(fullname: String): Int? = when {
        fullname.isBlank() -> R.string.error_fullname_required
        fullname.length > MAX_FULLNAME_LENGTH -> R.string.error_fullname_too_long
        else -> null
    }

    @StringRes
    fun validateUsername(username: String): Int? = when {
        username.isBlank() -> R.string.error_username_required
        !USERNAME_REGEX.matches(username) -> R.string.error_username_invalid
        else -> null
    }

    @StringRes
    fun validateEmail(email: String): Int? = when {
        email.isBlank() -> R.string.error_email_required
        !EMAIL_REGEX.matches(email) -> R.string.error_email_invalid
        else -> null
    }

    @StringRes
    fun validateNewPassword(password: String): Int? = when {
        password.isEmpty() -> R.string.error_password_required
        password.length < MIN_PASSWORD_LENGTH -> R.string.error_password_too_short
        else -> null
    }

    // Sign-in only checks presence; the length rule belongs to account creation.
    @StringRes
    fun validateSignInPassword(password: String): Int? =
        if (password.isEmpty()) R.string.error_password_required else null

    @StringRes
    fun validatePasswordConfirmation(password: String, confirmation: String): Int? = when {
        confirmation.isEmpty() -> R.string.error_confirm_password_required
        password != confirmation -> R.string.error_passwords_do_not_match
        else -> null
    }
}
