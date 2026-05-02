package com.campusgoods.app.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.data.repository.RecommendationRepository
import com.campusgoods.app.nlp.NlpService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val fastResults: List<Item> = emptyList(),
    val refinedResults: List<Item> = emptyList(),
    val isSearching: Boolean = false,
    val isRefining: Boolean = false,
    val recentSearches: List<String> = emptyList()
)

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val itemRepo = ItemRepository()
    private val authRepo = AuthRepository()
    private val nlp = NlpService(app)
    private val recommendRepo = RecommendationRepository(nlp)

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState

    private var searchJob: Job? = null

    init {
        loadRecentSearches()
    }

    fun onQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(query = query)
    }

    fun search(query: String) {
        if (query.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                query = query,
                isSearching = true,
                fastResults = emptyList(),
                refinedResults = emptyList()
            )

            // Save search history + extract tags for recommendations
            authRepo.currentUserId()?.let { uid ->
                itemRepo.saveSearchHistory(uid, query)
                launch {
                    try {
                        recommendRepo.updateUserTagsFromText(uid, query)
                    } catch (_: Exception) {}
                }
            }

            // Phase 1: Fast Jieba tokenization → immediate results
            val fastTags = nlp.tokenizeFast(query)
            val fastItems = if (fastTags.isNotEmpty()) {
                itemRepo.searchItemsByTags(fastTags)
            } else {
                itemRepo.searchItems(query)
            }
            _uiState.value = _uiState.value.copy(
                fastResults = fastItems,
                isSearching = false,
                isRefining = true
            )

            // Phase 2: Model-based refinement in background
            val modelTags = nlp.extractTags(query)
            if (modelTags.isNotEmpty() && modelTags != fastTags) {
                val refinedItems = itemRepo.searchItemsByTags(modelTags)
                val merged = (refinedItems + fastItems).distinctBy { it.id }
                _uiState.value = _uiState.value.copy(
                    refinedResults = merged,
                    isRefining = false
                )
            } else {
                _uiState.value = _uiState.value.copy(isRefining = false)
            }

            loadRecentSearches()
        }
    }

    fun loadMore() {
        // TODO: pagination for search results
    }

    private fun loadRecentSearches() {
        viewModelScope.launch {
            val uid = authRepo.currentUserId() ?: return@launch
            val history = itemRepo.getSearchHistory(uid, limit = 10)
            _uiState.value = _uiState.value.copy(
                recentSearches = history.map { it.keyword }.distinct()
            )
        }
    }

    val displayItems: List<Item>
        get() = _uiState.value.let { s ->
            if (s.refinedResults.isNotEmpty()) s.refinedResults else s.fastResults
        }
}
