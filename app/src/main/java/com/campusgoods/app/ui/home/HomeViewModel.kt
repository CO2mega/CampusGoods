package com.campusgoods.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.data.repository.RecommendationRepository
import com.campusgoods.app.nlp.NlpService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val items: List<Item> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val itemRepo = ItemRepository()
    private val authRepo = AuthRepository()
    private val nlp = NlpService(app)
    private val recommendRepo = RecommendationRepository(nlp)

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState

    private var page = 0
    private var seenIds = mutableSetOf<String>()

    init {
        loadRecommendations()
    }

    fun loadRecommendations() {
        viewModelScope.launch {
            _uiState.value = HomeUiState(isLoading = true)
            try {
                val userId = authRepo.currentUserId()
                val items = if (userId != null) {
                    recommendRepo.getRecommendations(userId, page = 0)
                } else {
                    itemRepo.getItems(page = 0)
                }
                page = 0
                seenIds = items.map { it.id }.toMutableSet()
                _uiState.value = HomeUiState(items = items)
            } catch (e: Exception) {
                _uiState.value = HomeUiState(error = e.message)
            }
        }
    }

    fun loadMore() {
        if (_uiState.value.isLoadingMore) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingMore = true)
            try {
                page++
                val userId = authRepo.currentUserId()
                val more = if (userId != null) {
                    recommendRepo.getRecommendations(userId, page = page)
                        .filter { it.id !in seenIds }
                } else {
                    itemRepo.getItems(page = page)
                        .filter { it.id !in seenIds }
                }
                seenIds.addAll(more.map { it.id })
                _uiState.value = _uiState.value.copy(
                    items = _uiState.value.items + more,
                    isLoadingMore = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingMore = false)
            }
        }
    }

    fun onItemViewed(userId: String, item: Item) {
        viewModelScope.launch {
            itemRepo.recordView(userId, item.id)
            val text = "${item.title} ${item.tags.joinToString(" ")}"
            recommendRepo.updateUserTagsFromText(userId, text)
        }
    }

    fun onSearch(userId: String, keyword: String) {
        viewModelScope.launch {
            itemRepo.saveSearchHistory(userId, keyword)
            recommendRepo.updateUserTagsFromText(userId, keyword)
        }
    }
}
