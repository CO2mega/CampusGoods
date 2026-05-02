package com.campusgoods.app.data.repository

import com.campusgoods.app.data.AppError
import com.campusgoods.app.data.model.Conversation
import com.campusgoods.app.data.model.Message
import com.campusgoods.app.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.PostgresAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class MessageRepository {
    private val db = SupabaseClient.client.postgrest

    suspend fun getOrCreateConversation(itemId: String, buyerId: String, sellerId: String): Conversation = try {
        val existing = db["conversations"].select {
            filter {
                eq("item_id", itemId)
                eq("buyer_id", buyerId)
            }
            limit(1)
        }.decodeSingleOrNull<Conversation>()

        existing ?: db["conversations"].insert(
            mapOf("item_id" to itemId, "buyer_id" to buyerId, "seller_id" to sellerId)
        ) { select() }.decodeSingle()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getConversationsForUser(userId: String): List<Conversation> = try {
        db["conversations"].select {
            filter {
                or {
                    eq("buyer_id", userId)
                    eq("seller_id", userId)
                }
            }
            order("created_at", Order.DESCENDING)
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getMessages(conversationId: String): List<Message> = try {
        db["messages"].select {
            filter { eq("conversation_id", conversationId) }
            order("created_at", Order.ASCENDING)
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun sendMessage(conversationId: String, senderId: String, content: String): Message = try {
        db["messages"].insert(
            mapOf(
                "conversation_id" to conversationId,
                "sender_id" to senderId,
                "content" to content
            )
        ) { select() }.decodeSingle()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun markMessagesRead(conversationId: String, userId: String) = try {
        db["messages"].update(mapOf("is_read" to true)) {
            filter {
                eq("conversation_id", conversationId)
                neq("sender_id", userId)
                eq("is_read", false)
            }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    fun subscribeToMessages(conversationId: String): Flow<Message> {
        val channel = SupabaseClient.client.realtime.channel("messages:$conversationId")
        return channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
        }.map { action ->
            Json.decodeFromString<Message>(action.record.toString())
        }
    }

    suspend fun updateOrderStatus(conversationId: String, status: String, userId: String) = try {
        SupabaseClient.client.postgrest.rpc("update_order_status", buildJsonObject {
            put("p_conversation_id", conversationId)
            put("p_status", status)
            put("p_user_id", userId)
        })
        Unit
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getConversation(conversationId: String): Conversation? = try {
        db["conversations"].select {
            filter { eq("id", conversationId) }
            limit(1)
        }.decodeSingleOrNull()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }
}
