package com.campusgoods.app.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.Conversation
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.model.Profile
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.data.repository.MessageRepository
import com.campusgoods.app.data.repository.ProfileRepository
import com.campusgoods.app.data.repository.RecommendationRepository
import com.campusgoods.app.nlp.NlpService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val item: Item? = null,
    val seller: Profile? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val conversationId: String? = null,
    val isCurrentUserSeller: Boolean = false
)

class DetailViewModel(app: Application) : AndroidViewModel(app) {
    private val itemRepo = ItemRepository()
    private val profileRepo = ProfileRepository()
    private val messageRepo = MessageRepository()
    private val authRepo = AuthRepository()
    private val nlp = NlpService(app)
    private val recommendRepo = RecommendationRepository(nlp)

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState

    fun loadItem(itemId: String) {
        viewModelScope.launch {
            _uiState.value = DetailUiState(isLoading = true)
            try {
                val item = itemRepo.getItemById(itemId) ?: return@launch
                val seller = profileRepo.getProfile(item.sellerId)
                val currentUserId = authRepo.currentUserId()
                _uiState.value = DetailUiState(
                    item = item,
                    seller = seller,
                    isCurrentUserSeller = currentUserId == item.sellerId
                )
                // Record view + extract tags for recommendations
                currentUserId?.let { uid ->
                    itemRepo.recordView(uid, itemId)
                    launch {
                        try {
                            val text = "${item.title} ${item.tags.joinToString(" ")}"
                            recommendRepo.updateUserTagsFromText(uid, text)
                        } catch (_: Exception) {}
                    }
                }
            } catch (e: Exception) {
                _uiState.value = DetailUiState(error = e.message)
            }
        }
    }

    fun onWantItem(onNavigateToChat: (String) -> Unit) {
        val item = _uiState.value.item ?: return
        val buyerId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            try {
                val conv = messageRepo.getOrCreateConversation(
                    itemId = item.id,
                    buyerId = buyerId,
                    sellerId = item.sellerId
                )
                onNavigateToChat(conv.id)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun markAsSold() {
        val itemId = _uiState.value.item?.id ?: return
        viewModelScope.launch {
            itemRepo.markAsSold(itemId)
            _uiState.value = _uiState.value.copy(
                item = _uiState.value.item?.copy(status = "sold")
            )
        }
    }

    fun relistItem() {
        val itemId = _uiState.value.item?.id ?: return
        viewModelScope.launch {
            itemRepo.relistItem(itemId)
            _uiState.value = _uiState.value.copy(
                item = _uiState.value.item?.copy(status = "active")
            )
        }
    }

    fun deleteItem(onDeleted: () -> Unit) {
        val itemId = _uiState.value.item?.id ?: return
        viewModelScope.launch {
            itemRepo.deleteItem(itemId)
            onDeleted()
        }
    }
}
