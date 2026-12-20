package com.example.zoomiespetapp.ui.profile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.ui.common.keepStaggeredGridPacked
import com.example.zoomiespetapp.data.model.User
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.ui.common.usernameHandle
import com.example.zoomiespetapp.ui.home.PostGridAdapter
import com.example.zoomiespetapp.ui.post.PostDetailActivity
import com.google.firebase.firestore.ListenerRegistration

// Read-only profile of any account, opened from search or a post.
class UserProfileActivity : AppCompatActivity() {

    private val userRepository = UserRepository()
    private val petRepository = PetRepository()
    private val postRepository = PostRepository()
    private var postsListener: ListenerRegistration? = null

    private lateinit var userId: String
    private lateinit var adapter: PostGridAdapter
    private lateinit var tvUsername: TextView
    private lateinit var tvFullname: TextView
    private lateinit var tvPets: TextView
    private lateinit var tvBio: TextView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val id = intent.getStringExtra(EXTRA_USER_ID)
        if (id.isNullOrBlank()) {
            finish()
            return
        }
        userId = id

        enableLightEdgeToEdge()
        setContentView(R.layout.activity_user_profile)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.profile_title)

        tvUsername = findViewById(R.id.tv_profile_username)
        tvFullname = findViewById(R.id.tv_profile_fullname)
        tvPets = findViewById(R.id.tv_profile_pets)
        tvBio = findViewById(R.id.tv_profile_bio)
        tvEmpty = findViewById(R.id.tv_profile_empty)

        adapter = PostGridAdapter { post -> startActivity(PostDetailActivity.newIntent(this, post.postId)) }
        findViewById<RecyclerView>(R.id.rv_profile_posts).apply {
            layoutManager = StaggeredGridLayoutManager(GRID_COLUMNS, StaggeredGridLayoutManager.VERTICAL)
            adapter = this@UserProfileActivity.adapter
            keepStaggeredGridPacked()
        }

        loadProfile()
    }

    override fun onStart() {
        super.onStart()
        postsListener = postRepository.listenToUserPosts(userId) { result ->
            result
                .onSuccess { posts ->
                    adapter.submitList(posts)
                    tvEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure { Log.w(TAG, "Profile posts listener failed", it) }
        }
    }

    override fun onStop() {
        super.onStop()
        postsListener?.remove()
        postsListener = null
    }

    private fun loadProfile() {
        userRepository.getUser(userId) { result ->
            result
                .onSuccess { user ->
                    if (user == null) {
                        Toast.makeText(this, R.string.error_user_not_found, Toast.LENGTH_LONG).show()
                        finish()
                    } else {
                        showProfile(user)
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Profile load failed", error)
                    Toast.makeText(this, R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }

        petRepository.getUserPets(userId) { result ->
            result
                .onSuccess { pets ->
                    tvPets.text = if (pets.isEmpty()) {
                        getString(R.string.account_no_pets)
                    } else {
                        pets.joinToString(" · ") { it.name }
                    }
                }
                .onFailure { Log.w(TAG, "Profile pets load failed", it) }
        }
    }

    private fun showProfile(user: User) {
        tvUsername.text = usernameHandle(user.username)
        tvFullname.text = user.fullname
        tvBio.text = user.bio
        tvBio.visibility = if (user.bio.isBlank()) View.GONE else View.VISIBLE
    }

    companion object {
        private const val TAG = "UserProfileActivity"
        private const val EXTRA_USER_ID = "extra_user_id"
        private const val GRID_COLUMNS = 2

        fun newIntent(context: Context, userId: String): Intent =
            Intent(context, UserProfileActivity::class.java).putExtra(EXTRA_USER_ID, userId)
    }
}
