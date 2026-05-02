package com.campusgoods.app.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.*
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.data.repository.MessageRepository
import com.campusgoods.app.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ConversationListUiState(
    val conversations: List<ConversationWithDetails> = emptyList(),
    val isLoading: Boolean = false
)

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val isLoading: Boolean = false,
    val otherUser: Profile? = null,
    val item: Item? = null,
    val conversation: Conversation? = null,
    val isBuyer: Boolean = false
)

class MessagesViewModel : ViewModel() {
    private val messageRepo = MessageRepository()
    private val itemRepo = ItemRepository()
    private val profileRepo = ProfileRepository()
    private val authRepo = AuthRepository()

    private val _listState = MutableStateFlow(ConversationListUiState())
    val listState: StateFlow<ConversationListUiState> = _listState

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState

    private var currentConversationId: String? = null

    fun loadConversations() {
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            _listState.value = ConversationListUiState(isLoading = true)
            try {
                val convs = messageRepo.getConversationsForUser(userId)
                val details = convs.mapNotNull { conv ->
                    val item = itemRepo.getItemById(conv.itemId) ?: return@mapNotNull null
                    val otherId = if (conv.buyerId == userId) conv.sellerId else conv.buyerId
                    val other = profileRepo.getProfile(otherId) ?: return@mapNotNull null
                    val msgs = messageRepo.getMessages(conv.id)
                    ConversationWithDetails(conv, item, other, msgs.lastOrNull())
                }
                _listState.value = ConversationListUiState(conversations = details)
            } catch (e: Exception) {
                _listState.value = ConversationListUiState()
            }
        }
    }

    fun loadChat(conversationId: String) {
        currentConversationId = conversationId
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            _chatState.value = ChatUiState(isLoading = true)
            try {
                val msgs = messageRepo.getMessages(conversationId)
                messageRepo.markMessagesRead(conversationId, userId)
                // Load conversation details
                val convs = messageRepo.getConversationsForUser(userId)
                val conv = convs.find { it.id == conversationId }
                val item = conv?.let { itemRepo.getItemById(it.itemId) }
                val otherId = conv?.let { if (it.buyerId == userId) it.sellerId else it.buyerId }
                val other = otherId?.let { profileRepo.getProfile(it) }
                val isBuyer = conv?.buyerId == userId
                _chatState.value = ChatUiState(
                    messages = msgs, otherUser = other, item = item,
                    conversation = conv, isBuyer = isBuyer
                )

                // Subscribe to realtime
                messageRepo.subscribeToMessages(conversationId).collect { newMsg ->
                    _chatState.value = _chatState.value.copy(
                        messages = _chatState.value.messages + newMsg
                    )
                }
            } catch (e: Exception) {
                _chatState.value = ChatUiState()
            }
        }
    }

    fun sendMessage(content: String) {
        val convId = currentConversationId ?: return
        val senderId = authRepo.currentUserId() ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            try {
                val msg = messageRepo.sendMessage(convId, senderId, content)
                _chatState.value = _chatState.value.copy(
                    messages = _chatState.value.messages + msg
                )
            } catch (e: Exception) { /* ignore */ }
        }
    }

    fun payForItem() {
        val convId = currentConversationId ?: return
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            try {
                messageRepo.updateOrderStatus(convId, "paid", userId)
                val conv = messageRepo.getConversation(convId)
                _chatState.value = _chatState.value.copy(conversation = conv)
            } catch (e: Exception) { /* ignore */ }
        }
    }

    fun shipItem() {
        val convId = currentConversationId ?: return
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            try {
                messageRepo.updateOrderStatus(convId, "shipped", userId)
                val conv = messageRepo.getConversation(convId)
                _chatState.value = _chatState.value.copy(conversation = conv)
            } catch (e: Exception) { /* ignore */ }
        }
    }
}
