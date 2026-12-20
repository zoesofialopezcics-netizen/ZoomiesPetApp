package com.example.zoomiespetapp.ui.common

import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.example.zoomiespetapp.R
import com.google.android.material.button.MaterialButton

fun AppCompatActivity.setUpScreenHeader(@StringRes title: Int) {
    findViewById<TextView>(R.id.tv_screen_title).setText(title)
    findViewById<MaterialButton>(R.id.btn_back).setOnClickListener {
        onBackPressedDispatcher.onBackPressed()
    }
}
