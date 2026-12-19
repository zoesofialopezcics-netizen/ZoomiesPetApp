package com.example.zoomiespetapp.ui.common

import android.content.Context
import com.example.zoomiespetapp.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun Context.usernameHandle(username: String): String =
    getString(R.string.username_handle, username.ifBlank { getString(R.string.unknown_user) })

fun formatDateTime(date: Date): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) + 500L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
