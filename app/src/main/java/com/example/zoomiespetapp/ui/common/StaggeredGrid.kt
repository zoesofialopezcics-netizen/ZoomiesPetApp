package com.example.zoomiespetapp.ui.common

import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager

// A staggered grid keeps items in their old columns when posts are added or removed,
// which leaves gaps; re-assigning the columns after each change packs the grid again.
fun RecyclerView.keepStaggeredGridPacked() {
    val gridAdapter = adapter ?: return
    gridAdapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) = repack()
        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) = repack()
        override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) = repack()
    })
}

private fun RecyclerView.repack() {
    post { (layoutManager as? StaggeredGridLayoutManager)?.invalidateSpanAssignments() }
}
