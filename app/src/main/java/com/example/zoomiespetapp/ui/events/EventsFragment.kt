package com.example.zoomiespetapp.ui.events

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
import com.example.zoomiespetapp.data.model.PetEvent
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.EventRepository
import com.example.zoomiespetapp.ui.common.buildSections
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

class EventsFragment : Fragment(R.layout.fragment_events) {

    private val authRepository = AuthRepository()
    private val eventRepository = EventRepository()
    private var eventsListener: ListenerRegistration? = null

    private var allEvents: List<PetEvent> = emptyList()
    private val uid: String?
        get() = authRepository.currentUser?.uid

    private lateinit var adapter: EventAdapter
    private lateinit var etSearch: TextInputEditText
    private lateinit var tvEmpty: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etSearch = view.findViewById(R.id.et_search_events)
        tvEmpty = view.findViewById(R.id.tv_events_empty)

        adapter = EventAdapter(uid, ::toggleAttendance, ::confirmDelete)
        view.findViewById<RecyclerView>(R.id.rv_events).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@EventsFragment.adapter
        }

        etSearch.doAfterTextChanged { render() }
        view.findViewById<ExtendedFloatingActionButton>(R.id.fab_new_event).setOnClickListener {
            startActivity(Intent(requireContext(), EventEditorActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        eventsListener = eventRepository.listenToUpcomingEvents { result ->
            result
                .onSuccess { events ->
                    allEvents = events
                    render()
                }
                .onFailure { error ->
                    Log.w(TAG, "Events listener failed", error)
                    Toast.makeText(requireContext(), R.string.error_load_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onStop() {
        super.onStop()
        eventsListener?.remove()
        eventsListener = null
    }

    private fun render() {
        val query = etSearch.text.toString().trim().lowercase(Locale.getDefault())
        val visible = if (query.isEmpty()) allEvents else allEvents.filter { it.matches(query) }
        val (mine, others) = visible.partition { it.isAttendedBy(uid) }

        adapter.submitList(buildSections(mine, others, R.string.section_my_events, R.string.section_more_events))
        tvEmpty.setText(if (allEvents.isEmpty()) R.string.events_empty else R.string.search_no_matches)
        tvEmpty.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun PetEvent.matches(query: String): Boolean =
        listOf(title, location, category, details).any { it.lowercase(Locale.getDefault()).contains(query) }

    private fun toggleAttendance(event: PetEvent) {
        val userId = uid ?: return
        eventRepository.setAttending(event.eventId, userId, !event.isAttendedBy(userId)) { result ->
            result.onFailure { error ->
                Log.w(TAG, "Attendance update failed", error)
                Toast.makeText(requireContext(), R.string.error_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmDelete(event: PetEvent) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_event_title)
            .setMessage(R.string.delete_event_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                eventRepository.deleteEvent(event.eventId) { result ->
                    if (!isAdded) return@deleteEvent
                    result
                        .onSuccess {
                            Toast.makeText(requireContext(), R.string.message_event_deleted, Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { error ->
                            Log.w(TAG, "Deleting event failed", error)
                            Toast.makeText(requireContext(), R.string.error_save_failed, Toast.LENGTH_LONG).show()
                        }
                }
            }
            .show()
    }

    private companion object {
        const val TAG = "EventsFragment"
    }
}
