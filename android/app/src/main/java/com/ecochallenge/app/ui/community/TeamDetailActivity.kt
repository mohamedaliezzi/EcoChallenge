package com.ecochallenge.app.ui.community

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.ActivityTeamDetailBinding
import com.ecochallenge.app.databinding.DialogInviteBinding
import com.ecochallenge.app.model.TeamDetail
import com.ecochallenge.app.model.UserSearchResult
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TeamDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTeamDetailBinding
    private lateinit var state: ScreenState
    private val teamId: Long by lazy { intent.getLongExtra(EXTRA_TEAM_ID, -1L) }
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeamDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.teamState, binding.teamScroll)
        UiKit.styleRefresh(binding.teamRefresh)
        binding.teamBackground.background = ContourDrawable(this, teamId)
        binding.teamToolbar.setNavigationOnClickListener { finish() }
        binding.teamMembersRecycler.layoutManager = LinearLayoutManager(this)
        binding.teamRefresh.setOnRefreshListener { load() }
        binding.btnInvite.setOnClickListener { showInviteDialog() }
        load()
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            val mineCall = async { repo.myTeam() }
            val result = repo.team(teamId)
            val mine = mineCall.await().dataOrNull()
            binding.teamRefresh.isRefreshing = false
            when (result) {
                is Resource.Success -> { show(result.data, myTeamId = mine?.team?.id, known = mine != null); state.content() }
                is Resource.Error -> state.error(result) { load() }
            }
        }
    }

    private fun show(team: TeamDetail, myTeamId: Long?, known: Boolean) {
        val myId = repo.tokenStore.userId()
        val member = team.members.any { it.id == myId }
        val owner = team.ownerId == myId
        binding.teamDetailName.text = team.name
        binding.teamDetailOwner.text = getString(R.string.team_owner, team.ownerName.orEmpty())
        binding.teamDetailDescription.text = team.description
        binding.teamDetailDescription.isVisible = !team.description.isNullOrBlank()
        binding.teamDetailPoints.text = listOf(
            resources.getQuantityString(R.plurals.team_members_count, team.members.size, team.members.size),
            UiKit.points(this, team.members.sumOf { it.totalPoints })
        ).joinToString(" · ")
        binding.btnInvite.isVisible = owner
        val hint = when {
            owner && team.members.size > 1 -> R.string.error_owner_cannot_leave
            !member && myTeamId != null -> R.string.team_only_one
            else -> 0
        }
        binding.teamMembershipHint.isVisible = hint != 0
        if (hint != 0) binding.teamMembershipHint.setText(hint)
        binding.btnTeamMembership.isVisible = hint == 0 && (member || known)
        binding.btnTeamMembership.setText(
            when { owner -> R.string.team_delete; member -> R.string.leave_team; else -> R.string.join_team }
        )
        binding.btnTeamMembership.setOnClickListener {
            when {
                owner -> confirm(R.string.team_delete, R.string.team_delete_confirm) { leave(closesTeam = true) }
                member -> confirm(R.string.leave_team, R.string.team_leave_confirm) { leave(closesTeam = false) }
                else -> join()
            }
        }
        binding.teamMembersRecycler.adapter = RowAdapter(team.members.sortedByDescending { it.totalPoints }.map { m ->
            RowItem(
                icon = R.drawable.ic_profile,
                title = m.fullName,
                subtitle = listOfNotNull(
                    getString(if (m.role == "OWNER") R.string.team_role_owner else R.string.team_role_member),
                    m.city?.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                trailing = UiKit.points(this, m.totalPoints),
                highlighted = m.id == myId
            )
        })
    }

    private fun confirm(@StringRes title: Int, @StringRes message: Int, action: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(title) { _, _ -> action() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun join() = act(R.string.team_joined) { repo.joinTeam(teamId) }

    private fun leave(closesTeam: Boolean) = act(if (closesTeam) 0 else R.string.team_left) { repo.leaveTeam(teamId) }

    /** @param success message affiché ; 0 si l'équipe n'existe plus et que l'écran doit se fermer. */
    private fun act(@StringRes success: Int, call: suspend () -> Resource<Unit>) {
        binding.btnTeamMembership.isEnabled = false
        lifecycleScope.launch {
            val result = call()
            binding.btnTeamMembership.isEnabled = true
            when (result) {
                is Resource.Success -> if (success == 0) finish() else { UiKit.message(binding.root, success); load() }
                is Resource.Error -> UiKit.error(binding.root, result) { act(success, call) }
            }
        }
    }

    private fun showInviteDialog() {
        val form = DialogInviteBinding.inflate(layoutInflater)
        form.inviteResults.layoutManager = LinearLayoutManager(this)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.team_invite)
            .setView(form.root)
            .setNegativeButton(R.string.close, null)
            .show()
        var search: Job? = null
        form.inviteSearch.doAfterTextChanged { text ->
            search?.cancel()
            val query = text?.toString()?.trim().orEmpty()
            search = lifecycleScope.launch {
                if (query.length < 2) {
                    form.inviteMessage.setText(R.string.invite_search_help)
                    form.inviteResults.adapter = null
                    return@launch
                }
                delay(350)
                when (val result = repo.searchUsers(query)) {
                    is Resource.Success -> {
                        form.inviteMessage.text = resources.getQuantityString(R.plurals.invite_results, result.data.size, result.data.size)
                        form.inviteResults.adapter = RowAdapter(result.data.map { user -> inviteRow(user, form) })
                    }
                    is Resource.Error -> form.inviteMessage.text = result.message
                }
            }
        }
        dialog.setOnDismissListener { search?.cancel() }
    }

    private fun inviteRow(user: UserSearchResult, form: DialogInviteBinding): RowItem {
        val available = user.inTeam == 0
        return RowItem(
            icon = if (available) R.drawable.ic_user_plus else R.drawable.ic_users,
            title = user.fullName,
            subtitle = if (available) user.city.orEmpty() else getString(R.string.error_invitee_in_team),
            onClick = if (!available) null else {
                {
                    lifecycleScope.launch {
                        form.inviteMessage.text = when (val result = repo.inviteToTeam(teamId, user.id)) {
                            is Resource.Success -> getString(R.string.invite_sent, user.fullName)
                            is Resource.Error -> result.message
                        }
                    }
                }
            }
        )
    }

    companion object {
        private const val EXTRA_TEAM_ID = "extra_team_id"
        fun intent(context: Context, teamId: Long) =
            Intent(context, TeamDetailActivity::class.java).putExtra(EXTRA_TEAM_ID, teamId)
    }
}
