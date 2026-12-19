package com.example.zoomiespetapp.ui.account

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.ui.common.keepStaggeredGridPacked
import com.example.zoomiespetapp.data.model.User
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.data.repository.PostRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.auth.SignInActivity
import com.example.zoomiespetapp.ui.common.startAsNewTask
import com.example.zoomiespetapp.ui.events.EventsFragment
import com.example.zoomiespetapp.ui.home.PostGridAdapter
import com.example.zoomiespetapp.ui.pets.ManagePetsActivity
import com.example.zoomiespetapp.ui.post.PostDetailActivity
import com.example.zoomiespetapp.ui.tips.TipsFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import com.google.firebase.firestore.ListenerRegistration

class AccountFragment : Fragment(R.layout.fragment_account) {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val petRepository = PetRepository()
    private val postRepository = PostRepository()

    private var postsListener: ListenerRegistration? = null
    private var petsListener: ListenerRegistration? = null

    private lateinit var adapter: PostGridAdapter
    private lateinit var tvUsername: TextView
    private lateinit var tvFullname: TextView
    private lateinit var tvPets: TextView
    private lateinit var tvBio: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var btnSettings: MaterialButton
    private lateinit var tabs: TabLayout
    private lateinit var postsPanel: View
    private lateinit var tabContainer: View

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvUsername = view.findViewById(R.id.tv_account_username)
        tvFullname = view.findViewById(R.id.tv_account_fullname)
        tvPets = view.findViewById(R.id.tv_account_pets)
        tvBio = view.findViewById(R.id.tv_account_bio)
        tvEmpty = view.findViewById(R.id.tv_my_posts_empty)
        btnSettings = view.findViewById(R.id.btn_account_settings)

        adapter = PostGridAdapter { post ->
            startActivity(PostDetailActivity.newIntent(requireContext(), post.postId))
        }
        view.findViewById<RecyclerView>(R.id.rv_my_posts).apply {
            layoutManager = StaggeredGridLayoutManager(GRID_COLUMNS, StaggeredGridLayoutManager.VERTICAL)
            adapter = this@AccountFragment.adapter
            keepStaggeredGridPacked()
        }

        btnSettings.setOnClickListener { showSettingsMenu() }

        tabs = view.findViewById(R.id.tabs_account)
        postsPanel = view.findViewById(R.id.account_posts_panel)
        tabContainer = view.findViewById(R.id.account_tab_container)

        val restoredTab = savedInstanceState?.getInt(STATE_TAB, TAB_POSTS) ?: TAB_POSTS
        tabs.getTabAt(restoredTab)?.select()
        showTab(restoredTab)
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = showTab(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::tabs.isInitialized) outState.putInt(STATE_TAB, tabs.selectedTabPosition)
    }

    // Events and Tips are child fragments kept alive with hide/show, like the bottom tabs.
    private fun showTab(position: Int) {
        val showPosts = position == TAB_POSTS
        postsPanel.visibility = if (showPosts) View.VISIBLE else View.GONE
        tabContainer.visibility = if (showPosts) View.GONE else View.VISIBLE

        val targetTag = when (position) {
            TAB_EVENTS -> TAG_EVENTS
            TAB_TIPS -> TAG_TIPS
            else -> null
        }
        val manager = childFragmentManager
        val transaction = manager.beginTransaction().setReorderingAllowed(true)
        listOf(TAG_EVENTS, TAG_TIPS).forEach { tag ->
            manager.findFragmentByTag(tag)?.let { if (tag == targetTag) transaction.show(it) else transaction.hide(it) }
        }
        if (targetTag != null && manager.findFragmentByTag(targetTag) == null) {
            val fragment = if (targetTag == TAG_EVENTS) EventsFragment() else TipsFragment()
            transaction.add(R.id.account_tab_container, fragment, targetTag)
        }
        transaction.commit()
    }

    override fun onStart() {
        super.onStart()
        val uid = authRepository.currentUser?.uid ?: return

        userRepository.getUser(uid) { result ->
            if (view == null) return@getUser
            result
                .onSuccess { user -> user?.let(::showProfile) }
                .onFailure { Log.w(TAG, "Profile load failed", it) }
        }

        postsListener = postRepository.listenToUserPosts(uid) { result ->
            result
                .onSuccess { posts ->
                    adapter.submitList(posts)
                    tvEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure { Log.w(TAG, "My posts listener failed", it) }
        }

        petsListener = petRepository.listenToUserPets(uid) { result ->
            result
                .onSuccess { pets ->
                    tvPets.text = if (pets.isEmpty()) {
                        getString(R.string.account_no_pets)
                    } else {
                        pets.joinToString(" · ") { it.name }
                    }
                }
                .onFailure { Log.w(TAG, "Pets listener failed", it) }
        }
    }

    override fun onStop() {
        super.onStop()
        postsListener?.remove()
        petsListener?.remove()
        postsListener = null
        petsListener = null
    }

    private fun showProfile(user: User) {
        tvUsername.text = getString(R.string.username_handle, user.username)
        tvFullname.text = user.fullname
        tvBio.text = user.bio
        tvBio.visibility = if (user.bio.isBlank()) View.GONE else View.VISIBLE
    }

    private fun showSettingsMenu() {
        PopupMenu(requireContext(), btnSettings).apply {
            menuInflater.inflate(R.menu.menu_account_settings, menu)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_manage_pets -> {
                        startActivity(Intent(requireContext(), ManagePetsActivity::class.java))
                        true
                    }
                    R.id.action_sign_out -> {
                        signOut()
                        true
                    }
                    else -> false
                }
            }
        }.show()
    }

    private fun signOut() {
        authRepository.signOut()
        requireActivity().startAsNewTask(SignInActivity::class.java)
    }

    private companion object {
        const val TAG = "AccountFragment"
        const val GRID_COLUMNS = 2
        const val STATE_TAB = "state_account_tab"
        const val TAB_POSTS = 0
        const val TAB_EVENTS = 1
        const val TAB_TIPS = 2
        const val TAG_EVENTS = "account_events"
        const val TAG_TIPS = "account_tips"
    }
}
