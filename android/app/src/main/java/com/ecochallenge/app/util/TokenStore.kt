package com.ecochallenge.app.util
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "eco_secure_prefs",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    fun save(token: String, userId: Long) {
        prefs.edit().putString("token", token).putLong("userId", userId).apply()
    }
    fun token(): String? = prefs.getString("token", null)
    fun userId(): Long = prefs.getLong("userId", -1)
    fun clear() = prefs.edit().clear().apply()
}
