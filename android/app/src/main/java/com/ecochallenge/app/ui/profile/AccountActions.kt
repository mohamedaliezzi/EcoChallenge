package com.ecochallenge.app.ui.profile

import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.DialogPasswordBinding
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/** Actions de compte partagées par le profil et les paramètres. */
object AccountActions {
    fun confirmLogout(activity: AppCompatActivity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.logout)
            .setMessage(R.string.logout_confirm)
            .setPositiveButton(R.string.logout) { _, _ ->
                activity.lifecycleScope.launch {
                    // La session locale est effacée même hors ligne ; le serveur expire alors les jetons de lui-même.
                    activity.repo.logout()
                    restart(activity)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    fun restart(activity: AppCompatActivity) {
        activity.repo.clearSession()
        activity.startActivity(AuthActivity.restartIntent(activity))
    }

    fun changePassword(activity: AppCompatActivity, anchor: View) {
        val form = DialogPasswordBinding.inflate(activity.layoutInflater)
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.profile_change_password)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val old = form.currentPassword.text?.toString().orEmpty()
            val new = form.newPassword.text?.toString().orEmpty()
            form.currentPasswordLayout.error = if (old.isEmpty()) activity.getString(R.string.auth_password_required) else null
            form.newPasswordLayout.error =
                if (new.length < AuthActivity.MIN_PASSWORD) activity.getString(R.string.auth_password_length) else null
            form.confirmNewPasswordLayout.error =
                if (new != form.confirmNewPassword.text?.toString().orEmpty()) activity.getString(R.string.auth_password_mismatch) else null
            if (listOf(form.currentPasswordLayout, form.newPasswordLayout, form.confirmNewPasswordLayout).any { it.error != null }) {
                return@setOnClickListener
            }
            submit.isEnabled = false
            activity.lifecycleScope.launch {
                when (val result = activity.repo.changePassword(old, new)) {
                    is Resource.Success -> {
                        dialog.dismiss()
                        reconnect(activity, new, anchor)
                    }
                    is Resource.Error -> {
                        submit.isEnabled = true
                        form.currentPasswordLayout.error = result.message
                    }
                }
            }
        }
    }

    /** Changer de mot de passe révoque tous les jetons : on rouvre aussitôt une session avec le nouveau. */
    private suspend fun reconnect(activity: AppCompatActivity, password: String, anchor: View) {
        val email = activity.repo.lastEmail
        val login = email?.let { activity.repo.login(it, password) }
        if (login is Resource.Success && login.data.token.isNotBlank()) {
            activity.repo.storeSession(login.data)
            UiKit.message(anchor, R.string.password_changed)
        } else {
            restart(activity)
        }
    }
}
