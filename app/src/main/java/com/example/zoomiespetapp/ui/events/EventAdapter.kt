package com.example.zoomiespetapp.ui.events

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.PetEvent
import com.example.zoomiespetapp.ui.common.SectionHeaderViewHolder
import com.example.zoomiespetapp.ui.common.SectionedRow
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Locale

class EventAdapter(
    private val currentUserId: String?,
    private val onToggleAttendance: (PetEvent) -> Unit,
    private val onDeleteRequest: (PetEvent) -> Unit
) : ListAdapter<SectionedRow<PetEvent>, RecyclerView.ViewHolder>(DIFF) {

    private val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
    private val dayFormat = SimpleDateFormat("d", Locale.getDefault())
    private val whenFormat = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())

    override fun getItemViewType(position: Int): Int =
        if (getItem(position) is SectionedRow.Header) TYPE_HEADER else TYPE_EVENT

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            SectionHeaderViewHolder(inflater.inflate(R.layout.item_section_header, parent, false))
        } else {
            EventViewHolder(inflater.inflate(R.layout.item_event, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is SectionedRow.Header -> (holder as SectionHeaderViewHolder).bind(row)
            is SectionedRow.Item -> (holder as EventViewHolder).bind(row.value)
        }
    }

    inner class EventViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvMonth: TextView = itemView.findViewById(R.id.tv_event_month)
        private val tvDay: TextView = itemView.findViewById(R.id.tv_event_day)
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_event_title)
        private val tvWhen: TextView = itemView.findViewById(R.id.tv_event_when)
        private val tvWhere: TextView = itemView.findViewById(R.id.tv_event_where)
        private val tvMeta: TextView = itemView.findViewById(R.id.tv_event_meta)
        private val tvDetails: TextView = itemView.findViewById(R.id.tv_event_details)
        private val btnToggle: MaterialButton = itemView.findViewById(R.id.btn_event_toggle)

        fun bind(event: PetEvent) {
            val context = itemView.context
            val date = event.eventDate
            tvMonth.text = date?.let { monthFormat.format(it).uppercase(Locale.getDefault()) }.orEmpty()
            tvDay.text = date?.let(dayFormat::format).orEmpty()
            tvTitle.text = event.title
            tvWhen.text = context.getString(R.string.event_when, date?.let(whenFormat::format).orEmpty())
            tvWhere.text = context.getString(R.string.event_where, event.location)

            val host = event.username.ifBlank { context.getString(R.string.unknown_user) }
            tvMeta.text = context.getString(R.string.event_hosted_by, event.category, host)

            tvDetails.text = event.details
            tvDetails.visibility = if (event.details.isBlank()) View.GONE else View.VISIBLE

            val attending = event.isAttendedBy(currentUserId)
            btnToggle.setIconResource(if (attending) R.drawable.ic_check else R.drawable.ic_add)
            btnToggle.contentDescription = context.getString(
                if (attending) R.string.cd_leave_event else R.string.cd_join_event
            )
            btnToggle.setOnClickListener { onToggleAttendance(event) }

            if (event.userId == currentUserId) {
                itemView.setOnLongClickListener {
                    onDeleteRequest(event)
                    true
                }
            } else {
                itemView.setOnLongClickListener(null)
                itemView.isLongClickable = false
            }
        }
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_EVENT = 1

        val DIFF = object : DiffUtil.ItemCallback<SectionedRow<PetEvent>>() {
            override fun areItemsTheSame(oldItem: SectionedRow<PetEvent>, newItem: SectionedRow<PetEvent>): Boolean =
                when {
                    oldItem is SectionedRow.Header && newItem is SectionedRow.Header -> oldItem.title == newItem.title
                    oldItem is SectionedRow.Item && newItem is SectionedRow.Item ->
                        oldItem.value.eventId == newItem.value.eventId
                    else -> false
                }

            override fun areContentsTheSame(oldItem: SectionedRow<PetEvent>, newItem: SectionedRow<PetEvent>) =
                oldItem == newItem
        }
    }
}
