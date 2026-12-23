package com.ecochallenge.app.model

import com.google.gson.annotations.SerializedName

data class User(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("fullName") val fullName: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("city") val city: String? = null,
    @SerializedName("totalPoints") val totalPoints: Int = 0,
    @SerializedName("roles") val roles: List<String> = emptyList(),
    @SerializedName("createdAt") val createdAt: String? = null
)

data class AuthResponse(
    @SerializedName("token") val token: String = "",
    @SerializedName(value = "tokenType", alternate = ["type"]) val tokenType: String = "Bearer",
    @SerializedName("user") val user: User? = null,
    @SerializedName("refreshToken") val refreshToken: String? = null,
    @SerializedName("expiresIn") val expiresIn: Long = 0
)

data class Category(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("icon") val icon: String? = null
)

data class Challenge(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("categoryId") val categoryId: Long? = null,
    @SerializedName("createdBy") val createdBy: Long? = null,
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("instructions") val instructions: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("points") val points: Int = 0,
    @SerializedName("difficulty") val difficulty: String? = null,
    @SerializedName("startDate") val startDate: String? = null,
    @SerializedName("endDate") val endDate: String? = null,
    @SerializedName("status") val status: String? = null
) {
    /** Même règle que le serveur : actif et dans sa période, bornes incluses (dates ISO comparables telles quelles). */
    fun isOpen(today: String): Boolean =
        status == "ACTIVE" && (startDate == null || startDate <= today) && (endDate == null || endDate >= today)
}

/** Média d'une preuve (camelCase) ou de la galerie d'un défi (snake_case). */
data class MediaItem(
    @SerializedName("id") val id: Long = 0,
    @SerializedName(value = "fileName", alternate = ["file_name"]) val fileName: String = "",
    @SerializedName(value = "fileType", alternate = ["file_type"]) val fileType: String? = null,
    @SerializedName(value = "fileSize", alternate = ["file_size"]) val fileSize: Long? = null,
    @SerializedName("url") val url: String = "",
    @SerializedName("caption") val caption: String? = null
)

data class Participation(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("challengeId") val challengeId: Long = 0,
    @SerializedName("userId") val userId: Long = 0,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "",
    @SerializedName("pointsAwarded") val pointsAwarded: Int = 0,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("reviewedAt") val reviewedAt: String? = null,
    @SerializedName("reviewedBy") val reviewedBy: Long? = null,
    @SerializedName("challengeTitle") val challengeTitle: String? = null,
    @SerializedName("challengePoints") val challengePoints: Int? = null,
    @SerializedName("userFullName") val userFullName: String? = null,
    @SerializedName("userEmail") val userEmail: String? = null,
    @SerializedName("reviewComment") val reviewComment: String? = null,
    @SerializedName("media") val media: List<MediaItem> = emptyList()
)

data class EcoNotification(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("userId") val userId: Long? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("title") val title: String = "",
    @SerializedName("message") val message: String = "",
    @SerializedName("link") val link: String? = null,
    @SerializedName(value = "read", alternate = ["isRead"]) val read: Boolean = false,
    @SerializedName("createdAt") val createdAt: String? = null
)

data class LeaderboardEntry(
    @SerializedName(value = "user_id", alternate = ["userId"]) val userId: Long = 0,
    @SerializedName(value = "full_name", alternate = ["fullName"]) val fullName: String = "",
    @SerializedName("city") val city: String? = null,
    @SerializedName("points") val points: Int = 0,
    @SerializedName("xp") val xp: Int? = null,
    @SerializedName("rank") val rank: Int? = null
)

/** Classement des équipes : contrat distinct de celui des participants. */
data class TeamLeaderboardEntry(
    @SerializedName("team_id") val teamId: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("points") val points: Int = 0,
    @SerializedName("members") val members: Int = 0
)

data class TeamSummary(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("owner_id") val ownerId: Long? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    @SerializedName(value = "members_count", alternate = ["members"]) val membersCount: Int = 0,
    @SerializedName("points") val points: Int = 0
)

data class TeamMember(
    @SerializedName(value = "id", alternate = ["user_id"]) val id: Long = 0,
    @SerializedName(value = "full_name", alternate = ["fullName"]) val fullName: String = "",
    @SerializedName("city") val city: String? = null,
    @SerializedName(value = "total_points", alternate = ["totalPoints"]) val totalPoints: Int = 0,
    @SerializedName("role") val role: String? = null
)

data class TeamDetail(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("owner_id") val ownerId: Long? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    @SerializedName("members") val members: List<TeamMember> = emptyList()
)

/** `team` et `role` sont nuls lorsque le participant n'a pas d'équipe. */
data class MyTeam(
    @SerializedName("team") val team: TeamDetail? = null,
    @SerializedName("role") val role: String? = null
)

data class UserSearchResult(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("city") val city: String? = null,
    @SerializedName("in_team") val inTeam: Int = 0
)

