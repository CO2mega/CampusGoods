package com.campusgoods.app.data.repository

import com.campusgoods.app.data.AppError
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.campusgoods.app.data.remote.SupabaseClient

class AuthRepository {
    private val auth = SupabaseClient.client.auth

    fun currentUserId(): String? = auth.currentUserOrNull()?.id

    fun isLoggedIn(): Boolean = auth.currentUserOrNull() != null

    /** Returns true if the current user has confirmed their email. */
    fun isEmailVerified(): Boolean =
        auth.currentUserOrNull()?.emailConfirmedAt != null

    /**
     * Signs up a new user. Supabase will send a confirmation email.
     * The user must click the link before they can sign in.
     */
    suspend fun signUp(email: String, password: String, nickname: String) {
        try {
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
                this.data = buildJsonObject { put("nickname", nickname) }
            }
        } catch (e: Exception) {
            throw Exception(AppError.sanitize(e))
        }
    }

    /**
     * Signs in and enforces email verification.
     * Throws with a friendly message if the email is not yet confirmed.
     */
    suspend fun signIn(email: String, password: String) {
        try {
            auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
        } catch (e: Exception) {
            // Sign-out any partial session before surfacing the error
            runCatching { auth.signOut() }
            throw Exception(AppError.sanitize(e))
        }

        // Post-login guard: reject unverified accounts
        if (!isEmailVerified()) {
            runCatching { auth.signOut() }
            throw Exception(AppError.UNVERIFIED_EMAIL)
        }
    }

    suspend fun signOut() {
        try {
            auth.signOut()
        } catch (e: Exception) {
            throw Exception(AppError.sanitize(e))
        }
    }

    fun isEduEmail(email: String): Boolean = email.contains("edu", ignoreCase = true)
}
