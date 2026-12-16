package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.AuthRepository
import com.emvrm.dukalink.model.BusinessSettings
import com.emvrm.dukalink.util.AppSettings
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.util.Validators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {
    private val _loginState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val loginState: StateFlow<UiState<Unit>> = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val registerState: StateFlow<UiState<Unit>> = _registerState.asStateFlow()

    private val _passwordResetState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val passwordResetState: StateFlow<UiState<Unit>> = _passwordResetState.asStateFlow()

    private val _logoutState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val logoutState: StateFlow<UiState<Unit>> = _logoutState.asStateFlow()

    private val _businessName = MutableStateFlow("")
    val businessName: StateFlow<String> = _businessName.asStateFlow()

    init {
        if (repository.isLoggedIn()) loadSettings()
    }

    fun login(email: String, password: String) {
        if (_loginState.value is UiState.Loading) return
        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        if (!Validators.isValidEmail(trimmedEmail)) {
            _loginState.value = UiState.Error("Enter a valid email address.")
            return
        }
        if (!Validators.isValidPassword(trimmedPassword)) {
            _loginState.value = UiState.Error("Password must be at least 6 characters.")
            return
        }

        _loginState.value = UiState.Loading
        viewModelScope.launch {
            repository.login(trimmedEmail, trimmedPassword)
                .onSuccess {
                    repository.getBusinessSettings().onSuccess { settings ->
                        AppSettings.update(settings)
                        _businessName.value = settings.businessName
                    }
                    _loginState.value = UiState.Success(Unit)
                }
                .onFailure { _loginState.value = UiState.Error(it.message ?: "Unable to log in. Please try again.") }
        }
    }

    fun register(email: String, password: String, businessName: String, confirmPassword: String) {
        if (_registerState.value is UiState.Loading) return
        val trimmedName = businessName.trim()
        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        val trimmedConfirmation = confirmPassword.trim()
        if (trimmedName.isBlank()) {
            _registerState.value = UiState.Error("Enter your business name.")
            return
        }
        if (!Validators.isValidEmail(trimmedEmail)) {
            _registerState.value = UiState.Error("Enter a valid email address.")
            return
        }
        if (!Validators.isValidPassword(trimmedPassword)) {
            _registerState.value = UiState.Error("Password must be at least 6 characters.")
            return
        }
        if (trimmedPassword != trimmedConfirmation) {
            _registerState.value = UiState.Error("Passwords do not match.")
            return
        }

        _registerState.value = UiState.Loading
        viewModelScope.launch {
            repository.register(trimmedEmail, trimmedPassword, trimmedName)
                .onSuccess { profile ->
                    _businessName.value = profile.businessName
                    AppSettings.update(BusinessSettings(businessName = profile.businessName))
                    _registerState.value = UiState.Success(Unit)
                }
                .onFailure { _registerState.value = UiState.Error(it.message ?: "Unable to create your account.") }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_passwordResetState.value is UiState.Loading) return
        val trimmedEmail = email.trim()
        if (!Validators.isValidEmail(trimmedEmail)) {
            _passwordResetState.value = UiState.Error("Enter a valid email address first.")
            return
        }

        _passwordResetState.value = UiState.Loading
        viewModelScope.launch {
            repository.sendPasswordReset(trimmedEmail)
                .onSuccess { _passwordResetState.value = UiState.Success(Unit) }
                .onFailure { _passwordResetState.value = UiState.Error(it.message ?: "Unable to send a reset email.") }
        }
    }

    fun logout() {
        if (_logoutState.value is UiState.Loading) return
        _logoutState.value = UiState.Loading
        viewModelScope.launch {
            repository.logout()
                .onSuccess {
                    _businessName.value = ""
                    AppSettings.reset()
                    _logoutState.value = UiState.Success(Unit)
                }
                .onFailure { _logoutState.value = UiState.Error(it.message ?: "Unable to log out.") }
        }
    }

    fun isLoggedIn(): Boolean = repository.isLoggedIn()

    fun currentUserId(): String? = repository.currentUserId()

    fun resetLoginState() { _loginState.value = UiState.Idle }
    fun resetRegisterState() { _registerState.value = UiState.Idle }
    fun resetPasswordResetState() { _passwordResetState.value = UiState.Idle }
    fun resetLogoutState() { _logoutState.value = UiState.Idle }

    fun loadSettings() {
        viewModelScope.launch {
            repository.getBusinessSettings().onSuccess { settings ->
                AppSettings.update(settings)
                _businessName.value = settings.businessName
            }
        }
    }
}
