package com.campusgoods.app.data.repository

import com.campusgoods.app.data.AppError
import com.campusgoods.app.data.model.Profile
import com.campusgoods.app.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ProfileRepository {
    private val db = SupabaseClient.client.postgrest

    suspend fun getProfile(userId: String): Profile? = try {
        db["profiles"].select {
            filter { eq("id", userId) }
            limit(1)
        }.decodeSingleOrNull()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun updateProfile(userId: String, nickname: String, avatarUrl: String?) = try {
        val update = buildMap<String, Any?> {
            put("nickname", nickname)
            if (avatarUrl != null) put("avatar_url", avatarUrl)
        }
        db["profiles"].update(update) {
            filter { eq("id", userId) }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun recharge(userId: String, amount: Double) = try {
        SupabaseClient.client.postgrest.rpc("recharge_balance", buildJsonObject {
            put("p_user_id", userId)
            put("p_amount", amount)
        })
        Unit
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }
}
