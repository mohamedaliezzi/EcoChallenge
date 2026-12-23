package com.ecochallenge.app.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.ecochallenge.app.R
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.api.EcoApi
import com.ecochallenge.app.model.*
import com.ecochallenge.app.util.AppPrefs
import com.ecochallenge.app.util.TokenStore
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException

enum class ErrorKind {
    SERVER, NETWORK, OFFLINE, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, RATE_LIMIT, BUSINESS
}

sealed class Resource<out T> {
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(val message: String, val kind: ErrorKind) : Resource<Nothing>()
}

/** Couche unique d'accès aux données : session, API et traduction uniforme des erreurs. */
class EcoRepository(context: Context) {
    private val appContext = context.applicationContext
    val tokenStore = TokenStore(appContext)
    val prefs = AppPrefs(appContext)
    private val gson = Gson()

    private fun api(): EcoApi = ApiClient.api(tokenStore, prefs)

    /** Adresse absolue d'un fichier renvoyé par l'API sous forme de chemin relatif. */
    fun absoluteUrl(path: String): String =
        if (path.startsWith("http://") || path.startsWith("https://")) path
        else prefs.effectiveApiBaseUrl().trimEnd('/') + "/" + path.trimStart('/')

    private fun isOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        // Sans exiger VALIDATED : un serveur local reste joignable sur un Wi-Fi sans accès Internet.
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun string(resId: Int): String = appContext.getString(resId)

    private fun translateError(response: Response<*>): Resource.Error {
        val raw = try {
            response.errorBody()?.string()?.let { gson.fromJson(it, ApiErrorBody::class.java) }?.message
        } catch (_: Exception) {
            null
        }
        val (messageRes, kind) = ApiErrors.resolve(response.code(), raw)
        return Resource.Error(string(messageRes), kind)
    }

