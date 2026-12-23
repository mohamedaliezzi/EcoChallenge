package com.ecochallenge.app.ui.main

import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Onglet principal : ne charge ses données que lorsqu'il est visible, et les actualise à chaque retour. */
abstract class TabFragment : Fragment() {
    private var loading: Job? = null

    /** Un seul chargement à la fois, annulé avec la vue : aucun accès au binding après sa destruction. */
    protected abstract suspend fun CoroutineScope.refresh()

    fun load() {
        if (view == null) return
        loading?.cancel()
        loading = viewLifecycleOwner.lifecycleScope.launch { refresh() }
    }

    override fun onResume() {
        super.onResume()
        if (!isHidden) load()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (!hidden) load()
    }
}
