package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemMissionBinding
import com.ecochallenge.app.model.Mission
import com.ecochallenge.app.util.UiKit

class MissionAdapter(private val items: List<Mission>) : RecyclerView.Adapter<MissionAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemMissionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    class ViewHolder(private val binding: ItemMissionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(mission: Mission) {
            val context = binding.root.context
            val target = mission.targetValue.coerceAtLeast(1)
            binding.missionIcon.setImageResource(if (mission.completed) R.drawable.ic_check else R.drawable.ic_target)
            binding.missionTitle.text = mission.title
            binding.missionDescription.text = mission.description.orEmpty()
            binding.missionDescription.isVisible = !mission.description.isNullOrBlank()
            binding.missionProgress.progress = (mission.progress * 100 / target).coerceIn(0, 100)
            binding.missionCount.text = if (mission.completed) context.getString(R.string.mission_completed)
            else context.getString(R.string.home_mission_progress, mission.progress, mission.targetValue)
            binding.missionReward.text = listOfNotNull(
                mission.pointsReward.takeIf { it > 0 }?.let { "+" + UiKit.points(context, it) },
                mission.xpReward.takeIf { it > 0 }?.let { context.getString(R.string.xp_gain, it) }
            ).joinToString(" · ")
            val deadline = when {
                mission.completed -> mission.completedAt?.let { context.getString(R.string.mission_completed_on, UiKit.formatDate(it)) }
                mission.status == "UPCOMING" -> context.getString(R.string.mission_starts, UiKit.formatDate(mission.startDate))
                else -> UiKit.deadline(context, mission.endDate)
            }.orEmpty()
            binding.missionDeadline.text = deadline
            binding.missionDeadline.isVisible = deadline.isNotEmpty()
        }
    }
}
