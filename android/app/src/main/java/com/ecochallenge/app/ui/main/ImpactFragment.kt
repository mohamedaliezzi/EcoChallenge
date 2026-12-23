package com.ecochallenge.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.FragmentImpactBinding
import com.ecochallenge.app.model.ImpactHistoryEntry
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async

class ImpactFragment : TabFragment() {
    private var _binding: FragmentImpactBinding? = null
    private val binding get() = _binding!!
    private lateinit var state: ScreenState
    private var history: List<ImpactHistoryEntry> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentImpactBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        state = ScreenState(binding.impactState, binding.impactScroll)
        UiKit.styleRefresh(binding.impactRefresh)
        binding.impactBackground.background = ContourDrawable(requireContext(), seed = 21)
        binding.impactFactorsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.impactHistoryRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.impactRefresh.setOnRefreshListener { load() }
        binding.impactPeriods.setOnCheckedStateChangeListener { _, _ -> render() }
    }

    override suspend fun CoroutineScope.refresh() {
        state.loading()
        val statsCall = async { repo.stats() }
        val historyResult = repo.impactHistory()
        binding.impactRefresh.isRefreshing = false
        if (historyResult is Resource.Error) {
            state.error(historyResult) { load() }
            return
        }
        history = (historyResult as Resource.Success).data
        val approved = (statsCall.await().dataOrNull()?.get("approvedParticipations") as? Number)?.toInt()
        binding.treeRings.count = approved ?: 0
        binding.impactCount.text = approved?.let(UiKit::formatCount) ?: "—"
        binding.impactCountCaption.text = resources.getQuantityString(R.plurals.impact_actions, approved ?: 0)
        render()
        state.content()
    }

    /** Totaux par période, additionnés à partir des seuls calculs validés et figés par le serveur. */
    private fun render() {
        val today = UiKit.today()
        val prefix = when (binding.impactPeriods.checkedChipId) {
            R.id.impactMonth -> today.take(7)
            R.id.impactYear -> today.take(4)
            else -> ""
        }
        val entries = history.filter { it.calculatedAt.orEmpty().startsWith(prefix) }
        val factors = entries.groupBy { it.factorCode to it.factorUnit }
        binding.impactFactorsRecycler.adapter = RowAdapter(factors.values.map { group ->
            val factor = group.first()
            RowItem(
                icon = R.drawable.ic_leaf,
                title = factor.factorLabel ?: factor.factorCode,
                subtitle = resources.getQuantityString(R.plurals.home_impact_caption, group.size, group.size),
                trailing = UiKit.quantity(group.sumOf { it.value ?: 0.0 }, factor.factorUnit)
            )
        })
        binding.impactEmpty.isVisible = entries.isEmpty()
        binding.impactHistoryTitle.isVisible = entries.isNotEmpty()
        binding.impactHistoryRecycler.adapter = RowAdapter(entries.map { entry ->
            RowItem(
                icon = R.drawable.ic_impact,
                title = entry.factorLabel ?: entry.factorCode,
                subtitle = UiKit.formatDate(entry.calculatedAt),
                trailing = UiKit.quantity(entry.value, entry.factorUnit),
                showChevron = true,
                onClick = { explain(entry) }
            )
        })
    }

    /** Rend le calcul vérifiable : quantité, facteur, version et source tels qu'enregistrés à la validation. */
    private fun explain(entry: ImpactHistoryEntry) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(entry.factorLabel ?: entry.factorCode)
            .setMessage(
                listOfNotNull(
                    getString(
                        R.string.impact_formula, UiKit.formatNumber(entry.quantity),
                        entry.factorValue?.toString()?.replace('.', ',') ?: "—",
                        UiKit.quantity(entry.value, entry.factorUnit)
                    ),
                    entry.factorVersion?.let { getString(R.string.impact_factor_version, it) },
                    entry.factorSource?.let { getString(R.string.impact_source, it) }
                ).joinToString("\n\n")
            )
            .setPositiveButton(R.string.close, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
