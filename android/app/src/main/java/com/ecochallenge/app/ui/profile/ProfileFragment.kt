package com.ecochallenge.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.BadgeAdapter
import com.ecochallenge.app.databinding.FragmentProfileBinding
import com.ecochallenge.app.model.User
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.challenge.ParticipationHistoryActivity
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.main.LevelText
import com.ecochallenge.app.ui.main.TabFragment
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.ecochallenge.app.util.loadOrHide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async

class ProfileFragment : TabFragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var state: ScreenState

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        state = ScreenState(binding.profileState, binding.profileScroll)
        UiKit.styleRefresh(binding.profileRefresh)
        binding.heroBackground.background = ContourDrawable(requireContext(), seed = 5)
        binding.profileBadgesRecycler.layoutManager = GridLayoutManager(requireContext(), BADGES_SHOWN)
        binding.profileRefresh.setOnRefreshListener { load() }
        binding.btnAllBadges.setOnClickListener { startActivity(ProgressActivity.intent(requireContext(), ProgressActivity.Tab.BADGES)) }
        binding.btnProgress.setOnClickListener { startActivity(ProgressActivity.intent(requireContext(), ProgressActivity.Tab.MISSIONS)) }
        binding.btnParticipations.setOnClickListener { open(ParticipationHistoryActivity::class.java) }
        binding.btnRewards.setOnClickListener { open(RewardsActivity::class.java) }
        binding.btnEditProfile.setOnClickListener { open(EditProfileActivity::class.java) }
        binding.btnSettings.setOnClickListener { open(SettingsActivity::class.java) }
        binding.btnLogout.setOnClickListener { AccountActions.confirmLogout(requireActivity() as AppCompatActivity) }
    }

    private fun open(screen: Class<*>) = startActivity(Intent(requireContext(), screen))

    override suspend fun CoroutineScope.refresh() {
        state.loading()
        val progressionCall = async { repo.progression() }
        val balanceCall = async { repo.pointsBalance() }
        val statsCall = async { repo.stats() }
        val badgesCall = async { repo.myBadges() }
        val catalogCall = async { repo.badgesCatalog() }
        val profile = repo.profile()
        if (profile is Resource.Error) {
            binding.profileRefresh.isRefreshing = false
            state.error(profile) { load() }
            return
        }
        showIdentity((profile as Resource.Success).data)

        val progression = progressionCall.await().dataOrNull()
        binding.profileLevel.isVisible = progression != null
        if (progression != null) {
            binding.profileLevel.text = LevelText.title(requireContext(), progression)
            binding.levelRing.setProgress(LevelText.fraction(progression))
            binding.levelRing.contentDescription = LevelText.next(requireContext(), progression)
        }
        val approved = (statsCall.await().dataOrNull()?.get("approvedParticipations") as? Number)?.toInt()
        binding.statApproved.kpiValue.text = approved?.let(UiKit::formatCount) ?: "—"
        binding.statApproved.kpiCaption.setText(R.string.profile_stat_approved)
        binding.statPoints.kpiValue.text = balanceCall.await().dataOrNull()?.totalPoints?.let(UiKit::formatCount) ?: "—"
        binding.statPoints.kpiValue.setTextColor(requireContext().getColor(R.color.colorGold))
        binding.statPoints.kpiCaption.setText(R.string.home_points_caption)
        val earned = badgesCall.await().dataOrNull()
        binding.statBadges.kpiValue.text = earned?.size?.let(UiKit::formatCount) ?: "—"
        binding.statBadges.kpiCaption.setText(R.string.badges)
        binding.profileBadgesRecycler.adapter = BadgeAdapter(
            BadgeAdapter.merge(catalogCall.await().dataOrNull().orEmpty(), earned.orEmpty()).take(BADGES_SHOWN)
        )
        binding.profileRefresh.isRefreshing = false
        state.content()
    }

    private fun showIdentity(user: User) {
        binding.levelRing.label = UiKit.initials(user.fullName)
        binding.avatarImage.loadOrHide(user.avatarUrl)
        binding.profileName.text = user.fullName
        binding.profileMeta.text = listOfNotNull(user.email, user.city?.takeIf { it.isNotBlank() }).joinToString(" · ")
        binding.profileBio.text = user.bio
        binding.profileBio.isVisible = !user.bio.isNullOrBlank()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object { const val BADGES_SHOWN = 3 }
}
