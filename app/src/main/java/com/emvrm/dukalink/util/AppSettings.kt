package com.emvrm.dukalink.util

import com.emvrm.dukalink.model.BusinessSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One place for the signed-in user's settings. Screens and formatters read from here.
 */
object AppSettings {
    private val _settings = MutableStateFlow(BusinessSettings())
    val settings: StateFlow<BusinessSettings> = _settings.asStateFlow()

    val current: BusinessSettings
        get() = _settings.value

    fun update(settings: BusinessSettings) {
        _settings.value = settings
    }

    fun reset() {
        _settings.value = BusinessSettings()
    }
}
