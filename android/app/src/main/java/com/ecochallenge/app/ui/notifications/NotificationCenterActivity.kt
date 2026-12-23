package com.ecochallenge.app.ui.notifications

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.RowAdapter
import com.ecochallenge.app.adapter.RowItem
import com.ecochallenge.app.databinding.ActivityNotificationCenterBinding
import com.ecochallenge.app.model.EcoNotification
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.challenge.ParticipationHistoryActivity
import com.ecochallenge.app.ui.profile.ProgressActivity
import com.ecochallenge.app.ui.profile.RewardsActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

class NotificationCenterActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNotificationCenterBinding
    private lateinit var state: ScreenState
    private var items: List<EcoNotification> = emptyList()
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationCenterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.notificationState, binding.notificationRecycler)
        UiKit.styleRefresh(binding.notificationRefresh)
        binding.notificationToolbar.setNavigationOnClickListener { finish() }
        binding.notificationRecycler.layoutManager = LinearLayoutManager(this)
        binding.notificationRefresh.setOnRefreshListener { load() }
        binding.chipUnreadOnly.setOnCheckedChangeListener { _, _ -> render() }
        binding.btnMarkAllRead.isEnabled = false
        binding.btnMarkAllRead.setOnClickListener { markAllRead() }
        load()
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            val result = repo.notifications()
            binding.notificationRefresh.isRefreshing = false
            when (result) {
                is Resource.Success -> { items = result.data; render() }
                is Resource.Error -> state.error(result) { load() }
            }
        }
    }

    private fun render() {
        binding.btnMarkAllRead.isEnabled = items.any { !it.read }
        val shown = if (binding.chipUnreadOnly.isChecked) items.filter { !it.read } else items
        if (shown.isEmpty()) {
            state.empty(
                R.drawable.ic_notifications, R.string.notifications_empty_title,
                if (items.isEmpty()) R.string.emptyNotifications else R.string.notifications_all_read
            )
            return
        }
        val position = binding.notificationRecycler.layoutManager?.onSaveInstanceState()
        binding.notificationRecycler.adapter = RowAdapter(shown.map { n ->
            RowItem(
                icon = icon(n.type),
                iconColor = if (n.type.orEmpty().let { "BADGE" in it || "REWARD" in it }) R.color.colorGold else R.color.colorAccent,
                title = n.title,
                subtitle = listOf(n.message, UiKit.formatDate(n.createdAt)).filter { it.isNotBlank() }.joinToString("\n"),
                trailing = if (n.read) "" else getString(R.string.notification_new),
                highlighted = !n.read,
                onClick = { open(n) }
            )
        })
        binding.notificationRecycler.layoutManager?.onRestoreInstanceState(position)
        state.content()
    }

    private fun icon(type: String?): Int = when {
        type == null -> R.drawable.ic_notifications
        "REJECTED" in type -> R.drawable.ic_close
        "APPROVED" in type -> R.drawable.ic_check
        "BADGE" in type -> R.drawable.ic_award
        "REWARD" in type -> R.drawable.ic_gift
        "MISSION" in type -> R.drawable.ic_target
        "XP" in type -> R.drawable.ic_sparkles
        else -> R.drawable.ic_notifications
    }

    private fun open(notification: EcoNotification) {
        if (!notification.read) markRead(notification)
        val link = notification.link.orEmpty()
        when {
            link.startsWith("/participations") -> startActivity(Intent(this, ParticipationHistoryActivity::class.java))
            link.startsWith("/missions") -> startActivity(ProgressActivity.intent(this, ProgressActivity.Tab.MISSIONS))
            link.startsWith("/profile") -> startActivity(ProgressActivity.intent(this, ProgressActivity.Tab.BADGES))
            "REWARD" in notification.type.orEmpty() -> startActivity(Intent(this, RewardsActivity::class.java))
        }
    }

    private fun markRead(notification: EcoNotification) {
        lifecycleScope.launch {
            when (val result = repo.markNotificationRead(notification.id)) {
                is Resource.Success -> {
                    items = items.map { if (it.id == notification.id) it.copy(read = true) else it }
                    render()
                }
                is Resource.Error -> UiKit.error(binding.root, result) { markRead(notification) }
            }
        }
    }

    /** Le serveur marque les notifications une par une : on les envoie par petits groupes et on ne coche que les succès. */
    private fun markAllRead() {
        binding.btnMarkAllRead.isEnabled = false
        lifecycleScope.launch {
            var failure: Resource.Error? = null
            for (group in items.filter { !it.read }.map { it.id }.chunked(8)) {
                val results = group.map { id -> async { id to repo.markNotificationRead(id) } }.awaitAll()
                val done = results.filter { it.second is Resource.Success }.map { it.first }.toSet()
                items = items.map { if (it.id in done) it.copy(read = true) else it }
                failure = results.firstNotNullOfOrNull { it.second as? Resource.Error }
                if (failure != null) break
            }
            render()
            failure?.let { UiKit.error(binding.root, it) { markAllRead() } }
        }
    }
}
