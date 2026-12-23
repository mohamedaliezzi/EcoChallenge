package com.ecochallenge.app.ui.profile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.BadgeAdapter
import com.ecochallenge.app.adapter.MissionAdapter
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.ActivityProgressBinding
import com.ecochallenge.app.model.Season
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** Gamification complète : missions, badges, saisons et mouvements de points et d'XP. */
class ProgressActivity : AppCompatActivity() {
    enum class Tab(val title: Int) {
        MISSIONS(R.string.gamification_missions),
        BADGES(R.string.badges),
        SEASONS(R.string.gamification_seasons),
        HISTORY(R.string.history)
    }

    private lateinit var binding: ActivityProgressBinding
    private lateinit var state: ScreenState
    private var loading: Job? = null
    private var tab = Tab.MISSIONS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProgressBinding.inflate(layoutInflater)
        setContentView(binding.root)
        UiKit.styleRefresh(binding.progressRefresh)
        binding.progressToolbar.setNavigationOnClickListener { finish() }
        tab = Tab.values()[savedInstanceState?.getInt(EXTRA_TAB) ?: intent.getIntExtra(EXTRA_TAB, 0)]
        Tab.values().forEach { binding.progressTabs.addTab(binding.progressTabs.newTab().setText(it.title), it == tab) }
        binding.progressTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = open(Tab.values()[tab.position])
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        binding.progressRefresh.setOnRefreshListener { load() }
        open(tab)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_TAB, tab.ordinal)
    }

    private fun open(next: Tab) {
        tab = next
        // Chaque onglet repart d'un état vierge : l'ancien contenu ne doit pas rester sous le nouveau titre.
        state = ScreenState(binding.progressState, binding.progressRecycler)
        binding.progressRecycler.adapter = null
        binding.progressRecycler.layoutManager = if (next == Tab.BADGES) GridLayoutManager(this, 3) else LinearLayoutManager(this)
        load()
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            when (tab) {
                Tab.MISSIONS -> loadMissions()
                Tab.BADGES -> loadBadges()
                Tab.SEASONS -> loadSeasons()
                Tab.HISTORY -> loadHistory()
            }
            binding.progressRefresh.isRefreshing = false
        }
    }

    private suspend fun loadMissions() {
        val result = repo.myMissions()
        if (result is Resource.Error) return state.error(result) { load() }
        val order = listOf("ACTIVE", "UPCOMING")
        val missions = (result as Resource.Success).data
            .filter { it.completed || it.status in order }
            .sortedWith(compareBy({ it.completed }, { order.indexOf(it.status) }, { it.endDate ?: "9999" }))
        if (missions.isEmpty()) return state.empty(R.drawable.ic_target, R.string.empty_title, R.string.emptyMissions)
        binding.progressRecycler.adapter = MissionAdapter(missions)
        state.content()
    }

    private suspend fun CoroutineScope.loadBadges() {
        val catalogCall = async { repo.badgesCatalog() }
        val earned = repo.myBadges()
        if (earned is Resource.Error) return state.error(earned) { load() }
        val badges = BadgeAdapter.merge(catalogCall.await().dataOrNull().orEmpty(), (earned as Resource.Success).data)
        if (badges.isEmpty()) return state.empty(R.drawable.ic_award, R.string.empty_title, R.string.emptyBadges)
        binding.progressRecycler.adapter = BadgeAdapter(badges)
        state.content()
    }

    private suspend fun loadSeasons() {
        val result = repo.seasons()
        if (result is Resource.Error) return state.error(result) { load() }
        val seasons = (result as Resource.Success).data.content
        if (seasons.isEmpty()) return state.empty(R.drawable.ic_calendar, R.string.seasons_empty_title, R.string.seasons_empty)
        val today = UiKit.today()
        val current = seasons.firstOrNull { it.startDate.orEmpty().take(10) <= today && it.endDate.orEmpty().take(10) >= today } ?: seasons.first()
        showSeason(current, seasons)
    }

    private suspend fun showSeason(season: Season, seasons: List<Season>) {
        val result = repo.seasonRanking(season.id)
        if (result is Resource.Error) return state.error(result) { load() }
        val myId = repo.tokenStore.userId()
        val header = seasons.map { s ->
            RowItem(
                icon = R.drawable.ic_calendar,
                title = s.name,
                subtitle = getString(R.string.challenge_period_value, UiKit.formatDate(s.startDate), UiKit.formatDate(s.endDate)),
                trailing = if (s.id == season.id) getString(R.string.season_displayed) else "",
                highlighted = s.id == season.id,
                onClick = if (s.id == season.id) null else {
                    { loading?.cancel(); loading = lifecycleScope.launch { showSeason(s, seasons) } }
                }
            )
        }
        val ranking = (result as Resource.Success).data.content.map { r ->
            RowItem(
                icon = if (r.rank <= 3) R.drawable.ic_trophy else R.drawable.ic_profile,
                iconColor = if (r.rank == 1) R.color.colorGold else R.color.colorAccent,
                title = "${r.rank}. ${r.fullName}",
                subtitle = getString(R.string.xp_value, UiKit.formatCount(r.xp)),
                trailing = UiKit.points(this, r.points),
                highlighted = r.userId == myId
            )
        }
        binding.progressRecycler.adapter = RowAdapter(header + ranking)
        state.content()
    }

    private suspend fun CoroutineScope.loadHistory() {
        val xpCall = async { repo.xpHistory() }
        val points = repo.pointsHistory()
        if (points is Resource.Error) return state.error(points) { load() }
        val xp = xpCall.await()
        if (xp is Resource.Error) return state.error(xp) { load() }
        val rows = (points as Resource.Success).data.map { p ->
            p.createdAt.orEmpty() to RowItem(
                icon = if (p.amount < 0) R.drawable.ic_gift else R.drawable.ic_star,
                iconColor = R.color.colorGold,
                title = p.description ?: getString(R.string.points),
                subtitle = UiKit.formatDate(p.createdAt),
                trailing = (if (p.amount < 0) "" else "+") + UiKit.points(this@ProgressActivity, p.amount),
                trailingColor = if (p.amount < 0) R.color.colorTextSecondary else R.color.colorGold
            )
        } + (xp as Resource.Success).data.map { x ->
            x.createdAt.orEmpty() to RowItem(
                icon = R.drawable.ic_sparkles,
                title = x.description ?: getString(R.string.xp),
                subtitle = UiKit.formatDate(x.createdAt),
                trailing = getString(R.string.xp_gain, x.amount)
            )
        }
        if (rows.isEmpty()) return state.empty(R.drawable.ic_sparkles, R.string.empty_title, R.string.history_empty)
        binding.progressRecycler.adapter = RowAdapter(rows.sortedByDescending { it.first }.map { it.second })
        state.content()
    }

    companion object {
        private const val EXTRA_TAB = "extra_tab"
        fun intent(context: Context, tab: Tab) = Intent(context, ProgressActivity::class.java).putExtra(EXTRA_TAB, tab.ordinal)
    }
}
