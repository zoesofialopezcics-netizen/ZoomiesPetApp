package com.example.zoomiespetapp.ui.home

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.ui.common.keepStaggeredGridPacked
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.pets.PetSpecies
import com.example.zoomiespetapp.ui.post.PostDetailActivity
import com.example.zoomiespetapp.ui.profile.UserAdapter
import com.example.zoomiespetapp.ui.profile.UserProfileActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import java.util.Locale

// Typing searches accounts by username; picking a pet type shows posts tagged with that species.
class SearchFragment : Fragment(R.layout.fragment_search) {

    private val userRepository = UserRepository()
    private val postRepository = PostRepository()
    private val handler = Handler(Looper.getMainLooper())
    private var pendingSearch: Runnable? = null

    // Responses from an older search are dropped when a newer one has started.
    private var searchGeneration = 0

    private lateinit var etSearch: TextInputEditText
    private lateinit var chipsSpecies: ChipGroup
    private lateinit var rvAccounts: RecyclerView
    private lateinit var rvPosts: RecyclerView
    private lateinit var tvMessage: TextView
    private lateinit var progress: ProgressBar
    private lateinit var userAdapter: UserAdapter
    private lateinit var postAdapter: PostGridAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etSearch = view.findViewById(R.id.et_search)
        chipsSpecies = view.findViewById(R.id.chips_species)
        rvAccounts = view.findViewById(R.id.rv_search_accounts)
        rvPosts = view.findViewById(R.id.rv_search_posts)
        tvMessage = view.findViewById(R.id.tv_search_message)
        progress = view.findViewById(R.id.progress_search)

        userAdapter = UserAdapter { user ->
            startActivity(UserProfileActivity.newIntent(requireContext(), user.userId))
        }
        rvAccounts.layoutManager = LinearLayoutManager(requireContext())
        rvAccounts.adapter = userAdapter

        postAdapter = PostGridAdapter { post ->
            startActivity(PostDetailActivity.newIntent(requireContext(), post.postId))
        }
        rvPosts.layoutManager = StaggeredGridLayoutManager(GRID_COLUMNS, StaggeredGridLayoutManager.VERTICAL)
        rvPosts.adapter = postAdapter
        rvPosts.keepStaggeredGridPacked()

        resources.getStringArray(R.array.pet_species).forEach { species ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = species
                tag = PetSpecies.toStored(species)
                isCheckable = true
            }
            chipsSpecies.addView(chip)
        }

        chipsSpecies.setOnCheckedStateChangeListener { group, checkedIds ->
            val species = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it)?.tag as? String }
            if (species != null) {
                if (!etSearch.text.isNullOrEmpty()) etSearch.text = null
                searchPosts(species)
            } else if (etSearch.text.isNullOrBlank()) {
                showMessage(R.string.search_prompt)
            }
        }

        etSearch.doAfterTextChanged { text ->
            val query = text?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
            pendingSearch?.let(handler::removeCallbacks)
            if (query.isEmpty()) {
                if (chipsSpecies.checkedChipId == View.NO_ID) {
                    searchGeneration++
                    showMessage(R.string.search_prompt)
                }
                return@doAfterTextChanged
            }
            chipsSpecies.clearCheck()
            pendingSearch = Runnable { searchAccounts(query) }.also { handler.postDelayed(it, SEARCH_DELAY_MS) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pendingSearch?.let(handler::removeCallbacks)
        pendingSearch = null
    }

    private fun searchAccounts(prefix: String) {
        val generation = ++searchGeneration
        setLoading()
        userRepository.searchByUsername(prefix) { result ->
            if (view == null || generation != searchGeneration) return@searchByUsername
            result
                .onSuccess { users ->
                    userAdapter.submitList(users)
                    if (users.isEmpty()) showMessage(R.string.search_no_accounts) else showList(rvAccounts)
                }
                .onFailure { error ->
                    Log.w(TAG, "Account search failed", error)
                    showMessage(R.string.error_load_failed)
                }
        }
    }

    private fun searchPosts(species: String) {
        val generation = ++searchGeneration
        setLoading()
        postRepository.getPostsBySpecies(species) { result ->
            if (view == null || generation != searchGeneration) return@getPostsBySpecies
            result
                .onSuccess { posts ->
                    postAdapter.submitList(posts)
                    if (posts.isEmpty()) showMessage(R.string.search_no_posts) else showList(rvPosts)
                }
                .onFailure { error ->
                    Log.w(TAG, "Species search failed", error)
                    showMessage(R.string.error_load_failed)
                }
        }
    }

    private fun setLoading() {
        rvAccounts.visibility = View.GONE
        rvPosts.visibility = View.GONE
        tvMessage.visibility = View.GONE
        progress.visibility = View.VISIBLE
    }

    private fun showList(list: RecyclerView) {
        progress.visibility = View.GONE
        tvMessage.visibility = View.GONE
        rvAccounts.visibility = if (list === rvAccounts) View.VISIBLE else View.GONE
        rvPosts.visibility = if (list === rvPosts) View.VISIBLE else View.GONE
    }

    private fun showMessage(@StringRes message: Int) {
        progress.visibility = View.GONE
        rvAccounts.visibility = View.GONE
        rvPosts.visibility = View.GONE
        tvMessage.setText(message)
        tvMessage.visibility = View.VISIBLE
    }

    private companion object {
        const val TAG = "SearchFragment"
        const val GRID_COLUMNS = 2
        const val SEARCH_DELAY_MS = 300L
    }
}
