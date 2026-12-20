package com.example.zoomiespetapp.ui.comments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Comment
import com.example.zoomiespetapp.ui.common.formatDateTime
import com.example.zoomiespetapp.ui.common.usernameHandle

class CommentAdapter(
    private val currentUserId: String?,
    private val onDeleteRequest: (Comment) -> Unit
) : ListAdapter<Comment, CommentAdapter.CommentViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CommentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvUsername: TextView = itemView.findViewById(R.id.tv_comment_username)
        private val tvContent: TextView = itemView.findViewById(R.id.tv_comment_content)
        private val tvTime: TextView = itemView.findViewById(R.id.tv_comment_time)

        fun bind(comment: Comment) {
            tvUsername.text = itemView.context.usernameHandle(comment.username)
            tvContent.text = comment.content
            tvTime.text = comment.timestamp?.let(::formatDateTime).orEmpty()

            // Only the author can remove their comment, via long-press.
            if (comment.userId == currentUserId) {
                itemView.setOnLongClickListener {
                    onDeleteRequest(comment)
                    true
                }
            } else {
                itemView.setOnLongClickListener(null)
                itemView.isLongClickable = false
            }
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Comment>() {
            override fun areItemsTheSame(oldItem: Comment, newItem: Comment) = oldItem.commentId == newItem.commentId
            override fun areContentsTheSame(oldItem: Comment, newItem: Comment) = oldItem == newItem
        }
    }
}
