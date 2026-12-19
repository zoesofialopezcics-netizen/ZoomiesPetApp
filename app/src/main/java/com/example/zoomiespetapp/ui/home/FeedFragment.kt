package com.example.zoomiespetapp.ui.home

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.ui.common.keepStaggeredGridPacked
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.ui.post.CreatePostActivity
import com.example.zoomiespetapp.ui.post.PostDetailActivity
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration

class FeedFragment : Fragment(R.layout.fragment_feed) {

    private val postRepository = PostRepository()
    private var feedListener: ListenerRegistration? = null

    private lateinit var adapter: PostGridAdapter
    private lateinit var progress: ProgressBar
    private lateinit var tvEmpty: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        progress = view.findViewById(R.id.progress_feed)
        tvEmpty = view.findViewById(R.id.tv_feed_empty)

        adapter = PostGridAdapter { post ->
            startActivity(PostDetailActivity.newIntent(requireContext(), post.postId))
        }
        view.findViewById<RecyclerView>(R.id.rv_feed).apply {
            layoutManager = StaggeredGridLayoutManager(GRID_COLUMNS, StaggeredGridLayoutManager.VERTICAL)
            adapter = this@FeedFragment.adapter
            keepStaggeredGridPacked()
        }

        view.findViewById<MaterialButton>(R.id.btn_new_post).setOnClickListener {
            startActivity(Intent(requireContext(), CreatePostActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        feedListener = postRepository.listenToFeed { result ->
            progress.visibility = View.GONE
            result
                .onSuccess { posts ->
                    adapter.submitList(posts)
                    tvEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure { error ->
                    Log.w(TAG, "Feed listener failed", error)
                    Toast.makeText(requireContext(), R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onStop() {
        super.onStop()
        feedListener?.remove()
        feedListener = null
    }

    private companion object {
        const val TAG = "FeedFragment"
        const val GRID_COLUMNS = 2
    }
}
