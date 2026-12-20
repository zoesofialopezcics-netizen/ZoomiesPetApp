package com.example.zoomiespetapp.ui.tips

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Tip
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.TipRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.ui.common.validateText
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class TipEditorActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val tipRepository = TipRepository()
    private var username = ""

    private lateinit var toggleType: MaterialButtonToggleGroup
    private lateinit var tilContent: TextInputLayout
    private lateinit var etContent: TextInputEditText
    private lateinit var btnPost: MaterialButton
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_tip_editor)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.tip_editor_title)

        toggleType = findViewById(R.id.toggle_tip_type)
        tilContent = findViewById(R.id.til_tip_content)
        etContent = findViewById(R.id.et_tip_content)
        btnPost = findViewById(R.id.btn_post_tip)
        progress = findViewById(R.id.progress_tip_editor)

        etContent.doAfterTextChanged { tilContent.error = null }
        btnPost.setOnClickListener { postTip() }

        authRepository.currentUser?.uid?.let { uid ->
            userRepository.getUser(uid) { result -> username = result.getOrNull()?.username.orEmpty() }
        }
    }

    private fun postTip() {
        val uid = authRepository.currentUser?.uid ?: return
        val content = etContent.text.toString().trim()
        val error = validateText(content, MAX_CONTENT, R.string.error_tip_required, R.string.error_tip_too_long)
        if (error != null) {
            tilContent.error = getString(error)
            return
        }

        val type = if (toggleType.checkedButtonId == R.id.btn_type_question) Tip.TYPE_QUESTION else Tip.TYPE_TIP
        val tip = Tip(userId = uid, username = username, type = type, content = content)

        setLoading(true)
        tipRepository.createTip(tip) { result ->
            setLoading(false)
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_tip_posted, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { e ->
                    Log.w(TAG, "Posting tip failed", e)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun setLoading(loading: Boolean) {
        btnPost.isEnabled = !loading
        progress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private companion object {
        const val TAG = "TipEditorActivity"
        const val MAX_CONTENT = 500
    }
}
