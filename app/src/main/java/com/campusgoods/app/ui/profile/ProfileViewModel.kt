package com.campusgoods.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.data.model.Profile
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.data.repository.ItemRepository
import com.campusgoods.app.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: Profile? = null,
    val myItems: List<Item> = emptyList(),
    val boughtItems: List<Item> = emptyList(),
    val isLoading: Boolean = false,
    val isSignedOut: Boolean = false,
    val showRechargeDialog: Boolean = false,
    val rechargeError: String? = null
)

class ProfileViewModel : ViewModel() {
    private val profileRepo = ProfileRepository()
    private val itemRepo = ItemRepository()
    private val authRepo = AuthRepository()

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState

    fun load() {
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            _uiState.value = ProfileUiState(isLoading = true)
            try {
                val profile = profileRepo.getProfile(userId)
                val items = itemRepo.getItemsBySeller(userId)
                val bought = itemRepo.getItemsBoughtByUser(userId)
                _uiState.value = ProfileUiState(profile = profile, myItems = items, boughtItems = bought)
            } catch (e: Exception) {
                _uiState.value = ProfileUiState()
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepo.signOut()
            _uiState.value = ProfileUiState(isSignedOut = true)
        }
    }

    fun showRechargeDialog() {
        _uiState.value = _uiState.value.copy(showRechargeDialog = true, rechargeError = null)
    }

    fun dismissRechargeDialog() {
        _uiState.value = _uiState.value.copy(showRechargeDialog = false, rechargeError = null)
    }

    fun recharge(amountStr: String) {
        val amount = amountStr.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _uiState.value = _uiState.value.copy(rechargeError = "请输入有效金额")
            return
        }
        val userId = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            try {
                profileRepo.recharge(userId, amount)
                _uiState.value = _uiState.value.copy(showRechargeDialog = false, rechargeError = null)
                load()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(rechargeError = e.message)
            }
        }
    }
}
