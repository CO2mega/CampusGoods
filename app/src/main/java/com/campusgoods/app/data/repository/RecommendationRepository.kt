package com.campusgoods.app.data.repository

import com.campusgoods.app.data.AppError
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.remote.SupabaseClient
import com.campusgoods.app.nlp.NlpService
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

class RecommendationRepository(private val nlp: NlpService) {
    private val db = SupabaseClient.client.postgrest

    suspend fun getRecommendations(userId: String, page: Int = 0, pageSize: Int = 20): List<Item> = try {
        db.rpc(
            "get_recommendations",
            buildJsonObject {
                put("p_user_id", userId)
                put("p_limit", pageSize)
                put("p_offset", page * pageSize)
            }
        ).decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun updateUserTagsFromText(userId: String, text: String) {
        val tags = nlp.tokenizeFast(text).take(5)
        if (tags.isEmpty()) return
        try {
            db.rpc(
                "upsert_user_tags",
                buildJsonObject {
                    put("p_user_id", userId)
                    putJsonArray("p_tags") { tags.forEach { add(JsonPrimitive(it)) } }
                }
            )
        } catch (e: Exception) {
            throw Exception(AppError.sanitize(e))
        }
    }
}
