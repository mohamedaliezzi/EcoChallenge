package com.ecochallenge.app.model

data class User(
    val id: Long,
    val fullName: String,
    val email: String,
    val city: String? = null,
    val totalPoints: Int = 0,
    val roles: List<String> = emptyList()
)
data class AuthResponse(val token: String, val tokenType: String = "Bearer", val user: User)
data class Category(val id: Long, val name: String, val description: String? = null, val icon: String? = null)
data class Challenge(
    val id: Long,
    val title: String,
    val description: String,
    val categoryId: Long,
    val points: Int,
    val difficulty: String,
    val status: String,
    val startDate: String,
    val endDate: String,
    val instructions: String? = null,
    val imageUrl: String? = null
)
data class Participation(
    val id: Long,
    val challengeId: Long,
    val userId: Long,
    val description: String?,
    val status: String,
    val pointsAwarded: Int,
    val submittedAt: String,
    val challengeTitle: String? = null,
    val media: List<ParticipationMedia> = emptyList()
)
data class ParticipationMedia(val id: Long, val fileName: String, val fileType: String, val url: String)
data class Notification(val id: Long, val type: String, val title: String, val message: String, val isRead: Boolean, val createdAt: String)
data class LeaderboardEntry(val user_id: Long, val full_name: String, val city: String?, val points: Int)
data class Team(val id: Long, val name: String, val description: String?, val points: Int, val members_count: Int)
data class ApiError(val status: Int, val message: String)
