package com.example.zoomiespetapp.ui.auth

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
import com.example.zoomiespetapp.data.model.User
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.startAsNewTask
import com.example.zoomiespetapp.ui.home.HomeActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser

class SignUpActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()

    private lateinit var tilFullname: TextInputLayout
    private lateinit var tilUsername: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var tilConfirmPassword: TextInputLayout
    private lateinit var etFullname: TextInputEditText
    private lateinit var etUsername: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etConfirmPassword: TextInputEditText
    private lateinit var btnSignUp: MaterialButton
    private lateinit var btnGoogle: MaterialButton
    private val googleSignInHelper by lazy { GoogleSignInHelper(this) }
    private lateinit var tvGoToSignIn: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_sign_up)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()

        tilFullname = findViewById(R.id.til_fullname)
        tilUsername = findViewById(R.id.til_username)
        tilEmail = findViewById(R.id.til_email)
        tilPassword = findViewById(R.id.til_password)
        tilConfirmPassword = findViewById(R.id.til_confirm_password)
        etFullname = findViewById(R.id.et_fullname)
        etUsername = findViewById(R.id.et_username)
        etEmail = findViewById(R.id.et_email)
        etPassword = findViewById(R.id.et_password)
        etConfirmPassword = findViewById(R.id.et_confirm_password)
        btnSignUp = findViewById(R.id.btn_sign_up)
        tvGoToSignIn = findViewById(R.id.tv_go_to_sign_in)
        progress = findViewById(R.id.progress_sign_up)

        clearErrorOnEdit(etFullname, tilFullname)
        clearErrorOnEdit(etUsername, tilUsername)
        clearErrorOnEdit(etEmail, tilEmail)
        clearErrorOnEdit(etPassword, tilPassword)
        clearErrorOnEdit(etConfirmPassword, tilConfirmPassword)

        etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptSignUp()
                true
            } else {
                false
            }
        }

        btnGoogle = findViewById(R.id.btn_google)
        btnGoogle.setOnClickListener { continueWithGoogle() }
        btnSignUp.setOnClickListener { attemptSignUp() }
        tvGoToSignIn.setOnClickListener { finish() }
    }

    private fun attemptSignUp() {
        val fullname = etFullname.text.toString().trim()
        val username = etUsername.text.toString().trim().lowercase()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmation = etConfirmPassword.text.toString()

        val checks = listOf(
            tilFullname to AuthValidator.validateFullname(fullname),
            tilUsername to AuthValidator.validateUsername(username),
            tilEmail to AuthValidator.validateEmail(email),
            tilPassword to AuthValidator.validateNewPassword(password),
            tilConfirmPassword to AuthValidator.validatePasswordConfirmation(password, confirmation)
        )
        checks.forEach { (field, error) -> field.error = error?.let(::getString) }
        if (checks.any { (_, error) -> error != null }) return

        setLoading(true)
        authRepository.signUp(email, password) { result ->
            result
                .onSuccess { firebaseUser -> saveProfile(firebaseUser, fullname, username, email) }
                .onFailure { error ->
                    setLoading(false)
                    if (error is FirebaseAuthUserCollisionException) {
                        tilEmail.error = getString(R.string.error_email_in_use)
                    } else {
                        showError(error, AuthErrorMapper.messageFor(error))
                    }
                }
        }
    }

    private fun saveProfile(firebaseUser: FirebaseUser, fullname: String, username: String, email: String) {
        val user = User(
            userId = firebaseUser.uid,
            username = username,
            fullname = fullname,
            email = email
        )

        userRepository.createProfile(user) { result ->
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_account_created, Toast.LENGTH_SHORT).show()
                    openHome()
                }
                .onFailure { error ->
                    // Without a profile document the account is unusable, so undo it and let the user retry.
                    authRepository.deleteCurrentUser {
                        setLoading(false)
                        showError(error, R.string.error_profile_save_failed)
                    }
                }
        }
    }

    private fun clearErrorOnEdit(editText: TextInputEditText, layout: TextInputLayout) {
        editText.doAfterTextChanged { layout.error = null }
    }

    private fun setLoading(isLoading: Boolean) {
        progress.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnSignUp.isEnabled = !isLoading
        btnGoogle.isEnabled = !isLoading
        tvGoToSignIn.isEnabled = !isLoading
        listOf(etFullname, etUsername, etEmail, etPassword, etConfirmPassword)
            .forEach { it.isEnabled = !isLoading }
    }

    private fun showError(error: Throwable, messageRes: Int) {
        Log.w(TAG, "Sign-up request failed", error)
        Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show()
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
        const val TAG = "SignUpActivity"
    }
}
