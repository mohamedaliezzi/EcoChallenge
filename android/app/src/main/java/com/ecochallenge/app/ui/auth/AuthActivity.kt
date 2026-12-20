package com.ecochallenge.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.R
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.ActivityAuthBinding
import com.ecochallenge.app.ui.main.MainActivity
import com.ecochallenge.app.util.TokenStore
import kotlinx.coroutines.launch

class AuthActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAuthBinding
    private lateinit var tokenStore: TokenStore
    private var registerMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        tokenStore = TokenStore(this)
        if (tokenStore.token() != null) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding.btnSubmit.setOnClickListener { submit() }
        binding.tvToggle.setOnClickListener {
            registerMode = !registerMode
            binding.btnSubmit.text = getString(if (registerMode) R.string.register else R.string.login)
            binding.tilName.visibility = if (registerMode) View.VISIBLE else View.GONE
            binding.tvToggle.text = if (registerMode) "Déjà un compte ? Connectez-vous" else "Pas encore de compte ? Inscrivez-vous"
        }
    }

    private fun submit() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        if (email.isBlank() || password.isBlank()) {
            Toast.makeText(this, "Email et mot de passe requis", Toast.LENGTH_SHORT).show()
            return
        }
        binding.progress.visibility = View.VISIBLE
        binding.btnSubmit.isEnabled = false
        lifecycleScope.launch {
            try {
                val api = ApiClient.api(tokenStore)
                val body = mutableMapOf("email" to email, "password" to password)
                if (registerMode) body["fullName"] = binding.etName.text.toString().trim()
                val res = if (registerMode) api.register(body) else api.login(body)
                if (res.isSuccessful && res.body() != null) {
                    val auth = res.body()!!
                    tokenStore.save(auth.token, auth.user.id)
                    startActivity(Intent(this@AuthActivity, MainActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(this@AuthActivity, "Échec: HTTP ${res.code()}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AuthActivity, "Erreur réseau: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                binding.progress.visibility = View.GONE
                binding.btnSubmit.isEnabled = true
            }
        }
    }
}
