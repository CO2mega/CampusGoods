package com.campusgoods.app.ui.publish

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.nlp.NlpService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class PublishUiState(
    val title: String = "",
    val description: String = "",
    val price: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val imageUris: List<Uri> = emptyList(),
    val isExtractingTags: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

val CATEGORIES = listOf("教材书籍", "电子数码", "生活用品", "服装鞋帽", "运动器材", "乐器", "其他")

class PublishViewModel(app: Application) : AndroidViewModel(app) {
    private val itemRepo = ItemRepository()
    private val authRepo = AuthRepository()
    private val nlp = NlpService(app)

    private val _uiState = MutableStateFlow(PublishUiState())
    val uiState: StateFlow<PublishUiState> = _uiState

    private var editingItemId: String? = null

    fun loadForEdit(itemId: String) {
        viewModelScope.launch {
            val item = itemRepo.getItemById(itemId) ?: return@launch
            editingItemId = itemId
            _uiState.value = PublishUiState(
                title = item.title,
                description = item.description,
                price = item.price.toString(),
                category = item.category,
                tags = item.tags
            )
        }
    }

    fun onTitleChange(v: String) { _uiState.value = _uiState.value.copy(title = v) }
    fun onDescriptionChange(v: String) { _uiState.value = _uiState.value.copy(description = v) }
    fun onPriceChange(v: String) {
        if (v.isEmpty() || v.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
            _uiState.value = _uiState.value.copy(price = v)
        }
    }
    fun onCategoryChange(v: String) { _uiState.value = _uiState.value.copy(category = v) }
    fun onImagesSelected(uris: List<Uri>) { _uiState.value = _uiState.value.copy(imageUris = uris) }
    fun removeImage(uri: Uri) {
        _uiState.value = _uiState.value.copy(imageUris = _uiState.value.imageUris - uri)
    }

    fun extractTagsFromContent() {
        val text = "${_uiState.value.title} ${_uiState.value.description} ${_uiState.value.category}"
        if (text.isBlank()) return
        _uiState.value = _uiState.value.copy(isExtractingTags = true)
        viewModelScope.launch {
            val tags = nlp.extractTags(text)
            _uiState.value = _uiState.value.copy(tags = tags, isExtractingTags = false)
        }
    }

    fun removeTag(tag: String) {
        _uiState.value = _uiState.value.copy(tags = _uiState.value.tags - tag)
    }

    fun addTag(tag: String) {
        if (tag.isNotBlank() && tag !in _uiState.value.tags) {
            _uiState.value = _uiState.value.copy(tags = _uiState.value.tags + tag)
        }
    }

    fun submit(context: android.content.Context) {
        val s = _uiState.value
        val price = s.price.toDoubleOrNull()
        if (s.title.isBlank() || price == null || s.category.isBlank()) {
            _uiState.value = s.copy(error = "请填写完整信息")
            return
        }
        val userId = authRepo.currentUserId() ?: run {
            _uiState.value = s.copy(error = "请先登录")
            return
        }

        viewModelScope.launch {
            _uiState.value = s.copy(isSubmitting = true)
            try {
                // Upload images
                val imageUrls = s.imageUris.map { uri ->
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes() ?: return@map null
                    val ext = context.contentResolver.getType(uri)?.substringAfter("/") ?: "jpg"
                    itemRepo.uploadImage(userId, bytes, "${UUID.randomUUID()}.$ext")
                }.filterNotNull()

                // Extract tags if not already done
                val tags = if (s.tags.isEmpty()) {
                    nlp.extractTags("${s.title} ${s.description} ${s.category}")
                } else s.tags

                val item = Item(
                    id = editingItemId ?: "",
                    sellerId = userId,
                    title = s.title,
                    description = s.description,
                    price = price,
                    category = s.category,
                    tags = tags,
                    images = imageUrls
                )

                if (editingItemId != null) {
                    itemRepo.updateItem(item)
                } else {
                    itemRepo.createItem(item)
                }
                _uiState.value = PublishUiState(isSuccess = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isSubmitting = false, error = e.message)
            }
        }
    }
}
