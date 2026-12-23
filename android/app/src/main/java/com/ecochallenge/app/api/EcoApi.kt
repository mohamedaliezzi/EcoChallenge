package com.ecochallenge.app.api

import com.ecochallenge.app.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface EcoApi {
    // Auth
    @POST("api/auth/register") suspend fun register(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("api/auth/login") suspend fun login(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("api/auth/refresh") suspend fun refresh(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("api/auth/logout") suspend fun logout(): Response<Map<String, Any>>
    @GET("api/auth/me") suspend fun authMe(): Response<User>

    // Profil
    @GET("api/users/me") suspend fun profile(): Response<User>
    @PUT("api/users/me") suspend fun updateProfile(@Body body: Map<String, String?>): Response<User>
    @POST("api/users/me/change-password") suspend fun changePassword(@Body body: Map<String, String>): Response<Map<String, Any>>

    // Catégories & défis
    @GET("api/categories") suspend fun categories(): Response<List<Category>>
    @GET("api/challenges")
    suspend fun challenges(
        @Query("q") q: String? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("difficulty") difficulty: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<List<Challenge>>
    @GET("api/challenges/{id}") suspend fun challenge(@Path("id") id: Long): Response<Challenge>
    @GET("api/challenges/daily") suspend fun dailyChallenge(): Response<Challenge>
    @GET("api/challenges/{id}/media") suspend fun challengeMedia(@Path("id") id: Long): Response<Page<MediaItem>>
    @GET("api/challenges/{id}/impact") suspend fun challengeImpact(@Path("id") id: Long): Response<ChallengeImpact>

    // Favoris
    @GET("api/favorites") suspend fun favorites(): Response<List<Challenge>>
    @POST("api/favorites/{challengeId}") suspend fun addFavorite(@Path("challengeId") id: Long): Response<Map<String, Any>>
    @DELETE("api/favorites/{challengeId}") suspend fun removeFavorite(@Path("challengeId") id: Long): Response<Map<String, Any>>

    // Participations & preuves
    @Multipart
    @POST("api/challenges/{id}/participations")
    suspend fun submitParticipation(
        @Path("id") challengeId: Long,
        @Part("description") description: RequestBody,
        @Part files: List<MultipartBody.Part>
    ): Response<Participation>
    @GET("api/participations/me") suspend fun myParticipations(): Response<List<Participation>>
    @GET("api/participations/{id}") suspend fun participation(@Path("id") id: Long): Response<Participation>
    @Streaming @GET suspend fun downloadMedia(@Url url: String): Response<ResponseBody>

    // Communauté
    @GET("api/teams") suspend fun teams(): Response<List<TeamSummary>>
    @GET("api/teams/{id}") suspend fun team(@Path("id") id: Long): Response<TeamDetail>
    @GET("api/me/team") suspend fun myTeam(): Response<MyTeam>
    @GET("api/users/search") suspend fun searchUsers(@Query("q") query: String): Response<List<UserSearchResult>>
    @POST("api/v1/teams/{teamId}/invitations")
    suspend fun inviteToTeam(@Path("teamId") teamId: Long, @Query("inviteeId") inviteeId: Long): Response<TeamInvitation>
    @POST("api/teams") suspend fun createTeam(@Body body: Map<String, String>): Response<TeamDetail>
    @POST("api/teams/{id}/join") suspend fun joinTeam(@Path("id") id: Long): Response<Map<String, Any>>
    @POST("api/teams/{id}/leave") suspend fun leaveTeam(@Path("id") id: Long): Response<Map<String, Any>>
    @GET("api/v1/teams/invitations/mine") suspend fun myInvitations(): Response<List<TeamInvitation>>
    @POST("api/v1/teams/invitations/{id}/respond")
    suspend fun respondInvitation(@Path("id") id: Long, @Body body: Map<String, Boolean>): Response<Map<String, Any>>

    // Classements
    @GET("api/leaderboard") suspend fun leaderboard(@Query("period") period: String): Response<List<LeaderboardEntry>>
    @GET("api/leaderboard/teams") suspend fun teamLeaderboard(@Query("period") period: String): Response<List<TeamLeaderboardEntry>>

    // Gamification
    @GET("api/me/progression") suspend fun progression(): Response<Progression>
    @GET("api/me/xp") suspend fun xpHistory(): Response<List<XpTransaction>>
    @GET("api/me/streak") suspend fun streak(): Response<Streak>
    @GET("api/me/stats") suspend fun stats(): Response<Map<String, Any>>
    @GET("api/me/badges") suspend fun myBadges(): Response<List<Badge>>
    @GET("api/badges") suspend fun badgesCatalog(): Response<List<Badge>>
    @GET("api/me/missions") suspend fun myMissions(): Response<List<Mission>>
    @GET("api/v1/seasons") suspend fun seasons(): Response<Page<Season>>
    @GET("api/v1/seasons/{id}/ranking") suspend fun seasonRanking(@Path("id") id: Long): Response<Page<SeasonRank>>

    // Impact
    @GET("api/me/impact") suspend fun impact(): Response<ImpactSummary>
    @GET("api/me/impact/history") suspend fun impactHistory(): Response<List<ImpactHistoryEntry>>

    // Récompenses
    @GET("api/rewards") suspend fun rewards(): Response<List<Reward>>
    @GET("api/rewards/me") suspend fun myRewards(): Response<List<MyReward>>
    @POST("api/rewards/{id}/redeem") suspend fun redeem(@Path("id") id: Long): Response<RedemptionResponse>
    @GET("api/me/points") suspend fun pointsBalance(): Response<PointsBalance>
    @GET("api/me/points/history") suspend fun pointsHistory(): Response<List<PointTransaction>>

    // Notifications
    @GET("api/notifications") suspend fun notifications(@Query("unreadOnly") unreadOnly: Boolean = false): Response<List<EcoNotification>>
    @GET("api/notifications/unread-count") suspend fun unreadCount(): Response<Map<String, Int>>
    @PATCH("api/notifications/{id}/read") suspend fun markNotificationRead(@Path("id") id: Long): Response<Map<String, Any>>
    @GET("api/v1/notifications/preferences") suspend fun notificationPreferences(): Response<NotificationPreferences>
    @PUT("api/v1/notifications/preferences")
    suspend fun saveNotificationPreferences(@Body body: Map<String, Boolean>): Response<NotificationPreferences>
}
