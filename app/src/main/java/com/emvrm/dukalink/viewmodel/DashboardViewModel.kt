package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.DashboardRepository
import com.emvrm.dukalink.model.DashboardData
import com.emvrm.dukalink.util.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val dashboardRepository: DashboardRepository = DashboardRepository()
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<DashboardData>>(UiState.Idle)
    val state: StateFlow<UiState<DashboardData>> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun load() {
        if (_state.value is UiState.Success) {
            refresh()
            return
        }
        _state.value = UiState.Loading
        fetch()
    }

    fun refresh() {
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        fetch()
    }

    fun retry() {
        _state.value = UiState.Loading
        fetch()
    }

    private fun fetch() {
        viewModelScope.launch {
            dashboardRepository.getDashboardData()
                .onSuccess { data ->
                    _state.value = UiState.Success(data)
                    _isRefreshing.value = false
                }
                .onFailure { error ->
                    if (_state.value !is UiState.Success) {
                        _state.value = UiState.Error(
                            error.message ?: "Unable to load the dashboard."
                        )
                    }
                    _isRefreshing.value = false
                }
        }
    }

    fun reset() {
        _state.value = UiState.Idle
        _isRefreshing.value = false
    }
}
