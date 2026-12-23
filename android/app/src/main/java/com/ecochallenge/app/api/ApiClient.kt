package com.ecochallenge.app.api

import com.ecochallenge.app.util.AppPrefs
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Client HTTP unique : JWT, renouvellement de session sur 401 et logging sécurisé (BASIC en Debug, NONE en Release). */
object ApiClient {
    @Volatile private var cached: EcoApi? = null
    @Volatile private var cachedBaseUrl: String = ""
    @Volatile private var sessionExpiredListener: (() -> Unit)? = null

    fun setSessionExpiredListener(listener: (() -> Unit)?) {
        sessionExpiredListener = listener
    }

    fun api(session: SessionStore, prefs: AppPrefs): EcoApi {
        val baseUrl = prefs.effectiveApiBaseUrl()
        val existing = cached
        if (existing != null && cachedBaseUrl == baseUrl) return existing
        return synchronized(this) {
            if (cached != null && cachedBaseUrl == baseUrl) {
                cached!!
            } else {
                cached = build(session, baseUrl)
                cachedBaseUrl = baseUrl
                cached!!
            }
        }
    }

    fun invalidate() {
        synchronized(this) {
            cached = null
            cachedBaseUrl = ""
        }
    }

    private fun build(session: SessionStore, baseUrl: String): EcoApi {
        val safeBaseUrl = baseUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid API base URL")
        val authInterceptor = Interceptor { chain ->
            val request = chain.request()
            // Le jeton ne part que vers notre serveur, jamais vers une URL externe passée à @Url.
            val sameServer = request.url.host == safeBaseUrl.host && request.url.port == safeBaseUrl.port
            val token = if (sameServer) session.token() else null
            chain.proceed(
                if (token.isNullOrBlank()) request
                else request.newBuilder().header("Authorization", "Bearer $token").build()
            )
        }
        val logging = HttpLoggingInterceptor().apply {
            // BODY et HEADERS jamais activés : évite toute fuite de JWT ou de mot de passe dans logcat.
            level = if (com.ecochallenge.app.BuildConfig.HTTP_LOG_ENABLED) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        val base = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val client = base.newBuilder()
            .addInterceptor(authInterceptor)
            .authenticator(SessionAuthenticator(session, safeBaseUrl, base) { sessionExpiredListener?.invoke() })
            .build()
        return Retrofit.Builder()
            .baseUrl(safeBaseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EcoApi::class.java)
    }
}