    private suspend fun <T> call(block: suspend () -> Response<T>): Resource<T> = withContext(Dispatchers.IO) {
        try {
            val response = block()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) Resource.Success(body)
                else Resource.Error(string(R.string.error_empty_response), ErrorKind.SERVER)
            } else translateError(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (!isOnline()) Resource.Error(string(R.string.error_offline), ErrorKind.OFFLINE)
            else Resource.Error(string(R.string.error_network), ErrorKind.NETWORK)
        } catch (e: Exception) {
            Resource.Error(string(R.string.error_generic), ErrorKind.SERVER)
        }
    }

    private suspend fun callNullable(block: suspend () -> Response<*>): Resource<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = block()
            if (response.isSuccessful) Resource.Success(Unit) else translateError(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (!isOnline()) Resource.Error(string(R.string.error_offline), ErrorKind.OFFLINE)
            else Resource.Error(string(R.string.error_network), ErrorKind.NETWORK)
        } catch (e: Exception) {
            Resource.Error(string(R.string.error_generic), ErrorKind.SERVER)
        }
    }

    // Auth
    suspend fun register(fullName: String, email: String, password: String, city: String?) =
        call { api().register(mapOf("fullName" to fullName, "email" to email, "password" to password, "city" to (city ?: ""))) }

    suspend fun login(email: String, password: String) =
        call { api().login(mapOf("email" to email, "password" to password)) }

    /** `/api/auth/logout` répond 200 même si l'access est expiré : la lecture du compte force d'abord son renouvellement. */
    suspend fun logout(): Resource<Unit> {
        callNullable { api().authMe() }
        return callNullable { api().logout() }
    }

    /** Adresse du compte connecté, gardée en mémoire seulement pour rouvrir la session après un changement de mot de passe. */
    @Volatile var lastEmail: String? = null
        private set

    fun storeSession(auth: AuthResponse) {
        lastEmail = auth.user?.email
        tokenStore.save(auth.token, auth.refreshToken, auth.user?.id ?: -1L)
    }

    fun clearSession() {
        lastEmail = null
        tokenStore.clear()
    }

    // Profil
    suspend fun profile() = call { api().profile() }.also { result -> (result as? Resource.Success)?.let { lastEmail = it.data.email } }
    suspend fun updateProfile(fullName: String, bio: String?, city: String?, avatarUrl: String?) =
        call { api().updateProfile(mapOf("fullName" to fullName, "bio" to bio, "city" to city, "avatarUrl" to avatarUrl)) }
    suspend fun changePassword(old: String, new: String) =
        callNullable { api().changePassword(mapOf("oldPassword" to old, "newPassword" to new)) }

    // Catégories & défis
    suspend fun categories() = call { api().categories() }
    suspend fun challenges(q: String? = null, categoryId: Long? = null, difficulty: String? = null, status: String? = null) =
        call { api().challenges(q, categoryId, difficulty, status) }
    suspend fun challenge(id: Long) = call { api().challenge(id) }
    suspend fun dailyChallenge() = call { api().dailyChallenge() }
    suspend fun challengeMedia(id: Long) = call { api().challengeMedia(id) }
    suspend fun challengeImpact(id: Long) = call { api().challengeImpact(id) }

    // Favoris
    suspend fun favorites() = call { api().favorites() }
    suspend fun addFavorite(id: Long) = callNullable { api().addFavorite(id) }
    suspend fun removeFavorite(id: Long) = callNullable { api().removeFavorite(id) }

    // Participations
    suspend fun submitParticipation(challengeId: Long, description: RequestBody, files: List<MultipartBody.Part>) =
        call { api().submitParticipation(challengeId, description, files) }
    suspend fun myParticipations() = call { api().myParticipations() }
    suspend fun downloadMedia(url: String): Resource<ResponseBody> = call { api().downloadMedia(url) }

    // Communauté
    suspend fun teams() = call { api().teams() }
    suspend fun team(id: Long) = call { api().team(id) }
    suspend fun createTeam(name: String, description: String) =
        call { api().createTeam(mapOf("name" to name, "description" to description)) }
    suspend fun myTeam() = call { api().myTeam() }
    suspend fun searchUsers(query: String) = call { api().searchUsers(query) }
    suspend fun inviteToTeam(teamId: Long, inviteeId: Long) = call { api().inviteToTeam(teamId, inviteeId) }
    suspend fun joinTeam(id: Long) = callNullable { api().joinTeam(id) }
    suspend fun leaveTeam(id: Long) = callNullable { api().leaveTeam(id) }
    suspend fun myInvitations() = call { api().myInvitations() }
    suspend fun respondInvitation(id: Long, accept: Boolean) =
        callNullable { api().respondInvitation(id, mapOf("accept" to accept)) }

    // Classements
    suspend fun leaderboard(period: String) = call { api().leaderboard(period) }
    suspend fun teamLeaderboard(period: String) = call { api().teamLeaderboard(period) }

    // Gamification
    suspend fun progression() = call { api().progression() }
    suspend fun xpHistory() = call { api().xpHistory() }
    suspend fun streak() = call { api().streak() }
    suspend fun stats() = call { api().stats() }
    suspend fun myBadges() = call { api().myBadges() }
    suspend fun badgesCatalog() = call { api().badgesCatalog() }
    suspend fun myMissions() = call { api().myMissions() }
    suspend fun seasons() = call { api().seasons() }
    suspend fun seasonRanking(id: Long) = call { api().seasonRanking(id) }

    // Impact
    suspend fun impact() = call { api().impact() }
    suspend fun impactHistory() = call { api().impactHistory() }

    // Récompenses
    suspend fun rewards() = call { api().rewards() }
    suspend fun myRewards() = call { api().myRewards() }
    suspend fun redeem(id: Long) = call { api().redeem(id) }
    suspend fun pointsBalance() = call { api().pointsBalance() }
    suspend fun pointsHistory() = call { api().pointsHistory() }

    // Notifications
    suspend fun notifications(unreadOnly: Boolean = false) = call { api().notifications(unreadOnly) }
    suspend fun unreadCount() = call { api().unreadCount() }
    suspend fun markNotificationRead(id: Long) = callNullable { api().markNotificationRead(id) }
    suspend fun notificationPreferences() = call { api().notificationPreferences() }
    suspend fun saveNotificationPreferences(inApp: Boolean, push: Boolean, email: Boolean) =
        call { api().saveNotificationPreferences(mapOf("inAppEnabled" to inApp, "pushEnabled" to push, "emailEnabled" to email)) }
}
