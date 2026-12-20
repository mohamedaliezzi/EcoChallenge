package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.databinding.ItemChallengeBinding
import com.ecochallenge.app.model.Challenge

class ChallengeAdapter(private val onClick: (Challenge) -> Unit) : RecyclerView.Adapter<ChallengeAdapter.VH>() {
    private val items = mutableListOf<Challenge>()

    fun submit(list: List<Challenge>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    inner class VH(val b: ItemChallengeBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemChallengeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = items[position]
        holder.b.tvTitle.text = c.title
        holder.b.tvDesc.text = c.description
        holder.b.tvMeta.text = "${c.difficulty} • ${c.points} pts • ${c.status}"
        holder.itemView.setOnClickListener { onClick(c) }
    }

    override fun getItemCount() = items.size
}
