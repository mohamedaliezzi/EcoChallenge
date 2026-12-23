package com.ecochallenge.app.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.MissionAdapter
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.FragmentHomeBinding
import com.ecochallenge.app.model.Challenge
import com.ecochallenge.app.model.ImpactSummary
import com.ecochallenge.app.model.MyReward
import com.ecochallenge.app.model.Participation
import com.ecochallenge.app.model.Progression
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.challenge.ChallengeDetailActivity
import com.ecochallenge.app.ui.challenge.ParticipationHistoryActivity
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.profile.ProgressActivity
import com.ecochallenge.app.ui.profile.RewardsActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.ecochallenge.app.util.loadOrHide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async

class HomeFragment : TabFragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var state: ScreenState

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        state = ScreenState(binding.homeState, binding.homeScroll)
        UiKit.styleRefresh(binding.homeRefresh)
        binding.heroBackground.background = ContourDrawable(requireContext(), seed = 3)
        listOf(binding.homeMissions, binding.homeActivity).forEach { it.layoutManager = LinearLayoutManager(requireContext()) }
        binding.homeRefresh.setOnRefreshListener { load() }
        binding.heroCard.setOnClickListener { startActivity(ProgressActivity.intent(requireContext(), ProgressActivity.Tab.HISTORY)) }
        binding.btnAllMissions.setOnClickListener { startActivity(ProgressActivity.intent(requireContext(), ProgressActivity.Tab.MISSIONS)) }
        binding.btnAllActivity.setOnClickListener { startActivity(Intent(requireContext(), ParticipationHistoryActivity::class.java)) }
        binding.btnExplore.setOnClickListener { (activity as? MainHost)?.selectTab(R.id.nav_explore) }
        binding.btnImpact.setOnClickListener { (activity as? MainHost)?.selectTab(R.id.nav_impact) }
        binding.homeImpactCard.setOnClickListener { (activity as? MainHost)?.selectTab(R.id.nav_impact) }
        binding.btnRewards.setOnClickListener { startActivity(Intent(requireContext(), RewardsActivity::class.java)) }
    }

    override suspend fun CoroutineScope.refresh() {
        state.loading()
        val profileCall = async { repo.profile() }
        val balanceCall = async { repo.pointsBalance() }
        val progressionCall = async { repo.progression() }
        val streakCall = async { repo.streak() }
        val missionsCall = async { repo.myMissions() }
        val participationsCall = async { repo.myParticipations() }
        val rewardsCall = async { repo.myRewards() }
        val dailyCall = async { repo.dailyChallenge() }
        val categoriesCall = async { repo.categories() }
        val impactCall = async { repo.impact() }
        val unreadCall = async { repo.unreadCount() }

        val user = when (val profile = profileCall.await()) {
            is Resource.Error -> {
                binding.homeRefresh.isRefreshing = false
                state.error(profile) { load() }
                return
            }
            is Resource.Success -> profile.data
        }
        binding.homeGreeting.text = getString(R.string.home_greeting, user.fullName.substringBefore(' ').ifBlank { user.email })
        binding.levelRing.label = UiKit.initials(user.fullName)
        binding.avatarImage.loadOrHide(user.avatarUrl)
        showKpis(balanceCall.await().dataOrNull()?.totalPoints, streakCall.await().dataOrNull()?.currentStreak)
        showProgression(progressionCall.await().dataOrNull())
        val daily = dailyCall.await().dataOrNull()
        showChallenge(daily, categoriesCall.await().dataOrNull()?.firstOrNull { it.id == daily?.categoryId })

        val missions = missionsCall.await().dataOrNull().orEmpty()
            .filter { !it.completed && it.status == "ACTIVE" }
            .sortedBy { it.endDate ?: "9999" }
            .take(3)
        binding.homeMissions.adapter = MissionAdapter(missions)
        binding.homeMissionsEmpty.isVisible = missions.isEmpty()
        showImpact(impactCall.await().dataOrNull())
        showActivity(participationsCall.await().dataOrNull().orEmpty(), rewardsCall.await().dataOrNull().orEmpty())
        unreadCall.await().dataOrNull()?.get("count")?.let { (activity as? MainActivity)?.updateUnreadBadge(it) }

        binding.homeRefresh.isRefreshing = false
        state.content()
    }

    /** Points dépensables et XP restent deux mesures distinctes ; « — » si la valeur n'a pas pu être lue. */
    private fun showKpis(points: Int?, streak: Int?) {
        binding.kpiPoints.kpiValue.text = points?.let(UiKit::formatCount) ?: "—"
        binding.kpiPoints.kpiValue.setTextColor(requireContext().getColor(R.color.colorGold))
        binding.kpiPoints.kpiCaption.setText(R.string.home_points_caption)
        binding.kpiStreak.kpiValue.text = streak?.let(UiKit::formatCount) ?: "—"
        binding.kpiStreak.kpiCaption.setText(R.string.home_streak_caption)
        binding.kpiXp.kpiCaption.setText(R.string.home_xp_caption)
    }

    private fun showProgression(progression: Progression?) {
        binding.kpiXp.kpiValue.text = progression?.xpTotal?.let(UiKit::formatCount) ?: "—"
        binding.homeLevelTitle.isVisible = progression != null
        binding.progressionCaption.isVisible = progression != null
        if (progression == null) return
        binding.homeLevelTitle.text = LevelText.title(requireContext(), progression)
        binding.progressionCaption.text = LevelText.next(requireContext(), progression)
        binding.levelRing.setProgress(LevelText.fraction(progression))
        binding.levelRing.contentDescription = LevelText.next(requireContext(), progression)
    }

    private fun showChallenge(challenge: Challenge?, category: com.ecochallenge.app.model.Category?) {
        binding.featuredSection.isVisible = challenge != null
        if (challenge == null) return
        binding.featuredCover.background = ContourDrawable(requireContext(), challenge.id)
        binding.featuredImage.loadOrHide(challenge.imageUrl?.takeIf { it.isNotBlank() }?.let(repo::absoluteUrl))
        binding.featuredIcon.setImageResource(UiKit.categoryIcon(category?.icon, category?.name))
        binding.featuredTitle.text = challenge.title
        binding.featuredDescription.text = challenge.description.orEmpty()
        binding.featuredPoints.text = UiKit.points(requireContext(), challenge.points)
        binding.featuredDeadline.text = UiKit.deadline(requireContext(), challenge.endDate)
        val open = View.OnClickListener { startActivity(ChallengeDetailActivity.intent(requireContext(), challenge.id)) }
        binding.featuredCard.setOnClickListener(open)
        binding.btnFeatured.setOnClickListener(open)
    }

    private fun showImpact(impact: ImpactSummary?) {
        val main = impact?.byFactor?.firstOrNull()
        binding.homeImpactValue.text = when {
            impact == null -> getString(R.string.not_available)
            main == null -> getString(R.string.home_impact_none)
            else -> "${UiKit.quantity(main.totalValue, main.unit)} · ${main.label ?: main.code}"
        }
        binding.homeImpactCaption.text = if (main == null) getString(R.string.home_impact_none_caption)
        else resources.getQuantityString(R.plurals.home_impact_caption, impact.calculated, impact.calculated)
    }

    private fun showActivity(participations: List<Participation>, rewards: List<MyReward>) {
        val rows = participations.map { p ->
            val approved = p.status == "APPROVED"
            (p.reviewedAt ?: p.submittedAt).orEmpty() to RowItem(
                icon = UiKit.participationIcon(p.status),
                title = p.challengeTitle ?: getString(R.string.challenge_detail),
                subtitle = UiKit.participationStatus(requireContext(), p.status) + " · " + UiKit.formatDate(p.reviewedAt ?: p.submittedAt),
                trailing = if (approved) "+" + UiKit.points(requireContext(), p.pointsAwarded) else "",
                trailingColor = R.color.colorGold,
                onClick = { startActivity(ChallengeDetailActivity.intent(requireContext(), p.challengeId)) }
            )
        } + rewards.map { r ->
            r.createdAt.orEmpty() to RowItem(
                icon = R.drawable.ic_gift,
                iconColor = R.color.colorGold,
                title = r.rewardName,
                subtitle = getString(R.string.home_reward_obtained, UiKit.formatDate(r.createdAt)),
                trailing = "−" + UiKit.points(requireContext(), r.pointsSpent),
                trailingColor = R.color.colorTextSecondary,
                onClick = { startActivity(Intent(requireContext(), RewardsActivity::class.java)) }
            )
        }
        val recent = rows.sortedByDescending { it.first }.take(4).map { it.second }
        binding.homeActivity.adapter = RowAdapter(recent)
        binding.homeActivityEmpty.isVisible = recent.isEmpty()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
