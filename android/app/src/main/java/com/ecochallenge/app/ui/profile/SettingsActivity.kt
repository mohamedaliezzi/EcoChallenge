package com.ecochallenge.app.ui.profile

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.BuildConfig
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivitySettingsBinding
import com.ecochallenge.app.model.NotificationPreferences
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.auth.ServerDialog
import com.ecochallenge.app.ui.repo
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Paramètres. Les préférences de notification s'enregistrent à chaque bascule et reviennent en arrière en cas d'échec. */
class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private var saved: NotificationPreferences? = null
    private var saving: Job? = null

    private val switches get() = listOf(binding.switchInApp, binding.switchEmail, binding.switchPush)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.settingsToolbar.setNavigationOnClickListener { finish() }
        binding.switchDark.isChecked = repo.prefs.darkTheme
        binding.switchDark.setOnClickListener { repo.prefs.darkTheme = binding.switchDark.isChecked }
        binding.serverValue.text = repo.prefs.effectiveApiBaseUrl()
        binding.settingsVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
        // L'état vient du serveur : ne pas laisser Android restaurer une ancienne position.
        switches.forEach { it.isSaveEnabled = false; it.isEnabled = false; it.setOnClickListener { savePreferences() } }
        binding.preferencesError.setOnClickListener { loadPreferences() }
        binding.btnChangePassword.setOnClickListener { AccountActions.changePassword(this, binding.root) }
        binding.btnPrivacy.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_privacy)
                .setMessage(R.string.settings_privacy_text)
                .setPositiveButton(R.string.close, null)
                .show()
        }
        binding.btnServer.setOnClickListener { ServerDialog.show(this) { AccountActions.restart(this) } }
        binding.btnLogout.setOnClickListener { AccountActions.confirmLogout(this) }
        loadPreferences()
    }

    private fun loadPreferences() {
        binding.preferencesError.isVisible = false
        lifecycleScope.launch {
            when (val result = repo.notificationPreferences()) {
                is Resource.Success -> showPreferences(result.data)
                is Resource.Error -> showPreferencesError(getString(R.string.settings_preferences_unavailable, result.message))
            }
        }
    }

    private fun showPreferences(preferences: NotificationPreferences) {
        saved = preferences
        switches.forEach { it.isEnabled = true }
        binding.switchInApp.isChecked = preferences.inAppEnabled
        binding.switchEmail.isChecked = preferences.emailEnabled
        binding.switchPush.isChecked = preferences.pushEnabled
        binding.pushNote.isVisible = !preferences.pushDeliveryEnabled
    }

    private fun savePreferences() {
        binding.preferencesError.isVisible = false
        val previous = saving
        saving = lifecycleScope.launch {
            // Les bascules rapides partent dans l'ordre ; la dernière position l'emporte.
            previous?.join()
            val result = repo.saveNotificationPreferences(
                binding.switchInApp.isChecked, binding.switchPush.isChecked, binding.switchEmail.isChecked
            )
            when (result) {
                is Resource.Success -> saved = result.data
                is Resource.Error -> {
                    saved?.let(::showPreferences)
                    showPreferencesError(result.message)
                }
            }
        }
    }

    private fun showPreferencesError(message: String) {
        binding.preferencesError.text = message
        binding.preferencesError.isVisible = true
    }
}
