package com.ecochallenge.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivityAuthBinding
import com.ecochallenge.app.repository.ErrorKind
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.main.MainActivity
import com.ecochallenge.app.ui.onboarding.OnboardingActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class AuthActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAuthBinding
    private var registerMode = false
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repo.tokenStore.hasSession()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        if (!repo.prefs.onboardingDone) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.authBackground.background = ContourDrawable(this, seed = 7)

        binding.authTabs.addTab(binding.authTabs.newTab().setText(R.string.login_tab))
        binding.authTabs.addTab(binding.authTabs.newTab().setText(R.string.register_tab))
        setMode(savedInstanceState?.getBoolean(STATE_REGISTER) ?: false)
        binding.authTabs.getTabAt(if (registerMode) 1 else 0)?.select()
        binding.authTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = setMode(tab.position == 1)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        binding.authSubmit.setOnClickListener { submit() }
        listOf(binding.passwordInput, binding.confirmPasswordInput).forEach { field ->
            field.setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE) submit()
                action == EditorInfo.IME_ACTION_DONE
            }
        }
        binding.btnForgot.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.forgot_password)
                .setMessage(R.string.forgot_password_hint)
                .setPositiveButton(R.string.close, null)
                .show()
        }
        binding.btnServer.setOnClickListener {
            ServerDialog.show(this) { UiKit.message(binding.root, R.string.settings_server_saved) }
        }
        if (intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) showNotice(getString(R.string.error_session_expired))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_REGISTER, registerMode)
    }

    private fun setMode(register: Boolean) {
        registerMode = register
        listOf(binding.fullNameLayout, binding.cityLayout, binding.confirmPasswordLayout).forEach { it.isVisible = register }
        binding.passwordLayout.helperText = if (register) getString(R.string.auth_password_help) else null
        binding.passwordInput.imeOptions = if (register) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
        binding.btnForgot.isInvisible = register
        binding.authSubmit.setText(if (register) R.string.register_action else R.string.login)
        binding.authNotice.isVisible = false
        clearErrors()
    }

    private fun clearErrors() {
        listOf(binding.emailLayout, binding.passwordLayout, binding.fullNameLayout, binding.confirmPasswordLayout)
            .forEach { it.error = null }
    }

    private fun trimmed(field: TextInputEditText): String = field.text?.toString()?.trim().orEmpty()

    /** Un mot de passe est transmis tel quel : une espace peut en faire partie. */
    private fun raw(field: TextInputEditText): String = field.text?.toString().orEmpty()

    private fun validate(): Boolean {
        clearErrors()
        val password = raw(binding.passwordInput)
        if (registerMode && trimmed(binding.fullNameInput).isBlank()) {
            binding.fullNameLayout.error = getString(R.string.auth_name_required)
            return false
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed(binding.emailInput)).matches()) {
            binding.emailLayout.error = getString(R.string.auth_invalid_email)
            return false
        }
        if (password.isEmpty()) {
            binding.passwordLayout.error = getString(R.string.auth_password_required)
            return false
        }
        if (registerMode && password.length < MIN_PASSWORD) {
            binding.passwordLayout.error = getString(R.string.auth_password_length)
            return false
        }
        if (registerMode && password != raw(binding.confirmPasswordInput)) {
            binding.confirmPasswordLayout.error = getString(R.string.auth_password_mismatch)
            return false
        }
        return true
    }

    private fun submit() {
        if (busy || !validate()) return
        UiKit.hideKeyboard(binding.root)
        binding.authNotice.isVisible = false
        setBusy(true)
        val email = trimmed(binding.emailInput)
        val password = raw(binding.passwordInput)
        lifecycleScope.launch {
            val result = if (registerMode) {
                repo.register(trimmed(binding.fullNameInput), email, password, trimmed(binding.cityInput).ifBlank { null })
            } else {
                repo.login(email, password)
            }
            setBusy(false)
            when (result) {
                is Resource.Success -> {
                    if (result.data.token.isBlank()) {
                        showNotice(getString(R.string.error_generic))
                        return@launch
                    }
                    repo.storeSession(result.data)
                    startActivity(Intent(this@AuthActivity, MainActivity::class.java))
                    finish()
                }
                is Resource.Error -> showError(result)
            }
        }
    }

    private fun showError(error: Resource.Error) {
        if (error.message == getString(R.string.error_email_in_use)) binding.emailLayout.error = error.message
        else showNotice(if (error.kind == ErrorKind.NETWORK) getString(R.string.error_network_server) else error.message)
    }

    private fun showNotice(message: String) {
        binding.authNotice.text = message
        binding.authNotice.isVisible = true
    }

    private fun setBusy(value: Boolean) {
        busy = value
        binding.authSubmit.isEnabled = !value
        binding.authSubmit.setText(actionLabel(value))
        binding.authProgress.isInvisible = !value
    }

    @StringRes
    private fun actionLabel(busy: Boolean): Int = when {
        busy -> R.string.working
        registerMode -> R.string.register_action
        else -> R.string.login
    }

    companion object {
        const val MIN_PASSWORD = 8
        private const val EXTRA_SESSION_EXPIRED = "extra_session_expired"
        private const val STATE_REGISTER = "register"

        /** Retour à la connexion en vidant la pile d'écrans. */
        fun restartIntent(context: Context, sessionExpired: Boolean = false): Intent =
            Intent(context, AuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA_SESSION_EXPIRED, sessionExpired)
    }
}
