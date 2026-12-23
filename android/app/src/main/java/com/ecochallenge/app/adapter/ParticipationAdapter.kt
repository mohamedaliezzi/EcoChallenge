package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemParticipationBinding
import com.ecochallenge.app.model.Participation
import com.ecochallenge.app.util.UiKit

class ParticipationAdapter(
    private val items: List<Participation>,
    private val onOpen: (Participation) -> Unit,
    private val onEvidence: (Participation) -> Unit
) : RecyclerView.Adapter<ParticipationAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemParticipationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class ViewHolder(private val binding: ItemParticipationBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(p: Participation) {
            val context = binding.root.context
            val rejected = p.status == "REJECTED"
            binding.itemIcon.setImageResource(UiKit.participationIcon(p.status))
            binding.itemTitle.text = p.challengeTitle ?: context.getString(R.string.challenge_detail)
            binding.itemDates.text = listOfNotNull(
                p.submittedAt?.let { context.getString(R.string.submitted_at, UiKit.formatDate(it)) },
                p.reviewedAt?.let { context.getString(R.string.reviewed_at, UiKit.formatDate(it)) }
            ).joinToString("\n")
            binding.itemStatus.text = UiKit.participationStatus(context, p.status)
            // Les points ne s'affichent qu'après confirmation du serveur.
            binding.itemPoints.text = if (p.status == "APPROVED") "+" + UiKit.points(context, p.pointsAwarded) else ""
            binding.itemComment.isVisible = !p.reviewComment.isNullOrBlank()
            binding.itemComment.text = p.reviewComment?.let { context.getString(R.string.review_comment, it) }
            binding.itemEvidence.isVisible = p.media.isNotEmpty()
            binding.itemRetry.isVisible = rejected
            binding.itemActions.isVisible = p.media.isNotEmpty() || rejected
            binding.itemEvidence.setOnClickListener { onEvidence(p) }
            binding.itemRetry.setOnClickListener { onOpen(p) }
            binding.root.setOnClickListener { onOpen(p) }
        }
    }
}
