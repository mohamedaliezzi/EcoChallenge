package com.ecochallenge.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.DialogTeamBinding
import com.ecochallenge.app.databinding.FragmentCommunityBinding
import com.ecochallenge.app.model.LeaderboardEntry
import com.ecochallenge.app.model.MyTeam
import com.ecochallenge.app.model.TeamInvitation
import com.ecochallenge.app.model.TeamLeaderboardEntry
import com.ecochallenge.app.model.TeamSummary
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.community.TeamDetailActivity
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class CommunityFragment : TabFragment() {
    private var _binding: FragmentCommunityBinding? = null
    private val binding get() = _binding!!
    private lateinit var state: ScreenState

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCommunityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        state = ScreenState(binding.communityState, binding.communityScroll)
        UiKit.styleRefresh(binding.communityRefresh)
        binding.teamBackground.background = ContourDrawable(requireContext(), seed = 12)
        listOf(binding.leaderboardRecycler, binding.teamLeaderboardRecycler, binding.teamsRecycler, binding.invitationsRecycler)
            .forEach { it.layoutManager = LinearLayoutManager(requireContext()) }
        listOf(R.string.community_ranking_tab, R.string.community_teams, R.string.invitations)
            .forEach { binding.communityTabs.addTab(binding.communityTabs.newTab().setText(it)) }
        binding.communityTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = showSection(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) { binding.communityScroll.smoothScrollTo(0, 0) }
        })
        binding.communityTabs.getTabAt(savedInstanceState?.getInt(STATE_TAB) ?: 0)?.select()
        showSection(binding.communityTabs.selectedTabPosition)
        binding.communityRefresh.setOnRefreshListener { load() }
        binding.periodChips.setOnCheckedStateChangeListener { _, _ -> load() }
        binding.btnCreateTeam.setOnClickListener { showCreateTeamDialog() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        _binding?.let { outState.putInt(STATE_TAB, it.communityTabs.selectedTabPosition) }
    }

    private fun showSection(position: Int) {
        binding.rankingSection.isVisible = position == 0
        binding.teamsSection.isVisible = position == 1
        binding.invitationsSection.isVisible = position == 2
        binding.communityScroll.scrollTo(0, 0)
    }

    private fun period() = when (binding.periodChips.checkedChipId) {
        R.id.periodWeek -> "week"
        R.id.periodMonth -> "month"
        else -> "all"
    }

    override suspend fun CoroutineScope.refresh() {
        state.loading()
        val period = period()
        val boardCall = async { repo.leaderboard(period) }
        val teamBoardCall = async { repo.teamLeaderboard(period) }
        val teamsCall = async { repo.teams() }
        val myTeamCall = async { repo.myTeam() }
        val invitationsCall = async { repo.myInvitations() }

        val board = boardCall.await()
        if (board is Resource.Error) {
            binding.communityRefresh.isRefreshing = false
            state.error(board) { load() }
            return
        }
        val mine = myTeamCall.await().dataOrNull()
        val teams = teamsCall.await().dataOrNull().orEmpty()
        showLeaderboard((board as Resource.Success).data)
        showTeamLeaderboard(teamBoardCall.await().dataOrNull().orEmpty(), mine?.team?.id)
        showMyTeam(mine, teams)
        showTeams(teams, mine?.team?.id)
        showInvitations(invitationsCall.await().dataOrNull().orEmpty().filter { it.status == "PENDING" })
        binding.communityRefresh.isRefreshing = false
        state.content()
    }

    private fun showLeaderboard(entries: List<LeaderboardEntry>) {
        val myId = repo.tokenStore.userId()
        val myIndex = entries.indexOfFirst { it.userId == myId }
        binding.myPosition.text = if (myIndex >= 0)
            getString(R.string.your_position_points, myIndex + 1, UiKit.points(requireContext(), entries[myIndex].points))
        else getString(R.string.your_position_outside)

        val podium = binding.podium
        bindPodium(podium.podium1, podium.podium1Name, podium.podium1Points, entries.getOrNull(0))
        bindPodium(podium.podium2, podium.podium2Name, podium.podium2Points, entries.getOrNull(1))
        bindPodium(podium.podium3, podium.podium3Name, podium.podium3Points, entries.getOrNull(2))
        binding.leaderboardRecycler.adapter = RowAdapter(entries.withIndex().drop(PODIUM_SIZE).map { (index, e) ->
            RowItem(
                icon = R.drawable.ic_profile,
                title = "${index + 1}. ${e.fullName}",
                subtitle = e.city.orEmpty(),
                trailing = UiKit.points(requireContext(), e.points),
                highlighted = e.userId == myId
            )
        })
    }

    private fun bindPodium(column: View, name: TextView, points: TextView, entry: LeaderboardEntry?) {
        column.isInvisible = entry == null
        name.text = entry?.fullName
        points.text = entry?.let { UiKit.points(requireContext(), it.points) }
    }

    private fun showTeamLeaderboard(entries: List<TeamLeaderboardEntry>, myTeamId: Long?) {
        binding.teamLeaderboardRecycler.adapter = RowAdapter(
            if (entries.isEmpty()) listOf(RowItem(icon = R.drawable.ic_users, title = getString(R.string.emptyTeams)))
            else entries.mapIndexed { index, e ->
                RowItem(
                    icon = R.drawable.ic_users,
                    title = "${index + 1}. ${e.name}",
                    subtitle = resources.getQuantityString(R.plurals.team_members_count, e.members, e.members),
                    trailing = UiKit.points(requireContext(), e.points),
                    highlighted = e.teamId == myTeamId,
                    onClick = { startActivity(TeamDetailActivity.intent(requireContext(), e.teamId)) }
                )
            }
        )
    }

    private fun showMyTeam(mine: MyTeam?, teams: List<TeamSummary>) {
        val team = mine?.team
        binding.myTeamCard.isVisible = team != null
        // Sans réponse du serveur, on ne propose pas de créer une équipe à quelqu'un qui en a peut-être une.
        binding.noTeamBlock.isVisible = mine != null && team == null
        if (team == null) return
        val points = teams.firstOrNull { it.id == team.id }?.points
        binding.myTeamName.text = team.name
        binding.myTeamMeta.text = listOfNotNull(
            resources.getQuantityString(R.plurals.team_members_count, team.members.size, team.members.size),
            points?.let { UiKit.points(requireContext(), it) },
            getString(if (mine.role == "OWNER") R.string.team_role_owner else R.string.team_role_member)
        ).joinToString(" · ")
        binding.myTeamCard.setOnClickListener { startActivity(TeamDetailActivity.intent(requireContext(), team.id)) }
    }

    private fun showTeams(teams: List<TeamSummary>, myTeamId: Long?) {
        binding.teamsEmpty.isVisible = teams.isEmpty()
        binding.teamsRecycler.adapter = RowAdapter(teams.map { t ->
            RowItem(
                icon = R.drawable.ic_users,
                title = t.name,
                subtitle = resources.getQuantityString(R.plurals.team_members_count, t.membersCount, t.membersCount),
                trailing = UiKit.points(requireContext(), t.points),
                showChevron = true,
                highlighted = t.id == myTeamId,
                onClick = { startActivity(TeamDetailActivity.intent(requireContext(), t.id)) }
            )
        })
    }

    private fun showInvitations(invitations: List<TeamInvitation>) {
        binding.communityTabs.getTabAt(2)?.apply {
            if (invitations.isEmpty()) removeBadge()
            else orCreateBadge.apply {
                number = invitations.size
                backgroundColor = requireContext().getColor(R.color.emerald_gold)
                badgeTextColor = requireContext().getColor(R.color.emerald_dark)
            }
        }
        binding.invitationsEmpty.isVisible = invitations.isEmpty()
        binding.invitationsRecycler.adapter = RowAdapter(invitations.map { inv ->
            RowItem(
                icon = R.drawable.ic_user_plus,
                title = inv.teamName ?: getString(R.string.invitations),
                subtitle = inv.inviterName?.let { getString(R.string.invitation_from, it, UiKit.formatDate(inv.createdAt)) }
                    ?: UiKit.formatDate(inv.createdAt),
                showChevron = true,
                onClick = { confirmInvitation(inv) }
            )
        })
    }

    private fun confirmInvitation(invitation: TeamInvitation) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.invitation_title, invitation.teamName.orEmpty()))
            .setMessage(R.string.invitation_message)
            .setPositiveButton(R.string.invitation_accept) { _, _ -> respondInvitation(invitation.id, true) }
            .setNegativeButton(R.string.invitation_decline) { _, _ -> respondInvitation(invitation.id, false) }
            .setNeutralButton(R.string.later, null)
            .show()
    }

    private fun respondInvitation(id: Long, accept: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = repo.respondInvitation(id, accept)) {
                is Resource.Success -> {
                    UiKit.message(binding.root, if (accept) R.string.team_joined else R.string.invitation_declined)
                    load()
                }
                is Resource.Error -> UiKit.error(binding.root, result) { respondInvitation(id, accept) }
            }
        }
    }

    private fun showCreateTeamDialog() {
        val form = DialogTeamBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.create_team)
            .setView(form.root)
            .setPositiveButton(R.string.create_team, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val name = form.teamNameInput.text?.toString()?.trim().orEmpty()
            form.teamNameLayout.error = if (name.isBlank()) getString(R.string.team_name_required) else null
            if (name.isBlank()) return@setOnClickListener
            submit.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                when (val result = repo.createTeam(name, form.teamDescriptionInput.text?.toString()?.trim().orEmpty())) {
                    is Resource.Success -> {
                        dialog.dismiss()
                        UiKit.message(binding.root, R.string.team_created)
                        load()
                    }
                    is Resource.Error -> {
                        submit.isEnabled = true
                        form.teamNameLayout.error = result.message
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val PODIUM_SIZE = 3
        const val STATE_TAB = "community_tab"
    }
}
