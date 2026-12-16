package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.AuthRepository
import com.emvrm.dukalink.model.BusinessSettings
import com.emvrm.dukalink.util.AppSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsFormState(
    val businessName: String = "",
    val businessPhone: String = "",
    val lowStockThreshold: String = "5",
    val currencyPrefix: String = "KSh ",
    val language: String = "en",
    val email: String = "",
    val businessNameError: String? = null,
    val thresholdError: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false
)

class SettingsViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsFormState())
    val state: StateFlow<SettingsFormState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, email = authRepository.currentEmail()) }
        viewModelScope.launch {
            authRepository.getBusinessSettings()
                .onSuccess { settings ->
                    AppSettings.update(settings)
                    _state.update {
                        it.copy(
                            businessName = settings.businessName,
                            businessPhone = settings.businessPhone,
                            lowStockThreshold = settings.lowStockThreshold.toString(),
                            currencyPrefix = settings.currencyPrefix,
                            language = settings.language,
                            email = authRepository.currentEmail(),
                            isLoading = false
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            email = authRepository.currentEmail()
                        )
                    }
                    _messages.tryEmit(error.message ?: "Unable to load settings.")
                }
        }
    }

    fun setBusinessName(value: String) {
        _state.update { it.copy(businessName = value, businessNameError = null) }
    }

    fun setBusinessPhone(value: String) {
        _state.update { it.copy(businessPhone = value) }
    }

    fun setLowStockThreshold(value: String) {
        _state.update {
            it.copy(
                lowStockThreshold = value.filter { ch -> ch.isDigit() },
                thresholdError = null
            )
        }
    }

    fun setCurrencyPrefix(value: String) {
        _state.update { it.copy(currencyPrefix = value) }
    }

    fun setLanguage(language: String) {
        _state.update { it.copy(language = if (language == "sw") "sw" else "en") }
    }

    fun save() {
        val current = _state.value
        if (current.isSaving) return
        val name = current.businessName.trim()
        val thresholdText = current.lowStockThreshold.trim()
        val threshold = thresholdText.toIntOrNull()
        val nameError = if (name.isEmpty()) "Enter your business name." else null
        val thresholdError = when {
            threshold == null -> "Enter a number from 0 to 100."
            threshold < 0 || threshold > 100 -> "Enter a number from 0 to 100."
            else -> null
        }
        if (nameError != null || thresholdError != null) {
            _state.update {
                it.copy(businessNameError = nameError, thresholdError = thresholdError)
            }
            return
        }
        val prefix = current.currencyPrefix.trim().ifBlank { "KSh" }
        val settings = BusinessSettings(
            businessName = name,
            businessPhone = current.businessPhone.trim(),
            lowStockThreshold = threshold ?: 5,
            currencyPrefix = if (prefix.endsWith(" ")) prefix else "$prefix ",
            language = current.language
        )
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            authRepository.updateBusinessSettings(settings)
                .onSuccess {
                    AppSettings.update(settings)
                    _state.update {
                        it.copy(
                            isSaving = false,
                            currencyPrefix = settings.currencyPrefix,
                            businessName = settings.businessName,
                            businessPhone = settings.businessPhone,
                            lowStockThreshold = settings.lowStockThreshold.toString()
                        )
                    }
                    _messages.tryEmit("Settings saved.")
                }
                .onFailure { error ->
                    _state.update { it.copy(isSaving = false) }
                    _messages.tryEmit(error.message ?: "Unable to save settings. Please try again.")
                }
        }
    }

    fun reset() {
        _state.value = SettingsFormState(isLoading = false)
    }
}