data class TeamInvitation(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("team_id") val teamId: Long = 0,
    @SerializedName("team_name") val teamName: String? = null,
    @SerializedName("inviter_id") val inviterId: Long? = null,
    @SerializedName("inviter_name") val inviterName: String? = null,
    @SerializedName("invitee_id") val inviteeId: Long? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class Reward(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName(value = "points_cost", alternate = ["pointsCost"]) val pointsCost: Int = 0,
    /** Null = stock illimité. */
    @SerializedName("stock") val stock: Int? = null,
    @SerializedName(value = "image_url", alternate = ["imageUrl"]) val imageUrl: String? = null,
    @SerializedName("active") val active: Boolean = true,
    @SerializedName("created_at") val createdAt: String? = null
)

data class MyReward(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("status") val status: String? = null,
    @SerializedName("points_spent") val pointsSpent: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("reward_id") val rewardId: Long = 0,
    @SerializedName("reward_name") val rewardName: String = "",
    @SerializedName("reward_description") val rewardDescription: String? = null
)

data class RedemptionResponse(
    @SerializedName("redemptionId") val redemptionId: Long = 0,
    @SerializedName("rewardId") val rewardId: Long = 0,
    @SerializedName("pointsSpent") val pointsSpent: Int = 0,
    @SerializedName("remainingPoints") val remainingPoints: Int = 0
)

data class Progression(
    @SerializedName("xp_total") val xpTotal: Int = 0,
    @SerializedName("level") val level: Int = 1,
    @SerializedName("title") val title: String? = null,
    @SerializedName("next_xp") val nextXp: Int? = null,
    @SerializedName("next_title") val nextTitle: String? = null
)

data class Streak(
    @SerializedName("current_streak") val currentStreak: Int = 0,
    @SerializedName("longest_streak") val longestStreak: Int = 0,
    @SerializedName("last_activity_date") val lastActivityDate: String? = null
)

data class Badge(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("icon") val icon: String? = null,
    @SerializedName("criteria_type") val criteriaType: String? = null,
    @SerializedName("criteria_value") val criteriaValue: Int? = null,
    @SerializedName("earned_at") val earnedAt: String? = null
)

data class XpTransaction(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("participation_id") val participationId: Long? = null,
    @SerializedName("amount") val amount: Int = 0,
    @SerializedName("reference") val reference: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class PointsBalance(@SerializedName("totalPoints") val totalPoints: Int = 0)

data class PointTransaction(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("user_id") val userId: Long = 0,
    @SerializedName("participation_id") val participationId: Long? = null,
    @SerializedName("reward_id") val rewardId: Long? = null,
    @SerializedName("amount") val amount: Int = 0,
    @SerializedName("type") val type: String = "",
    @SerializedName("reference") val reference: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class Mission(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("code") val code: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("mission_type") val missionType: String? = null,
    @SerializedName("target_value") val targetValue: Int = 0,
    @SerializedName("xp_reward") val xpReward: Int = 0,
    @SerializedName("points_reward") val pointsReward: Int = 0,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("progress") val progress: Int = 0,
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("completedAt") val completedAt: String? = null
)

data class Season(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null
)

data class SeasonRank(
    @SerializedName("rank") val rank: Int = 0,
    @SerializedName("user_id") val userId: Long = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("city") val city: String? = null,
    @SerializedName("points") val points: Int = 0,
    @SerializedName("xp") val xp: Int = 0
)

/** Enveloppe de pagination commune aux routes /api/v1. */
data class Page<T>(
    @SerializedName("content") val content: List<T> = emptyList(),
    @SerializedName("totalElements") val totalElements: Long = 0
)

/** Configuration d'impact d'un défi : `factorValue` est nul tant que le facteur n'est pas documenté. */
data class ChallengeImpact(
    @SerializedName("label") val label: String? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("factor_value") val factorValue: Double? = null,
    @SerializedName("quantity") val quantity: Double? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("version") val version: Int? = null
)

data class ImpactFactorEntry(
    @SerializedName("code") val code: String = "",
    @SerializedName("label") val label: String? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("factor_version") val factorVersion: Int? = null,
    @SerializedName("total_quantity") val totalQuantity: Double? = null,
    @SerializedName("total_value") val totalValue: Double? = null
)

data class ImpactSummary(
    @SerializedName("calculated") val calculated: Int = 0,
    @SerializedName("byFactor") val byFactor: List<ImpactFactorEntry> = emptyList()
)

data class ImpactHistoryEntry(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("participation_id") val participationId: Long? = null,
    @SerializedName("factor_code") val factorCode: String = "",
    @SerializedName("factor_label") val factorLabel: String? = null,
    @SerializedName("factor_unit") val factorUnit: String? = null,
    @SerializedName("factor_value") val factorValue: Double? = null,
    @SerializedName("factor_version") val factorVersion: Int? = null,
    @SerializedName("factor_source") val factorSource: String? = null,
    @SerializedName("quantity") val quantity: Double? = null,
    @SerializedName("value") val value: Double? = null,
    @SerializedName("calculated_at") val calculatedAt: String? = null
)

data class NotificationPreferences(
    @SerializedName("in_app_enabled") val inAppEnabled: Boolean = true,
    @SerializedName("push_enabled") val pushEnabled: Boolean = false,
    @SerializedName("email_enabled") val emailEnabled: Boolean = false,
    @SerializedName("push_delivery_enabled") val pushDeliveryEnabled: Boolean = false
)

data class ApiErrorBody(
    @SerializedName("status") val status: Int = 0,
    @SerializedName("message") val message: String? = null,
    @SerializedName("error") val error: String? = null,
    @SerializedName("messages") val messages: Map<String, Any>? = null
)
