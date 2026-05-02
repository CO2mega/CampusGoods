package com.campusgoods.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val id: String = "",
    val nickname: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val balance: Double = 0.0,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class Item(
    val id: String = "",
    @SerialName("seller_id") val sellerId: String = "",
    val title: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val category: String = "",
    val tags: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val status: String = "active",
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ItemView(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("viewed_at") val viewedAt: String = ""
)

@Serializable
data class SearchHistory(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val keyword: String = "",
    @SerialName("searched_at") val searchedAt: String = ""
)

@Serializable
data class Conversation(
    val id: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("buyer_id") val buyerId: String = "",
    @SerialName("seller_id") val sellerId: String = "",
    @SerialName("order_status") val orderStatus: String = "none",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class Message(
    val id: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("sender_id") val senderId: String = "",
    val content: String = "",
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class UserTag(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val tag: String = "",
    val weight: Int = 1,
    @SerialName("updated_at") val updatedAt: String = ""
)

// UI-only composite model
data class ConversationWithDetails(
    val conversation: Conversation,
    val item: Item,
    val otherUser: Profile,
    val lastMessage: Message?
)
