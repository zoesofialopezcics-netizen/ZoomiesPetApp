package com.example.zoomiespetapp.ui.home

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.ui.account.AccountFragment
import com.example.zoomiespetapp.ui.auth.SignInActivity
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.startAsNewTask
import com.google.android.material.bottomnavigation.BottomNavigationView

class HomeActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!authRepository.isSignedIn()) {
            startAsNewTask(SignInActivity::class.java)
            return
        }

        enableLightEdgeToEdge()
        setContentView(R.layout.activity_home)

        // The bottom bar pads itself for the navigation bar; only the top needs handling here.
        val container = findViewById<FragmentContainerView>(R.id.fragment_container)
        ViewCompat.setOnApplyWindowInsetsListener(container) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
            insets
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        if (savedInstanceState == null) {
            showTab(R.id.nav_home)
        }
    }

    // Tabs are kept alive with hide/show so each keeps its scroll position.
    private fun showTab(itemId: Int) {
        val tag = tagFor(itemId)
        val manager = supportFragmentManager
        val transaction = manager.beginTransaction().setReorderingAllowed(true)

        manager.fragments.forEach { transaction.hide(it) }
        val existing = manager.findFragmentByTag(tag)
        if (existing == null) {
            transaction.add(R.id.fragment_container, createTab(itemId), tag)
        } else {
            transaction.show(existing)
        }
        transaction.commit()
    }

    private fun createTab(itemId: Int): Fragment = when (itemId) {
        R.id.nav_search -> SearchFragment()
        R.id.nav_account -> AccountFragment()
        else -> FeedFragment()
    }

    private fun tagFor(itemId: Int): String = when (itemId) {
        R.id.nav_search -> TAG_SEARCH
        R.id.nav_account -> TAG_ACCOUNT
        else -> TAG_HOME
    }

    private companion object {
        const val TAG_HOME = "tab_home"
        const val TAG_SEARCH = "tab_search"
        const val TAG_ACCOUNT = "tab_account"
    }
}
