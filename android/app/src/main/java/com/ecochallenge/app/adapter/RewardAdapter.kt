package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemRewardBinding
import com.ecochallenge.app.model.Reward
import com.ecochallenge.app.util.UiKit
import com.ecochallenge.app.util.loadOrHide

class RewardAdapter(
    private val items: List<Reward>,
    /** Nul si le solde n'a pas pu être lu : le serveur tranchera au moment de l'échange. */
    private val balance: Int?,
    private val imageUrl: (String) -> String,
    private val onRedeem: (Reward) -> Unit
) : RecyclerView.Adapter<RewardAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRewardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class ViewHolder(private val binding: ItemRewardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(reward: Reward) {
            val context = binding.root.context
            val soldOut = reward.stock != null && reward.stock <= 0
            val missing = balance?.let { reward.pointsCost - it }?.takeIf { it > 0 }
            binding.rewardImage.loadOrHide(reward.imageUrl?.takeIf { it.isNotBlank() }?.let(imageUrl))
            binding.rewardName.text = reward.name
            binding.rewardDescription.text = reward.description.orEmpty()
            binding.rewardDescription.isVisible = !reward.description.isNullOrBlank()
            binding.rewardCost.text = UiKit.points(context, reward.pointsCost)
            binding.rewardStock.text = when {
                reward.stock == null -> context.getString(R.string.rewards_unlimited)
                soldOut -> context.getString(R.string.rewards_out_of_stock)
                else -> context.getString(R.string.rewards_stock, reward.stock)
            }
            binding.rewardMissing.isVisible = !soldOut && missing != null
            if (missing != null) binding.rewardMissing.text = context.getString(R.string.rewards_missing, UiKit.points(context, missing))
            binding.rewardRedeem.isEnabled = !soldOut && missing == null
            binding.rewardRedeem.setOnClickListener { onRedeem(reward) }
        }
    }
}
