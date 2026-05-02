package com.campusgoods.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusgoods.app.data.AppError
import com.campusgoods.app.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    val signUpSuccess: Boolean = false,
    val needsEmailVerification: Boolean = false
)

class AuthViewModel : ViewModel() {
    private val repo = AuthRepository()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState

    fun signIn(email: String, password: String) {
        if (!repo.isEduEmail(email)) {
            _uiState.value = AuthUiState(error = "请使用包含 edu 的教育邮箱注册")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            try {
                repo.signIn(email, password)
                _uiState.value = AuthUiState(isSuccess = true)
            } catch (e: Exception) {
                val msg = e.message ?: AppError.GENERIC
                _uiState.value = AuthUiState(
                    error = msg,
                    needsEmailVerification = msg == AppError.UNVERIFIED_EMAIL
                )
            }
        }
    }

    fun signUp(email: String, password: String, nickname: String) {
        if (!repo.isEduEmail(email)) {
            _uiState.value = AuthUiState(error = "请使用包含 edu 的教育邮箱注册")
            return
        }
        if (nickname.isBlank()) {
            _uiState.value = AuthUiState(error = "请输入昵称")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            try {
                repo.signUp(email, password, nickname)
                _uiState.value = AuthUiState(signUpSuccess = true, error = AppError.SIGN_UP_SUCCESS)
            } catch (e: Exception) {
                _uiState.value = AuthUiState(error = e.message ?: AppError.GENERIC)
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
