package com.example.zoomiespetapp.ui.common

import android.app.Activity
import android.content.Intent

// Clears the back stack so Back can't return to a screen from the previous session state.
fun Activity.startAsNewTask(target: Class<out Activity>) {
    val intent = Intent(this, target)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    startActivity(intent)
    finish()
}
