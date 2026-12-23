package com.ecochallenge.app.api

import com.ecochallenge.app.model.AuthResponse
import com.google.gson.Gson
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import java.io.IOException

/**
 * Renouvelle la session sur 401. Le serveur révoque toute la famille de jetons si un refresh est rejoué :
 * le verrou garantit donc un seul renouvellement, même quand plusieurs requêtes échouent ensemble.
 */
class SessionAuthenticator(
    private val store: SessionStore,
    private val baseUrl: HttpUrl,
    private val refreshClient: OkHttpClient,
    private val onSessionExpired: () -> Unit
) : Authenticator {
    private val gson = Gson()

    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        if (isPublicAuthPath(request.url.encodedPath)) return null
        val sent = request.header("Authorization")?.removePrefix("Bearer ") ?: return null

        synchronized(this) {
            val current = store.token() ?: return null
            if (current != sent) return request.withToken(current)
            // Un jeton tout juste renouvelé est encore refusé : la session n'est plus valable.
            if (response.priorResponse != null) return expire()
            val refresh = store.refreshToken()?.takeIf { it.isNotBlank() } ?: return expire()
            return when (val result = refresh(refresh)) {
                is Result.Renewed -> request.withToken(result.token)
                Result.Rejected -> expire()
            }
        }
    }

    private sealed class Result {
        data class Renewed(val token: String) : Result()
        object Rejected : Result()
    }

    private fun refresh(refreshToken: String): Result {
        val body = gson.toJson(mapOf("refreshToken" to refreshToken)).toRequestBody("application/json; charset=utf-8".toMediaType())
        val call = refreshClient.newCall(Request.Builder().url(baseUrl.resolve("api/auth/refresh")!!).post(body).build())
        call.execute().use { response ->
            if (response.code == 400 || response.code == 401 || response.code == 403) return Result.Rejected
            // Panne serveur ou limitation : la session reste peut-être valable, on ne déconnecte pas.
            if (!response.isSuccessful) throw IOException("Session refresh failed: HTTP ${response.code}")
            val auth = gson.fromJson(response.body?.string(), AuthResponse::class.java)
            if (auth == null || auth.token.isBlank()) throw IOException("Session refresh failed: empty response")
            store.save(auth.token, auth.refreshToken, auth.user?.id ?: store.userId())
            return Result.Renewed(auth.token)
        }
    }

    private fun expire(): Request? {
        store.clear()
        onSessionExpired()
        return null
    }

    private fun Request.withToken(token: String) = newBuilder().header("Authorization", "Bearer $token").build()

    /** 401 sur ces routes = identifiants refusés, pas une session expirée. */
    private fun isPublicAuthPath(path: String) = path.contains("/api/auth/") && !path.endsWith("/api/auth/me")
}
