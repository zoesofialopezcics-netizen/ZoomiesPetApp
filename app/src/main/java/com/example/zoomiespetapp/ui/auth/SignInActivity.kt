package com.example.zoomiespetapp.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.startAsNewTask
import com.example.zoomiespetapp.ui.home.HomeActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuthInvalidUserException

class SignInActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()

    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var btnSignIn: MaterialButton
    private lateinit var btnGoogle: MaterialButton
    private val googleSignInHelper by lazy { GoogleSignInHelper(this) }
    private lateinit var tvForgotPassword: TextView
    private lateinit var tvGoToSignUp: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (authRepository.isSignedIn()) {
            openHome()
            return
        }

        enableLightEdgeToEdge()
        setContentView(R.layout.activity_sign_in)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()

        tilEmail = findViewById(R.id.til_email)
        tilPassword = findViewById(R.id.til_password)
        etEmail = findViewById(R.id.et_email)
        etPassword = findViewById(R.id.et_password)
        btnSignIn = findViewById(R.id.btn_sign_in)
        tvForgotPassword = findViewById(R.id.tv_forgot_password)
        tvGoToSignUp = findViewById(R.id.tv_go_to_sign_up)
        progress = findViewById(R.id.progress_sign_in)

        etEmail.doAfterTextChanged { tilEmail.error = null }
        etPassword.doAfterTextChanged { tilPassword.error = null }
        etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptSignIn()
                true
            } else {
                false
            }
        }

        btnGoogle = findViewById(R.id.btn_google)
        btnGoogle.setOnClickListener { continueWithGoogle() }
        btnSignIn.setOnClickListener { attemptSignIn() }
        tvForgotPassword.setOnClickListener { sendPasswordReset() }
        tvGoToSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
        }
    }

    private fun attemptSignIn() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        val emailError = AuthValidator.validateEmail(email)
        val passwordError = AuthValidator.validateSignInPassword(password)
        tilEmail.error = emailError?.let(::getString)
        tilPassword.error = passwordError?.let(::getString)
        if (emailError != null || passwordError != null) return

        setLoading(true)
        authRepository.signIn(email, password) { result ->
            result
                .onSuccess { user -> greetAndOpenHome(user.uid) }
                .onFailure { error ->
                    setLoading(false)
                    showError(error)
                }
        }
    }

    private fun greetAndOpenHome(uid: String) {
        userRepository.getUser(uid) { result ->
            val username = result.getOrNull()?.username
            val message = if (username.isNullOrBlank()) {
                getString(R.string.message_signed_in)
            } else {
                getString(R.string.message_welcome_back, username)
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            openHome()
        }
    }

    private fun sendPasswordReset() {
        val email = etEmail.text.toString().trim()
        val emailError = AuthValidator.validateEmail(email)
        tilEmail.error = emailError?.let(::getString)
        if (emailError != null) {
            etEmail.requestFocus()
            return
        }

        setLoading(true)
        authRepository.sendPasswordReset(email) { result ->
            setLoading(false)
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_reset_sent, Toast.LENGTH_LONG).show()
                }
                .onFailure { error ->
                    // Unknown emails get the same message so the reset form can't reveal accounts.
                    if (error is FirebaseAuthInvalidUserException) {
                        Toast.makeText(this, R.string.message_reset_sent, Toast.LENGTH_LONG).show()
                    } else {
                        showError(error)
                    }
                }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        progress.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnSignIn.isEnabled = !isLoading
        btnGoogle.isEnabled = !isLoading
        tvForgotPassword.isEnabled = !isLoading
        tvGoToSignUp.isEnabled = !isLoading
        etEmail.isEnabled = !isLoading
        etPassword.isEnabled = !isLoading
    }

    private fun showError(error: Throwable) {
        Log.w(TAG, "Sign-in request failed", error)
        Toast.makeText(this, AuthErrorMapper.messageFor(error), Toast.LENGTH_LONG).show()
    }

    private fun continueWithGoogle() {
        setLoading(true)
        googleSignInHelper.signIn { result ->
            if (showGoogleSignInOutcome(result)) openHome() else setLoading(false)
        }
    }

    private fun openHome() {
        startAsNewTask(HomeActivity::class.java)
    }

    private companion object {
        const val TAG = "SignInActivity"
    }
}
