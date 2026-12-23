package com.ecochallenge.app

import android.app.Application
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.repository.EcoRepository
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.util.AppPrefs

class EcoApplication : Application() {
    val repository: EcoRepository by lazy { EcoRepository(this) }

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(
            if (AppPrefs(this).darkTheme) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        val mainThread = Handler(Looper.getMainLooper())
        // Appelé depuis un thread OkHttp, une seule fois par session, après nettoyage des jetons.
        ApiClient.setSessionExpiredListener {
            mainThread.post { startActivity(AuthActivity.restartIntent(this, sessionExpired = true)) }
        }
    }
}
