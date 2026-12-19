package com.example.zoomiespetapp.ui.common

import android.content.Context
import com.example.zoomiespetapp.R
import java.text.DateFormat
import java.util.Date

fun Context.usernameHandle(username: String): String =
    getString(R.string.username_handle, username.ifBlank { getString(R.string.unknown_user) })

fun formatDateTime(date: Date): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)
