package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemChallengeBinding
import com.ecochallenge.app.model.Category
import com.ecochallenge.app.model.Challenge
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.UiKit
import com.ecochallenge.app.util.loadOrHide

data class ChallengeListItem(
    val challenge: Challenge,
    val isFavorite: Boolean = false,
    val category: Category? = null,
    val imageUrl: String? = null,
    val onClick: () -> Unit,
    val onFavorite: () -> Unit
)

class ChallengeAdapter(private val items: List<ChallengeListItem>) : RecyclerView.Adapter<ChallengeAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChallengeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    class ViewHolder(private val binding: ItemChallengeBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ChallengeListItem) {
            val context = binding.root.context
            val c = item.challenge
            binding.challengeCover.background = ContourDrawable(context, c.id)
            binding.challengeImage.loadOrHide(item.imageUrl)
            binding.challengeIcon.setImageResource(UiKit.categoryIcon(item.category?.icon, item.category?.name))
            binding.challengeCategory.text = item.category?.name.orEmpty()
            binding.challengeCategory.isVisible = item.category != null
            binding.challengeTitle.text = c.title
            binding.challengeDescription.text = c.description.orEmpty()
            binding.challengeDescription.isVisible = !c.description.isNullOrBlank()
            binding.challengePoints.text = UiKit.points(context, c.points)
            binding.challengeDifficulty.text = UiKit.difficulty(context, c.difficulty)
            binding.challengeDeadline.text = UiKit.deadline(context, c.endDate)
            binding.challengeFavorite.setImageResource(
                if (item.isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite
            )
            binding.challengeFavorite.contentDescription =
                context.getString(if (item.isFavorite) R.string.remove_favorite else R.string.add_favorite)
            binding.root.setOnClickListener { item.onClick() }
            binding.challengeFavorite.setOnClickListener { item.onFavorite() }
        }
    }
}
