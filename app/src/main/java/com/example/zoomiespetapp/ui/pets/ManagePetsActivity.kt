package com.example.zoomiespetapp.ui.pets

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.PetRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.firestore.ListenerRegistration

class ManagePetsActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val petRepository = PetRepository()
    private var petsListener: ListenerRegistration? = null

    private lateinit var adapter: PetAdapter
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_manage_pets)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.manage_pets_title)

        tvEmpty = findViewById(R.id.tv_pets_empty)
        adapter = PetAdapter { pet ->
            startActivity(PetEditorActivity.newIntent(this, pet.petId))
        }
        findViewById<RecyclerView>(R.id.rv_pets).apply {
            layoutManager = LinearLayoutManager(this@ManagePetsActivity)
            adapter = this@ManagePetsActivity.adapter
        }

        findViewById<ExtendedFloatingActionButton>(R.id.fab_add_pet).setOnClickListener {
            startActivity(PetEditorActivity.newIntent(this, petId = null))
        }
    }

    override fun onStart() {
        super.onStart()
        val uid = authRepository.currentUser?.uid ?: return finish()
        petsListener = petRepository.listenToUserPets(uid) { result ->
            result
                .onSuccess { pets ->
                    adapter.submitList(pets)
                    tvEmpty.visibility = if (pets.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure { error ->
                    Log.w(TAG, "Pets listener failed", error)
                    Toast.makeText(this, R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onStop() {
        super.onStop()
        petsListener?.remove()
        petsListener = null
    }

    private companion object {
        const val TAG = "ManagePetsActivity"
    }
}
