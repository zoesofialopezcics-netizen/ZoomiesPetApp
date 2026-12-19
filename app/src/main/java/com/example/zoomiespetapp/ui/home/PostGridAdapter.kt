package com.example.zoomiespetapp.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.PetPost
import com.example.zoomiespetapp.ui.common.Base64ImageLoader
import com.example.zoomiespetapp.ui.common.formatDuration

class PostGridAdapter(
    private val onPostClick: (PetPost) -> Unit
) : ListAdapter<PetPost, PostGridAdapter.PostViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_post_grid, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivPhoto: ImageView = itemView.findViewById(R.id.iv_post_photo)
        private val badgeVideo: View = itemView.findViewById(R.id.badge_video)
        private val tvVideoDuration: TextView = itemView.findViewById(R.id.tv_video_duration)
        private val tvCaption: TextView = itemView.findViewById(R.id.tv_post_caption)
        private val tvUsername: TextView = itemView.findViewById(R.id.tv_post_username)

        fun bind(post: PetPost) {
            val context = itemView.context
            // Heights follow the media's shape (within limits) for the Pinterest-style grid.
            val ratio = post.photoRatio.coerceIn(MIN_RATIO, MAX_RATIO)
            val targetRatio = "1:$ratio"
            val lp = ivPhoto.layoutParams as ConstraintLayout.LayoutParams
            if (lp.dimensionRatio != targetRatio) {
                lp.dimensionRatio = targetRatio
                ivPhoto.requestLayout()
            }
            Base64ImageLoader.load(ivPhoto, post.photoThumb)

            if (post.isVideo) {
                badgeVideo.visibility = View.VISIBLE
                if (post.videoDurationMs > 0L) {
                    tvVideoDuration.text = formatDuration(post.videoDurationMs)
                    tvVideoDuration.visibility = View.VISIBLE
                } else {
                    tvVideoDuration.visibility = View.GONE
                }
            } else {
                badgeVideo.visibility = View.GONE
            }

            tvCaption.text = post.description
            tvCaption.visibility = if (post.description.isBlank()) View.GONE else View.VISIBLE

            val username = post.username.ifBlank { context.getString(R.string.unknown_user) }
            tvUsername.text = context.getString(R.string.username_handle, username)

            itemView.setOnClickListener { onPostClick(post) }
        }
    }

    private companion object {
        const val MIN_RATIO = 0.75
        const val MAX_RATIO = 1.6

        val DIFF = object : DiffUtil.ItemCallback<PetPost>() {
            override fun areItemsTheSame(oldItem: PetPost, newItem: PetPost) = oldItem.postId == newItem.postId
            override fun areContentsTheSame(oldItem: PetPost, newItem: PetPost) = oldItem == newItem
        }
    }
}
