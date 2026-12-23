package com.ecochallenge.app.ui.main

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivityMainBinding
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.ui.challenge.ChallengesFragment
import com.ecochallenge.app.ui.notifications.NotificationCenterActivity
import com.ecochallenge.app.ui.profile.ProfileFragment
import com.ecochallenge.app.ui.profile.SettingsActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.UiKit
import com.google.android.material.transition.MaterialFadeThrough
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), MainHost {
    private lateinit var binding: ActivityMainBinding
    private val fragments = mutableMapOf<Int, Fragment>()
    private var activeTabId: Int = R.id.nav_home
    private var connectivityManager: ConnectivityManager? = null
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = runOnUiThread { updateOfflineBanner() }
        override fun onLost(network: Network) = runOnUiThread { updateOfflineBanner() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!repo.tokenStore.hasSession()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.mainToolbar)

        connectivityManager = getSystemService(ConnectivityManager::class.java)
        connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        updateOfflineBanner()

        // Après une rotation ou un changement de thème, les fragments existent déjà : on les reprend tels quels.
        val transaction = supportFragmentManager.beginTransaction()
        TABS.forEach { (name, tab) ->
            val fragment = supportFragmentManager.findFragmentByTag(name)
                ?: tab.create().also { transaction.add(R.id.mainContainer, it, name) }
            fragments[tab.id] = fragment
            transaction.hide(fragment)
        }
        transaction.commitNow()

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationCenterActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        selectTab(TABS[repo.prefs.lastTab]?.id ?: R.id.nav_home)
    }

    override fun onResume() {
        super.onResume()
        if (connectivityManager == null) return
        updateOfflineBanner()
        refreshUnread()
    }

    /** Passe par la barre de navigation pour que l'onglet affiché et l'onglet surligné restent identiques. */
    override fun selectTab(tabId: Int) {
        binding.bottomNav.selectedItemId = tabId
    }

    private fun showTab(tabId: Int) {
        val next = fragments[tabId] ?: return
        if (!next.isHidden) return
        supportFragmentManager.beginTransaction().apply {
            fragments[activeTabId]?.takeIf { it !== next }?.let { hide(it) }
            if (!UiKit.isReducedMotion(this@MainActivity)) {
                next.enterTransition = MaterialFadeThrough().apply { duration = 200 }
            }
            show(next)
            commitAllowingStateLoss()
        }
        activeTabId = tabId
        binding.mainToolbar.title = when (tabId) {
            R.id.nav_home -> getString(R.string.nav_home)
            R.id.nav_explore -> getString(R.string.nav_explore)
            R.id.nav_community -> getString(R.string.nav_community)
            R.id.nav_impact -> getString(R.string.nav_impact)
            R.id.nav_profile -> getString(R.string.nav_profile)
            else -> getString(R.string.app_name)
        }
        repo.prefs.lastTab = TABS.entries.first { it.value.id == tabId }.key
    }

    fun updateUnreadBadge(count: Int) {
        binding.notificationBadge.visibility = if (count > 0) View.VISIBLE else View.GONE
        binding.notificationBadge.text = if (count > 99) "99+" else count.toString()
        binding.btnNotifications.contentDescription =
            if (count > 0) getString(R.string.cd_notifications_unread, count) else getString(R.string.cd_notifications)
    }

    private fun refreshUnread() {
        lifecycleScope.launch {
            when (val result = repo.unreadCount()) {
                is Resource.Success -> updateUnreadBadge(result.data["count"] ?: 0)
                is Resource.Error -> Unit
            }
        }
    }

    private fun updateOfflineBanner() {
        val manager = connectivityManager ?: return
        val network = manager.activeNetwork
        val caps = network?.let { manager.getNetworkCapabilities(it) }
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        binding.offlineBanner.visibility = if (online) View.GONE else View.VISIBLE
    }

    override fun onDestroy() {
        connectivityManager?.unregisterNetworkCallback(networkCallback)
        super.onDestroy()
    }

    private class Tab(val id: Int, val create: () -> Fragment)

    private companion object {
        /** Les noms servent d'étiquettes de fragments et de préférence : ils survivent aux recompilations. */
        val TABS = linkedMapOf(
            "nav_home" to Tab(R.id.nav_home) { HomeFragment() },
            "nav_explore" to Tab(R.id.nav_explore) { ChallengesFragment() },
            "nav_community" to Tab(R.id.nav_community) { CommunityFragment() },
            "nav_impact" to Tab(R.id.nav_impact) { ImpactFragment() },
            "nav_profile" to Tab(R.id.nav_profile) { ProfileFragment() }
        )
    }
}
