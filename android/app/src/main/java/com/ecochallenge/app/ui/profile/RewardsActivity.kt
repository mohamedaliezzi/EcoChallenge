package com.ecochallenge.app.ui.profile

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.RewardAdapter
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.ActivityRewardsBinding
import com.ecochallenge.app.model.Reward
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class RewardsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityRewardsBinding
    private lateinit var state: ScreenState
    private var balance: Int? = null
    private var redeeming = false
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRewardsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.rewardsState, binding.rewardsScroll)
        UiKit.styleRefresh(binding.rewardsRefresh)
        binding.rewardsBackground.background = ContourDrawable(this, seed = 33)
        binding.rewardsToolbar.setNavigationOnClickListener { finish() }
        binding.rewardsCatalogRecycler.layoutManager = LinearLayoutManager(this)
        binding.rewardsMineRecycler.layoutManager = LinearLayoutManager(this)
        binding.rewardsRefresh.setOnRefreshListener { load() }
        load()
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            val balanceCall = async { repo.pointsBalance() }
            val mineCall = async { repo.myRewards() }
            val catalog = repo.rewards()
            balance = balanceCall.await().dataOrNull()?.totalPoints
            val mine = mineCall.await().dataOrNull().orEmpty()
            binding.rewardsRefresh.isRefreshing = false
            if (catalog is Resource.Error) {
                state.error(catalog) { load() }
                return@launch
            }
            val rewards = (catalog as Resource.Success).data
            binding.rewardsBalance.text = balance?.let { UiKit.points(this@RewardsActivity, it) } ?: "—"
            binding.rewardsCatalogRecycler.adapter = RewardAdapter(rewards, balance, repo::absoluteUrl) { confirm(it) }
            binding.rewardsCatalogEmpty.isVisible = rewards.isEmpty()
            binding.rewardsMineEmpty.isVisible = mine.isEmpty()
            binding.rewardsMineRecycler.adapter = RowAdapter(mine.map { r ->
                RowItem(
                    icon = R.drawable.ic_gift,
                    iconColor = R.color.colorGold,
                    title = r.rewardName,
                    subtitle = getString(R.string.home_reward_obtained, UiKit.formatDate(r.createdAt)),
                    trailing = "−" + UiKit.points(this@RewardsActivity, r.pointsSpent),
                    trailingColor = R.color.colorTextSecondary
                )
            })
            state.content()
        }
    }

    private fun confirm(reward: Reward) {
        val cost = UiKit.points(this, reward.pointsCost)
        val message = balance?.let { getString(R.string.rewards_confirm_balance, cost, UiKit.points(this, it - reward.pointsCost)) }
            ?: getString(R.string.rewards_confirm, cost)
        MaterialAlertDialogBuilder(this)
            .setTitle(reward.name)
            .setMessage(message)
            .setPositiveButton(R.string.rewards_redeem) { _, _ -> redeem(reward) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun redeem(reward: Reward) {
        if (redeeming) return
        redeeming = true
        lifecycleScope.launch {
            val result = repo.redeem(reward.id)
            redeeming = false
            when (result) {
                is Resource.Success ->
                    UiKit.message(binding.root, getString(R.string.rewards_redeemed, UiKit.points(this@RewardsActivity, result.data.remainingPoints)))
                // Pas de « Réessayer » : après une coupure, l'échange a pu aboutir. L'historique rechargé fait foi.
                is Resource.Error -> UiKit.message(binding.root, result.message)
            }
            load()
        }
    }
}
