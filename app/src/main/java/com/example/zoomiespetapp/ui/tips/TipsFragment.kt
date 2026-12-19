package com.example.zoomiespetapp.ui.tips

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Comment
import com.example.zoomiespetapp.data.model.Tip
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.TipRepository
import com.example.zoomiespetapp.ui.comments.CommentsActivity
import com.example.zoomiespetapp.ui.common.buildSections
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

class TipsFragment : Fragment(R.layout.fragment_tips) {

    private val authRepository = AuthRepository()
    private val tipRepository = TipRepository()
    private var tipsListener: ListenerRegistration? = null

    private var allTips: List<Tip> = emptyList()
    private val uid: String?
        get() = authRepository.currentUser?.uid

    private lateinit var adapter: TipAdapter
    private lateinit var etSearch: TextInputEditText
    private lateinit var tvEmpty: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etSearch = view.findViewById(R.id.et_search_tips)
        tvEmpty = view.findViewById(R.id.tv_tips_empty)

        adapter = TipAdapter(uid, ::openComments, ::confirmDelete)
        view.findViewById<RecyclerView>(R.id.rv_tips).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@TipsFragment.adapter
        }

        etSearch.doAfterTextChanged { render() }
        view.findViewById<ExtendedFloatingActionButton>(R.id.fab_new_tip).setOnClickListener {
            startActivity(Intent(requireContext(), TipEditorActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        tipsListener = tipRepository.listenToTips { result ->
            result
                .onSuccess { tips ->
                    allTips = tips
                    render()
                }
                .onFailure { error ->
                    Log.w(TAG, "Tips listener failed", error)
                    Toast.makeText(requireContext(), R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onStop() {
        super.onStop()
        tipsListener?.remove()
        tipsListener = null
    }

    private fun render() {
        val query = etSearch.text.toString().trim().lowercase(Locale.getDefault())
        val visible = if (query.isEmpty()) {
            allTips
        } else {
            allTips.filter { it.content.lowercase(Locale.getDefault()).contains(query) }
        }
        val (mine, others) = visible.partition { it.userId == uid }

        adapter.submitList(buildSections(mine, others, R.string.section_my_tips, R.string.section_other_tips))
        tvEmpty.setText(if (allTips.isEmpty()) R.string.tips_empty else R.string.search_no_matches)
        tvEmpty.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openComments(tip: Tip) {
        startActivity(CommentsActivity.newIntent(requireContext(), Comment.PARENT_TIP, tip.tipId, tip.content))
    }

    private fun confirmDelete(tip: Tip) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_tip_title)
            .setMessage(R.string.delete_tip_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                tipRepository.deleteTip(tip.tipId) { result ->
                    if (!isAdded) return@deleteTip
                    result
                        .onSuccess {
                            Toast.makeText(requireContext(), R.string.message_deleted, Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { error ->
                            Log.w(TAG, "Deleting tip failed", error)
                            Toast.makeText(requireContext(), R.string.error_save_failed, Toast.LENGTH_LONG).show()
                        }
                }
            }
            .show()
    }

    private companion object {
        const val TAG = "TipsFragment"
    }
}
