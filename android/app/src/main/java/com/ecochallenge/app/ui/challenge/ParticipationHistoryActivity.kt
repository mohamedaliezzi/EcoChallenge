package com.ecochallenge.app.ui.challenge

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.ParticipationAdapter
import com.ecochallenge.app.databinding.ActivityParticipationHistoryBinding
import com.ecochallenge.app.model.Participation
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.openEvidence
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Mes participations : statut réel, motif du modérateur, preuve envoyée et nouvelle soumission après un refus. */
class ParticipationHistoryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityParticipationHistoryBinding
    private lateinit var state: ScreenState
    private var participations: List<Participation> = emptyList()
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityParticipationHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.historyState, binding.historyRecycler)
        UiKit.styleRefresh(binding.historyRefresh)
        binding.historyToolbar.setNavigationOnClickListener { finish() }
        binding.historyRecycler.layoutManager = LinearLayoutManager(this)
        binding.historyRefresh.setOnRefreshListener { load() }
        binding.historyFilters.setOnCheckedStateChangeListener { _, _ -> render() }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            val result = repo.myParticipations()
            binding.historyRefresh.isRefreshing = false
            when (result) {
                is Resource.Success -> { participations = result.data; render() }
                is Resource.Error -> state.error(result) { load() }
            }
        }
    }

    private fun render() {
        val status = when (binding.historyFilters.checkedChipId) {
            R.id.historyPending -> "PENDING"
            R.id.historyApproved -> "APPROVED"
            R.id.historyRejected -> "REJECTED"
            else -> null
        }
        val list = participations.filter { status == null || it.status == status }
        if (list.isEmpty()) {
            state.empty(
                R.drawable.ic_leaf, R.string.empty_title,
                if (status == null) R.string.emptyParticipations else R.string.empty_filter
            )
            return
        }
        binding.historyRecycler.adapter = ParticipationAdapter(
            list,
            onOpen = { startActivity(ChallengeDetailActivity.intent(this, it.challengeId)) },
            onEvidence = { openEvidence(binding.root, it) }
        )
        state.content()
    }
}
