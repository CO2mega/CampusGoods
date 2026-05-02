package com.campusgoods.app.data.repository

import com.campusgoods.app.data.AppError
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.model.ItemView
import com.campusgoods.app.data.model.SearchHistory
import com.campusgoods.app.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ItemRepository {
    private val db = SupabaseClient.client.postgrest
    private val storage = SupabaseClient.client.storage

    suspend fun getItems(page: Int = 0, pageSize: Int = 20): List<Item> = try {
        db["items"].select {
            filter { eq("status", "active") }
            order("created_at", Order.DESCENDING)
            range(page.toLong() * pageSize, (page.toLong() + 1) * pageSize - 1)
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getItemsByTags(tags: List<String>, excludeIds: List<String> = emptyList(), limit: Int = 20): List<Item> {
        if (tags.isEmpty()) return emptyList()
        val tagsArray = tags.joinToString(",", "{", "}")
        return try {
            db["items"].select {
                filter {
                    eq("status", "active")
                    filter("tags", io.github.jan.supabase.postgrest.query.filter.FilterOperator.OV, tagsArray)
                }
                order("created_at", Order.DESCENDING)
                limit(limit.toLong())
            }.decodeList<Item>().filter { it.id !in excludeIds }
        } catch (e: Exception) {
            throw Exception(AppError.sanitize(e))
        }
    }

    suspend fun searchItems(query: String, page: Int = 0, pageSize: Int = 20): List<Item> = try {
        db["items"].select {
            filter {
                eq("status", "active")
                or {
                    ilike("title", "%$query%")
                    ilike("description", "%$query%")
                }
            }
            order("created_at", Order.DESCENDING)
            range(page.toLong() * pageSize, (page.toLong() + 1) * pageSize - 1)
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun searchItemsByTags(tags: List<String>, page: Int = 0, pageSize: Int = 20): List<Item> {
        if (tags.isEmpty()) return emptyList()
        val tagsArray = tags.joinToString(",", "{", "}")
        return try {
            db["items"].select {
                filter {
                    eq("status", "active")
                    filter("tags", io.github.jan.supabase.postgrest.query.filter.FilterOperator.OV, tagsArray)
                }
                order("created_at", Order.DESCENDING)
                range(page.toLong() * pageSize, (page.toLong() + 1) * pageSize - 1)
            }.decodeList()
        } catch (e: Exception) {
            throw Exception(AppError.sanitize(e))
        }
    }

    suspend fun getItemById(id: String): Item? = try {
        db["items"].select {
            filter { eq("id", id) }
            limit(1)
        }.decodeSingleOrNull()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getItemsBySeller(sellerId: String): List<Item> = try {
        db["items"].select {
            filter {
                eq("seller_id", sellerId)
                neq("status", "deleted")
            }
            order("created_at", Order.DESCENDING)
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getItemsBoughtByUser(userId: String): List<Item> = try {
        val convs = db["conversations"].select {
            filter {
                eq("buyer_id", userId)
                or {
                    eq("order_status", "paid")
                    eq("order_status", "shipped")
                    eq("order_status", "completed")
                }
            }
            order("created_at", Order.DESCENDING)
        }.decodeList<com.campusgoods.app.data.model.Conversation>()
        convs.mapNotNull { getItemById(it.itemId) }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun createItem(item: Item): Item = try {
        db["items"].insert(item) { select() }.decodeSingle()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun updateItem(item: Item) = try {
        db["items"].update(item) {
            filter { eq("id", item.id) }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun deleteItem(id: String) = try {
        db["items"].update(mapOf("status" to "deleted")) {
            filter { eq("id", id) }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun markAsSold(id: String) = try {
        db["items"].update(mapOf("status" to "sold")) {
            filter { eq("id", id) }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun relistItem(id: String) = try {
        db["items"].update(mapOf("status" to "active")) {
            filter { eq("id", id) }
        }
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun recordView(userId: String, itemId: String) = try {
        db["item_views"].insert(mapOf("user_id" to userId, "item_id" to itemId))
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getRecentViews(userId: String, limit: Int = 30): List<ItemView> = try {
        db["item_views"].select {
            filter { eq("user_id", userId) }
            order("viewed_at", Order.DESCENDING)
            limit(limit.toLong())
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun saveSearchHistory(userId: String, keyword: String) = try {
        db["search_history"].insert(mapOf("user_id" to userId, "keyword" to keyword))
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun getSearchHistory(userId: String, limit: Int = 30): List<SearchHistory> = try {
        db["search_history"].select {
            filter { eq("user_id", userId) }
            order("searched_at", Order.DESCENDING)
            limit(limit.toLong())
        }.decodeList()
    } catch (e: Exception) {
        throw Exception(AppError.sanitize(e))
    }

    suspend fun uploadImage(userId: String, imageBytes: ByteArray, fileName: String): String =
        withContext(Dispatchers.IO) {
            try {
                val path = "$userId/$fileName"
                storage["item-images"].upload(path, imageBytes) { upsert = true }
                storage["item-images"].publicUrl(path)
            } catch (e: Exception) {
                throw Exception(AppError.sanitize(e))
            }
        }
}
