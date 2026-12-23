package com.ecochallenge.app.ui.profile

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivityEditProfileBinding
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.UiKit
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class EditProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEditProfileBinding
    private lateinit var state: ScreenState
    private var loaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.editState, binding.editScroll)
        binding.editToolbar.setNavigationOnClickListener { finish() }
        binding.btnSaveProfile.setOnClickListener { save() }
        // Après une rotation, les champs sont restaurés : ne pas écraser une saisie en cours.
        if (savedInstanceState?.getBoolean(STATE_LOADED) == true) {
            loaded = true
            state.content()
        } else load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_LOADED, loaded)
    }

    private fun load() {
        state.loading()
        lifecycleScope.launch {
            when (val result = repo.profile()) {
                is Resource.Success -> {
                    loaded = true
                    binding.editName.setText(result.data.fullName)
                    binding.editCity.setText(result.data.city)
                    binding.editBio.setText(result.data.bio)
                    binding.editAvatarUrl.setText(result.data.avatarUrl)
                    state.content()
                }
                is Resource.Error -> state.error(result) { load() }
            }
        }
    }

    private fun value(field: TextInputEditText): String? = field.text?.toString()?.trim()?.ifBlank { null }

    private fun save() {
        val name = value(binding.editName)
        val avatar = value(binding.editAvatarUrl)
        binding.editNameLayout.error = if (name == null) getString(R.string.auth_name_required) else null
        binding.editAvatarLayout.error =
            if (avatar != null && avatar.toHttpUrlOrNull() == null) getString(R.string.profile_avatar_invalid) else null
        if (name == null || binding.editAvatarLayout.error != null) return
        UiKit.hideKeyboard(binding.root)
        binding.btnSaveProfile.isEnabled = false
        lifecycleScope.launch {
            val result = repo.updateProfile(name, value(binding.editBio), value(binding.editCity), avatar)
            binding.btnSaveProfile.isEnabled = true
            when (result) {
                is Resource.Success -> {
                    setResult(RESULT_OK)
                    finish()
                }
                is Resource.Error -> UiKit.error(binding.root, result) { save() }
            }
        }
    }

    private companion object { const val STATE_LOADED = "loaded" }
}
