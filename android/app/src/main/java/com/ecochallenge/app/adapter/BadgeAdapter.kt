package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemBadgeBinding
import com.ecochallenge.app.model.Badge
import com.ecochallenge.app.util.UiKit

/** Médaillons : les badges obtenus sont dorés, les autres affichent la condition à remplir. */
class BadgeAdapter(private val items: List<Badge>) : RecyclerView.Adapter<BadgeAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemBadgeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    class ViewHolder(private val binding: ItemBadgeBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(badge: Badge) {
            val context = binding.root.context
            val earned = badge.earnedAt != null
            binding.badgeIcon.setImageResource(icon(badge.icon))
            binding.badgeIcon.setBackgroundResource(if (earned) R.drawable.bg_badge_earned else R.drawable.bg_badge_locked)
            binding.badgeIcon.setColorFilter(
                ContextCompat.getColor(context, if (earned) R.color.colorGold else R.color.colorTextSecondary)
            )
            binding.badgeLock.isVisible = !earned
            binding.badgeName.text = badge.name
            binding.badgeState.text =
                if (earned) context.getString(R.string.badge_earned_on, UiKit.formatDate(badge.earnedAt))
                else badge.description.orEmpty()
        }

        private fun icon(name: String?) = when (name?.lowercase()) {
            "leaf" -> R.drawable.ic_leaf
            "sprout" -> R.drawable.ic_sprout
            "star" -> R.drawable.ic_star
            "tree" -> R.drawable.ic_cat_nature
            "flame" -> R.drawable.ic_flame
            else -> R.drawable.ic_award
        }
    }

    companion object {
        /** Catalogue complet, badges obtenus en tête ; un badge retiré du catalogue reste acquis. */
        fun merge(catalog: List<Badge>, earned: List<Badge>): List<Badge> {
            val earnedIds = earned.map { it.id }.toSet()
            return earned + catalog.filter { it.id !in earnedIds }.map { it.copy(earnedAt = null) }
        }
    }
}
