package com.example.zoomiespetapp.ui.tips

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Tip
import com.example.zoomiespetapp.ui.common.SectionHeaderViewHolder
import com.example.zoomiespetapp.ui.common.SectionedRow
import com.example.zoomiespetapp.ui.common.formatDateTime

class TipAdapter(
    private val currentUserId: String?,
    private val onOpenComments: (Tip) -> Unit,
    private val onDeleteRequest: (Tip) -> Unit
) : ListAdapter<SectionedRow<Tip>, RecyclerView.ViewHolder>(DIFF) {

    override fun getItemViewType(position: Int): Int =
        if (getItem(position) is SectionedRow.Header) TYPE_HEADER else TYPE_TIP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            SectionHeaderViewHolder(inflater.inflate(R.layout.item_section_header, parent, false))
        } else {
            TipViewHolder(inflater.inflate(R.layout.item_tip, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is SectionedRow.Header -> (holder as SectionHeaderViewHolder).bind(row)
            is SectionedRow.Item -> (holder as TipViewHolder).bind(row.value)
        }
    }

    inner class TipViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvLabel: TextView = itemView.findViewById(R.id.tv_tip_label)
        private val tvContent: TextView = itemView.findViewById(R.id.tv_tip_content)
        private val tvByline: TextView = itemView.findViewById(R.id.tv_tip_byline)
        private val tvComments: TextView = itemView.findViewById(R.id.tv_tip_comments)

        fun bind(tip: Tip) {
            val context = itemView.context
            tvLabel.setText(if (tip.isQuestion) R.string.question_label else R.string.tip_label)
            tvLabel.setBackgroundResource(
                if (tip.isQuestion) R.drawable.bg_label_chip_alt else R.drawable.bg_label_chip
            )
            tvContent.text = tip.content

            val author = tip.username.ifBlank { context.getString(R.string.unknown_user) }
            tvByline.text = context.getString(
                R.string.tip_byline,
                author,
                tip.timestamp?.let(::formatDateTime).orEmpty()
            )

            tvComments.text = context.getString(R.string.view_comments_count, tip.commentsCount.coerceAtLeast(0))
            tvComments.setOnClickListener { onOpenComments(tip) }
            itemView.setOnClickListener { onOpenComments(tip) }

            if (tip.userId == currentUserId) {
                itemView.setOnLongClickListener {
                    onDeleteRequest(tip)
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
        const val TYPE_TIP = 1

        val DIFF = object : DiffUtil.ItemCallback<SectionedRow<Tip>>() {
            override fun areItemsTheSame(oldItem: SectionedRow<Tip>, newItem: SectionedRow<Tip>): Boolean =
                when {
                    oldItem is SectionedRow.Header && newItem is SectionedRow.Header -> oldItem.title == newItem.title
                    oldItem is SectionedRow.Item && newItem is SectionedRow.Item ->
                        oldItem.value.tipId == newItem.value.tipId
                    else -> false
                }

            override fun areContentsTheSame(oldItem: SectionedRow<Tip>, newItem: SectionedRow<Tip>) =
                oldItem == newItem
        }
    }
}
