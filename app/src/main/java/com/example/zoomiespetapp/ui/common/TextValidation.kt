package com.example.zoomiespetapp.ui.common

import androidx.annotation.StringRes
import com.google.android.material.textfield.TextInputLayout

// Returns the error for free-text input, or null when it is valid. Pass requiredError = null for optional fields.
@StringRes
fun validateText(
    value: String,
    maxLength: Int,
    @StringRes requiredError: Int?,
    @StringRes tooLongError: Int
): Int? = when {
    value.isBlank() && requiredError != null -> requiredError
    value.length > maxLength -> tooLongError
    else -> null
}

// Shows each field's error and reports whether all of them passed.
fun showFieldErrors(checks: List<Pair<TextInputLayout, Int?>>): Boolean {
    checks.forEach { (field, error) -> field.error = error?.let(field.context::getString) }
    return checks.all { (_, error) -> error == null }
}
