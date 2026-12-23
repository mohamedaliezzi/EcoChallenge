package com.ecochallenge.app.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.ecochallenge.app.api.SessionStore

/** Stockage chiffré stable (androidx.security:security-crypto 1.1.0) pour les secrets de session. */
class TokenStore(context: Context) : SessionStore {
    private val prefs: SharedPreferences = try {
        open(context)
    } catch (_: Exception) {
        // Clé Keystore perdue ou fichier illisible : la session est irrécupérable, on repart d'un coffre vide.
        context.deleteSharedPreferences(FILE)
        open(context)
    }

    private fun open(context: Context): SharedPreferences = EncryptedSharedPreferences.create(
        context,
        FILE,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    override fun save(token: String, refreshToken: String?, userId: Long) {
        // commit : un refresh token consommé ne doit jamais rester sur disque si le processus s'arrête.
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putLong(KEY_USER_ID, userId)
            .commit()
    }

    override fun token(): String? = prefs.getString(KEY_TOKEN, null)
    override fun refreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)
    override fun userId(): Long = prefs.getLong(KEY_USER_ID, -1L)
    fun hasSession(): Boolean = !token().isNullOrBlank()
    override fun clear() { prefs.edit().clear().commit() }

    companion object {
        private const val FILE = "eco_secure_prefs"
        private const val KEY_TOKEN = "token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
    }
}
