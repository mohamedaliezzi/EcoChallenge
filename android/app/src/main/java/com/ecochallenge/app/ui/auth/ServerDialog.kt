package com.ecochallenge.app.ui.auth

import android.app.Activity
import com.ecochallenge.app.BuildConfig
import com.ecochallenge.app.R
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.DialogServerBinding
import com.ecochallenge.app.ui.repo
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Adresse du serveur, accessible avant connexion : indispensable depuis un téléphone physique. */
object ServerDialog {
    fun show(activity: Activity, onChanged: () -> Unit) {
        val repo = activity.repo
        val binding = DialogServerBinding.inflate(activity.layoutInflater)
        binding.serverInput.setText(repo.prefs.effectiveApiBaseUrl())
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.settings_server)
            .setView(binding.root)
            .setPositiveButton(R.string.save, null)
            .setNeutralButton(R.string.settings_server_default, null)
            .setNegativeButton(R.string.cancel, null)
            .show()

        fun apply(url: String) {
            val before = repo.prefs.effectiveApiBaseUrl()
            repo.prefs.apiBaseUrlOverride = url
            dialog.dismiss()
            if (before != repo.prefs.effectiveApiBaseUrl()) {
                // Les jetons d'un serveur ne doivent jamais être envoyés à un autre.
                repo.clearSession()
                ApiClient.invalidate()
                onChanged()
            }
        }
        dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener { apply("") }
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val url = binding.serverInput.text?.toString()?.trim().orEmpty()
            val error = validate(url, BuildConfig.DEBUG)
            binding.serverLayout.error = error?.let(activity::getString)
            if (error == null) apply(url)
        }
    }

    fun validate(url: String, allowHttp: Boolean): Int? {
        val parsed = url.toHttpUrlOrNull() ?: return R.string.settings_server_invalid
        return if (!parsed.isHttps && !allowHttp) R.string.settings_server_https else null
    }
}
