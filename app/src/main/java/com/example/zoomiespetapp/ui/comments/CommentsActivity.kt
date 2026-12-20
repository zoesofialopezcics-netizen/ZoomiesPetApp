package com.example.zoomiespetapp.ui.comments

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Comment
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.CommentRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.ui.common.validateText
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.firestore.ListenerRegistration

class CommentsActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val commentRepository = CommentRepository()
    private var commentsListener: ListenerRegistration? = null

    private lateinit var parentType: String
    private lateinit var parentId: String
    private var username = ""

    private lateinit var adapter: CommentAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var tilComment: TextInputLayout
    private lateinit var etComment: TextInputEditText
    private lateinit var btnSend: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val id = intent.getStringExtra(EXTRA_PARENT_ID)
        val type = intent.getStringExtra(EXTRA_PARENT_TYPE)
        if (id.isNullOrBlank() || type.isNullOrBlank()) {
            finish()
            return
        }
        parentId = id
        parentType = type

        enableLightEdgeToEdge()
        setContentView(R.layout.activity_comments)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.comments_title)

        intent.getStringExtra(EXTRA_CONTEXT_TEXT)?.takeIf { it.isNotBlank() }?.let { text ->
            findViewById<TextView>(R.id.tv_comment_context).text = text
            findViewById<MaterialCardView>(R.id.card_comment_context).visibility = View.VISIBLE
        }

        tvEmpty = findViewById(R.id.tv_comments_empty)
        tilComment = findViewById(R.id.til_comment)
        etComment = findViewById(R.id.et_comment)
        btnSend = findViewById(R.id.btn_send_comment)

        adapter = CommentAdapter(authRepository.currentUser?.uid, ::confirmDelete)
        recyclerView = findViewById<RecyclerView>(R.id.rv_comments).apply {
            layoutManager = LinearLayoutManager(this@CommentsActivity)
            adapter = this@CommentsActivity.adapter
        }

        etComment.doAfterTextChanged { tilComment.error = null }
        btnSend.setOnClickListener { sendComment() }

        authRepository.currentUser?.uid?.let { uid ->
            userRepository.getUser(uid) { result -> username = result.getOrNull()?.username.orEmpty() }
        }
    }

    override fun onStart() {
        super.onStart()
        commentsListener = commentRepository.listenToComments(parentId) { result ->
            result
                .onSuccess { comments ->
                    val grew = comments.size > adapter.itemCount
                    adapter.submitList(comments) {
                        if (grew && comments.isNotEmpty()) recyclerView.scrollToPosition(comments.lastIndex)
                    }
                    tvEmpty.visibility = if (comments.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure { error ->
                    Log.w(TAG, "Comments listener failed", error)
                    Toast.makeText(this, R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onStop() {
        super.onStop()
        commentsListener?.remove()
        commentsListener = null
    }

    private fun sendComment() {
        val uid = authRepository.currentUser?.uid ?: return
        val content = etComment.text.toString().trim()
        val error = validateText(
            content,
            MAX_COMMENT_LENGTH,
            R.string.error_comment_required,
            R.string.error_comment_too_long
        )
        if (error != null) {
            tilComment.error = getString(error)
            return
        }

        val comment = Comment(
            parentType = parentType,
            parentId = parentId,
            userId = uid,
            username = username,
            content = content
        )
        btnSend.isEnabled = false
        commentRepository.addComment(comment) { result ->
            btnSend.isEnabled = true
            result
                .onSuccess { etComment.text = null }
                .onFailure { e ->
                    Log.w(TAG, "Adding comment failed", e)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun confirmDelete(comment: Comment) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_comment_title)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                commentRepository.deleteComment(comment) { result ->
                    result.onFailure { e ->
                        Log.w(TAG, "Deleting comment failed", e)
                        Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                    }
                }
            }
            .show()
    }

    companion object {
        private const val TAG = "CommentsActivity"
        private const val EXTRA_PARENT_ID = "extra_parent_id"
        private const val EXTRA_PARENT_TYPE = "extra_parent_type"
        private const val EXTRA_CONTEXT_TEXT = "extra_context_text"
        private const val MAX_COMMENT_LENGTH = 300

        fun newIntent(context: Context, parentType: String, parentId: String, contextText: String?): Intent =
            Intent(context, CommentsActivity::class.java)
                .putExtra(EXTRA_PARENT_TYPE, parentType)
                .putExtra(EXTRA_PARENT_ID, parentId)
                .putExtra(EXTRA_CONTEXT_TEXT, contextText)
    }
}
