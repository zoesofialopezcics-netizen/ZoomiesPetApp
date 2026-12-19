package com.example.zoomiespetapp.ui.common

import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R

// A list row that is either a section title ("My events") or one item under it.
sealed class SectionedRow<out T> {
    data class Header(@StringRes val title: Int) : SectionedRow<Nothing>()
    data class Item<T>(val value: T) : SectionedRow<T>()
}

// "Mine" first, then everyone else's, each under its own title; empty sections are left out.
fun <T> buildSections(
    mine: List<T>,
    others: List<T>,
    @StringRes mineTitle: Int,
    @StringRes othersTitle: Int
): List<SectionedRow<T>> = buildList {
    if (mine.isNotEmpty()) {
        add(SectionedRow.Header(mineTitle))
        mine.forEach { add(SectionedRow.Item(it)) }
    }
    if (others.isNotEmpty()) {
        add(SectionedRow.Header(othersTitle))
        others.forEach { add(SectionedRow.Item(it)) }
    }
}

class SectionHeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
    private val tvTitle: TextView = itemView.findViewById(R.id.tv_section_title)

    fun bind(header: SectionedRow.Header) {
        tvTitle.setText(header.title)
    }
}
