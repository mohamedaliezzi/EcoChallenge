package com.ecochallenge.app.ui.challenge

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.ChallengeAdapter
import com.ecochallenge.app.adapter.ChallengeListItem
import com.ecochallenge.app.databinding.FragmentExploreBinding
import com.ecochallenge.app.model.Category
import com.ecochallenge.app.model.Challenge
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.main.TabFragment
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.chip.Chip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Explorer : défis ouverts aujourd'hui, recherche côté serveur et filtres combinables. */
class ChallengesFragment : TabFragment() {
    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!
    private lateinit var state: ScreenState
    private var searchJob: Job? = null
    private var categories: List<Category> = emptyList()
    private var challenges: List<Challenge> = emptyList()
    private var favoriteIds: Set<Long> = emptySet()
    private var categoryId: Long? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        state = ScreenState(binding.exploreState, binding.exploreRecycler)
        categoryId = savedInstanceState?.getLong(STATE_CATEGORY)?.takeIf { it > 0 } ?: categoryId
        UiKit.styleRefresh(binding.exploreRefresh)
        binding.exploreRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.exploreRefresh.setOnRefreshListener { load() }
        binding.exploreFilters.setOnCheckedStateChangeListener { _, _ -> render() }
        binding.exploreCategories.setOnCheckedStateChangeListener { group, ids ->
            categoryId = ids.firstOrNull()?.let { group.findViewById<Chip>(it)?.tag as? Long }
            render()
        }
        binding.btnMyParticipations.setOnClickListener {
            startActivity(Intent(requireContext(), ParticipationHistoryActivity::class.java))
        }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // Branché après la restauration du texte pour ne pas lancer une recherche à chaque rotation.
        binding.exploreSearch.doAfterTextChanged {
            searchJob?.cancel()
            searchJob = viewLifecycleOwner.lifecycleScope.launch {
                delay(350)
                load()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_CATEGORY, categoryId ?: 0L)
    }

    override suspend fun CoroutineScope.refresh() {
        state.loading()
        val query = binding.exploreSearch.text?.toString()?.trim().orEmpty()
        val challengesCall = async { repo.challenges(q = query.ifBlank { null }, status = "ACTIVE") }
        val categoriesCall = async { repo.categories() }
        val favoritesCall = async { repo.favorites() }
        val result = challengesCall.await()
        categoriesCall.await().dataOrNull()?.takeIf { it != categories }?.let { showCategories(it) }
        favoritesCall.await().dataOrNull()?.let { list -> favoriteIds = list.map { it.id }.toSet() }
        binding.exploreRefresh.isRefreshing = false
        when (result) {
            is Resource.Success -> {
                val today = UiKit.today()
                challenges = result.data.filter { it.isOpen(today) }
                render()
            }
            is Resource.Error -> state.error(result) { load() }
        }
    }

    private fun showCategories(list: List<Category>) {
        categories = list
        val selected = categoryId
        binding.exploreCategories.removeAllViews()
        list.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_chip, binding.exploreCategories, false) as Chip
            chip.id = View.generateViewId()
            chip.tag = category.id
            chip.text = category.name
            chip.setChipIconResource(UiKit.categoryIcon(category.icon, category.name))
            binding.exploreCategories.addView(chip)
            if (category.id == selected) chip.isChecked = true
        }
    }

    private fun render() {
        val difficulties = buildSet {
            if (binding.chipEasy.isChecked) add("EASY")
            if (binding.chipMedium.isChecked) add("MEDIUM")
            if (binding.chipHard.isChecked) add("HARD")
        }
        var list = challenges
        if (difficulties.isNotEmpty()) list = list.filter { it.difficulty in difficulties }
        categoryId?.let { id -> list = list.filter { it.categoryId == id } }
        if (binding.chipFavorites.isChecked) list = list.filter { it.id in favoriteIds }
        if (binding.chipEndingSoon.isChecked) list = list.sortedBy { it.endDate ?: "9999" }
        binding.exploreCount.text = resources.getQuantityString(R.plurals.explore_count, list.size, list.size)
        if (list.isEmpty()) {
            state.empty(R.drawable.ic_search, R.string.empty_title, R.string.emptyChallenges, R.string.filter_reset) { resetFilters() }
            return
        }
        val scroll = binding.exploreRecycler.layoutManager?.onSaveInstanceState()
        binding.exploreRecycler.adapter = ChallengeAdapter(list.map { c ->
            ChallengeListItem(
                challenge = c,
                isFavorite = c.id in favoriteIds,
                category = categories.firstOrNull { it.id == c.categoryId },
                imageUrl = c.imageUrl?.takeIf { it.isNotBlank() }?.let(repo::absoluteUrl),
                onClick = { startActivity(ChallengeDetailActivity.intent(requireContext(), c.id)) },
                onFavorite = { toggleFavorite(c) }
            )
        })
        binding.exploreRecycler.layoutManager?.onRestoreInstanceState(scroll)
        state.content()
    }

    private fun resetFilters() {
        binding.exploreFilters.clearCheck()
        binding.exploreCategories.clearCheck()
        if (!binding.exploreSearch.text.isNullOrEmpty()) binding.exploreSearch.setText("")
        render()
    }

    private fun toggleFavorite(challenge: Challenge) {
        viewLifecycleOwner.lifecycleScope.launch {
            val remove = challenge.id in favoriteIds
            when (val result = if (remove) repo.removeFavorite(challenge.id) else repo.addFavorite(challenge.id)) {
                is Resource.Success -> {
                    favoriteIds = if (remove) favoriteIds - challenge.id else favoriteIds + challenge.id
                    render()
                }
                is Resource.Error -> UiKit.error(binding.root, result) { toggleFavorite(challenge) }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        categories = emptyList()
        _binding = null
    }

    private companion object { const val STATE_CATEGORY = "category" }
}
