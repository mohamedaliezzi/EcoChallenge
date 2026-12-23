package com.ecochallenge.app.api

/** Session courante : jeton d'accès, jeton de renouvellement et identifiant du participant. */
interface SessionStore {
    fun token(): String?
    fun refreshToken(): String?
    fun userId(): Long
    fun save(token: String, refreshToken: String?, userId: Long)
    fun clear()
}
