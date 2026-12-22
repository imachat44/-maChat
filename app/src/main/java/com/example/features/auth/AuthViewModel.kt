package com.example.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val switchingAccountUid: String? = null,
    val passwordPromptTarget: SavedAccountEntry? = null,
    val passwordPromptReason: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val multiAccountManager: MultiAccountManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun setInfoMessage(message: String) {
        _uiState.update { it.copy(infoMessage = message, errorMessage = null) }
    }

    fun dismissPasswordPrompt() {
        _uiState.update { it.copy(passwordPromptTarget = null, passwordPromptReason = null) }
    }

    fun removeSavedAccount(uid: String) {
        multiAccountManager?.removeAccount(uid)
    }

    fun switchToSavedAccount(entry: SavedAccountEntry, suppliedPassword: String? = null) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    switchingAccountUid = entry.uid,
                    errorMessage = null,
                    infoMessage = null
                )
            }
            val result = repository.switchToSavedAccount(entry, suppliedPassword)
            result.onSuccess { outcome ->
                when (outcome) {
                    SwitchAccountOutcome.Switched -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                switchingAccountUid = null,
                                passwordPromptTarget = null,
                                passwordPromptReason = null
                            )
                        }
                    }
                    is SwitchAccountOutcome.NeedsPassword -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                switchingAccountUid = null,
                                passwordPromptTarget = outcome.entry,
                                passwordPromptReason = outcome.reason
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        switchingAccountUid = null,
                        errorMessage = err.message ?: "Hesaba giriş yapılamadı."
                    )
                }
            }
        }
    }

    fun login(identifier: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = repository.loginWithEmailOrUsername(identifier, password)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Giriş yapılamadı."
                    )
                }
            }
        }
    }

    fun register(username: String, email: String, password: String, confirmPassword: String) {
        if (password != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Şifreler eşleşmiyor. Lütfen kontrol edin.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = repository.registerWithEmailAndUsername(username, email, password)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Kayıt tamamlanamadı.") }
            }
        }
    }

    fun sendPasswordReset(identifier: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = repository.sendPasswordReset(identifier)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Şifre sıfırlama bağlantısı e-posta adresinize gönderildi."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Sıfırlama e-postası gönderilemedi.")
                }
            }
        }
    }
}
