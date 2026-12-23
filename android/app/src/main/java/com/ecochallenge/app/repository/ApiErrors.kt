package com.ecochallenge.app.repository

import com.ecochallenge.app.R

/** Traduit le code HTTP et le message technique du serveur en message compréhensible pour le participant. */
object ApiErrors {
    /** Messages exacts du backend, comparés en minuscules et par fragment. L'ordre compte : du plus précis au plus général. */
    private val known = listOf(
        "invalid email or password" to R.string.error_invalid_credentials,
        "email already in use" to R.string.error_email_in_use,
        "account disabled" to R.string.error_account_disabled,
        "already participated" to R.string.error_already_participated,
        "not open for submissions" to R.string.error_challenge_closed,
        "challenge is not active" to R.string.error_challenge_closed,
        "insufficient points" to R.string.rewards_insufficient_points,
        "out of stock" to R.string.error_out_of_stock,
        "team with this name" to R.string.error_team_name_taken,
        "this user already belongs" to R.string.error_invitee_in_team,
        "already belong to a team" to R.string.team_only_one,
        "not a member" to R.string.error_not_member,
        "owner cannot leave" to R.string.error_owner_cannot_leave,
        "invitation already exists" to R.string.error_invitation_exists,
        "already been answered" to R.string.error_invitation_answered,
        "invite yourself" to R.string.error_invite_self,
        "old password" to R.string.error_old_password,
        "password must be different" to R.string.error_same_password,
        "password:" to R.string.auth_password_length,
        "email:" to R.string.auth_invalid_email,
        "file too large" to R.string.error_file_size,
        "file is empty" to R.string.error_file_empty,
        "file type" to R.string.error_file_type,
        "file content type" to R.string.error_file_type
    )

    fun resolve(code: Int, serverMessage: String?): Pair<Int, ErrorKind> {
        val kind = when (code) {
            401 -> ErrorKind.UNAUTHORIZED
            403 -> ErrorKind.FORBIDDEN
            404 -> ErrorKind.NOT_FOUND
            429 -> ErrorKind.RATE_LIMIT
            in 500..599 -> ErrorKind.SERVER
            else -> ErrorKind.BUSINESS
        }
        val lower = serverMessage.orEmpty().lowercase()
        val message = known.firstOrNull { (fragment, _) -> lower.contains(fragment) }?.second ?: when (kind) {
            ErrorKind.UNAUTHORIZED -> R.string.error_session_expired
            ErrorKind.FORBIDDEN -> R.string.error_forbidden
            ErrorKind.NOT_FOUND -> R.string.error_not_found
            ErrorKind.RATE_LIMIT -> R.string.error_rate_limit
            ErrorKind.SERVER -> R.string.error_server
            else -> if (code == 413) R.string.error_file_size else R.string.error_validation
        }
        return message to kind
    }
}
