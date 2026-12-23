package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemRowBinding

data class RowItem(
    @DrawableRes val icon: Int = 0,
    val title: String,
    val subtitle: String = "",
    val trailing: String = "",
    val showChevron: Boolean = false,
    @ColorRes val trailingColor: Int = R.color.colorAccent,
    @ColorRes val iconColor: Int = R.color.colorAccent,
    /** Met en évidence la ligne du participant ou un élément non lu. */
    val highlighted: Boolean = false,
    val onClick: (() -> Unit)? = null
)

/** Adapter réutilisable pour classements, notifications, historique, impact et activité. */
class RowAdapter(private val items: List<RowItem>) : RecyclerView.Adapter<RowAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    class ViewHolder(private val binding: ItemRowBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: RowItem) {
            val context = binding.root.context
            binding.rowTitle.text = item.title
            binding.rowSubtitle.text = item.subtitle
            binding.rowSubtitle.isVisible = item.subtitle.isNotBlank()
            binding.rowTrailing.text = item.trailing
            binding.rowTrailing.isVisible = item.trailing.isNotBlank()
            binding.rowTrailing.setTextColor(ContextCompat.getColor(context, item.trailingColor))
            binding.rowChevron.isVisible = item.showChevron
            binding.rowIcon.isVisible = item.icon != 0
            if (item.icon != 0) binding.rowIcon.setImageResource(item.icon)
            binding.rowIcon.setColorFilter(ContextCompat.getColor(context, item.iconColor))
            binding.root.strokeColor =
                ContextCompat.getColor(context, if (item.highlighted) R.color.colorAccent else R.color.colorBorder)
            binding.root.setOnClickListener(item.onClick?.let { action -> android.view.View.OnClickListener { action() } })
            binding.root.isClickable = item.onClick != null
        }
    }
}
