package com.ecochallenge.app.api
import com.ecochallenge.app.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface EcoApi {
    @POST("api/auth/register") suspend fun register(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("api/auth/login") suspend fun registerLogin(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("api/auth/login") suspend fun login(@Body body: Map<String, String>): Response<AuthResponse>
    @GET("api/auth/me") suspend fun me(): Response<User>

    @GET("api/challenges") suspend fun challenges(@Query("q") q: String? = null, @Query("categoryId") categoryId: Long? = null, @Query("difficulty") difficulty: String? = null): Response<List<Challenge>>
    @GET("api/challenges/{id}") suspend fun challenge(@Path("id") id: Long): Response<Challenge>
    @POST("api/challenges/{id}/participations")
    @Multipart
    suspend fun participate(@Path("id") id: Long, @Part("description") description: RequestBody, @Part files: List<MultipartBody.Part>): Response<Participation>

    @GET("api/participations/me") suspend fun myParticipations(): Response<List<Participation>>
    @GET("api/leaderboard") suspend fun leaderboard(): Response<List<LeaderboardEntry>>
    @GET("api/leaderboard/teams") suspend fun teamLeaderboard(): Response<List<Team>>
    @GET("api/teams") suspend fun teams(): Response<List<Team>>
    @POST("api/teams/{id}/join") suspend fun joinTeam(@Path("id") id: Long): Response<Map<String, String>>
    @POST("api/teams/{id}/leave") suspend fun leaveTeam(@Path("id") id: Long): Response<Map<String, String>>
    @GET("api/notifications") suspend fun notifications(): Response<List<Notification>>
    @PATCH("api/notifications/{id}/read") suspend fun markRead(@Path("id") id: Long): Response<Map<String, String>>
    @GET("api/users/me") suspend fun profile(): Response<User>
    @PUT("api/users/me") suspend fun updateProfile(@Body body: Map<String, String>): Response<User>
}
