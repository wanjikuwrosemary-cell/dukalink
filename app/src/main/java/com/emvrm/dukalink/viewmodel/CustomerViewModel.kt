package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.CustomerRepository
import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.CustomerDraft
import com.emvrm.dukalink.model.CustomerFormState
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.util.Validators
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CustomerListState {
    data object Loading : CustomerListState
    data object Empty : CustomerListState
    data class Error(val message: String) : CustomerListState
    data class Data(val customers: List<Customer>) : CustomerListState
}

class CustomerViewModel(
    private val repository: CustomerRepository = CustomerRepository()
) : ViewModel() {
    private val _listState = MutableStateFlow<CustomerListState>(CustomerListState.Loading)
    val listState: StateFlow<CustomerListState> = _listState.asStateFlow()

    private val _allCustomers = MutableStateFlow<List<Customer>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredCustomers: StateFlow<List<Customer>> =
        combine(_allCustomers, _searchQuery) { customers, query ->
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                customers
            } else {
                customers.filter { customer ->
                    customer.name.contains(trimmed, ignoreCase = true) ||
                        customer.phone.contains(trimmed, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _formState = MutableStateFlow(CustomerFormState())
    val formState: StateFlow<CustomerFormState> = _formState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<Customer>>(UiState.Idle)
    val detailState: StateFlow<UiState<Customer>> = _detailState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var preparedFormKey: String? = null

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadCustomers() {
        if (_listState.value !is CustomerListState.Data) {
            _listState.value = CustomerListState.Loading
        }
        viewModelScope.launch {
            repository.getCustomers()
                .onSuccess { customers ->
                    _allCustomers.value = customers
                    _listState.value = if (customers.isEmpty()) {
                        CustomerListState.Empty
                    } else {
                        CustomerListState.Data(customers)
                    }
                }
                .onFailure { error ->
                    _listState.value = CustomerListState.Error(
                        error.message ?: "Unable to load customers."
                    )
                }
        }
    }

    fun loadCustomer(customerId: String, force: Boolean = false) {
        val current = _detailState.value
        if (!force && current is UiState.Success && current.data.id == customerId) return
        _detailState.value = UiState.Loading
        viewModelScope.launch {
            repository.getCustomer(customerId)
                .onSuccess { customer -> _detailState.value = UiState.Success(customer) }
                .onFailure { error ->
                    _detailState.value = UiState.Error(
                        error.message ?: "Unable to load this customer."
                    )
                }
        }
    }

    fun prepareForm(customerId: String?) {
        val key = customerId ?: ADD_FORM_KEY
        if (preparedFormKey == key) return
        preparedFormKey = key
        if (customerId == null) {
            _formState.value = CustomerFormState()
            return
        }
        _formState.value = CustomerFormState(isLoading = true)
        viewModelScope.launch {
            repository.getCustomer(customerId)
                .onSuccess { customer ->
                    if (preparedFormKey == key) {
                        _formState.value = CustomerFormState(
                            name = customer.name,
                            phone = customer.phone,
                            email = customer.email,
                            notes = customer.notes,
                            creditBalance = formatCreditInput(customer.creditBalance)
                        )
                    }
                }
                .onFailure { error ->
                    if (preparedFormKey == key) {
                        _formState.value = CustomerFormState()
                        _messages.tryEmit(error.message ?: "Unable to load this customer.")
                    }
                }
        }
    }

    fun updateName(value: String) {
        _formState.update { state ->
            state.copy(
                name = value,
                nameError = if (state.nameError != null && value.isNotBlank()) null else state.nameError
            )
        }
    }

    fun updatePhone(value: String) {
        _formState.update { state ->
            state.copy(
                phone = value,
                phoneError = if (state.phoneError != null && Validators.isValidCustomerPhone(value)) null else state.phoneError
            )
        }
    }

    fun updateEmail(value: String) {
        _formState.update { state ->
            state.copy(
                email = value,
                emailError = if (state.emailError != null && Validators.isValidEmail(value.trim())) null else state.emailError
            )
        }
    }

    fun updateNotes(value: String) {
        _formState.update { it.copy(notes = value) }
    }

    fun updateCreditBalance(value: String) {
        _formState.update { state ->
            state.copy(
                creditBalance = value,
                creditBalanceError = if (state.creditBalanceError != null && isValidCreditInput(value)) null else state.creditBalanceError
            )
        }
    }

    fun saveCustomer(onDone: () -> Unit) {
        if (_busy.value) return
        val validated = validateForm(_formState.value)
        if (validated.nameError != null || validated.phoneError != null ||
            validated.emailError != null || validated.creditBalanceError != null
        ) {
            _formState.value = validated
            return
        }
        val draft = CustomerDraft(
            name = validated.name.trim(),
            phone = validated.phone.trim(),
            email = validated.email.trim(),
            notes = validated.notes.trim(),
            creditBalance = validated.creditBalance.trim().toDoubleOrNull() ?: 0.0
        )
        val editingId = preparedFormKey?.takeIf { it != ADD_FORM_KEY }
        _busy.value = true
        viewModelScope.launch {
            val result = if (editingId == null) {
                repository.addCustomer(draft)
            } else {
                repository.updateCustomer(editingId, draft)
            }
            _busy.value = false
            result.onSuccess { customer ->
                _messages.tryEmit(if (editingId == null) "Customer added." else "Customer updated.")
                preparedFormKey = null
                _formState.value = CustomerFormState()
                loadCustomers()
                if (editingId != null) loadCustomer(customer.id, force = true)
                onDone()
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Unable to save this customer.")
            }
        }
    }

    fun deleteCustomer(customerId: String, onDone: () -> Unit = {}) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit("Customer deleted.")
                    preparedFormKey = null
                    _formState.value = CustomerFormState()
                    _detailState.value = UiState.Idle
                    _allCustomers.update { list -> list.filterNot { it.id == customerId } }
                    loadCustomers()
                    onDone()
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to delete this customer.")
                }
        }
    }

    fun adjustCredit(customerId: String, currentBalance: Double, delta: Double) {
        if (_busy.value) return
        if (currentBalance + delta < 0.0) {
            _messages.tryEmit("Credit balance cannot go below zero.")
            return
        }
        _busy.value = true
        viewModelScope.launch {
            repository.adjustCredit(customerId, delta)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit(if (delta >= 0.0) "Credit added." else "Credit reduced.")
                    loadCustomers()
                    loadCustomer(customerId, force = true)
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to update credit.")
                }
        }
    }

    fun reset() {
        preparedFormKey = null
        _listState.value = CustomerListState.Loading
        _allCustomers.value = emptyList()
        _searchQuery.value = ""
        _formState.value = CustomerFormState()
        _detailState.value = UiState.Idle
        _busy.value = false
    }

    private fun validateForm(state: CustomerFormState): CustomerFormState {
        val name = state.name.trim()
        val phone = state.phone.trim()
        val email = state.email.trim()
        val creditText = state.creditBalance.trim()
        val credit = if (creditText.isEmpty()) 0.0 else creditText.toDoubleOrNull()

        val nameError = if (name.isEmpty()) "Enter the customer's name." else null
        val phoneError = if (phone.isNotEmpty() && !Validators.isValidCustomerPhone(phone)) {
            "Enter a valid phone number, for example 0712345678."
        } else null
        val emailError = if (email.isNotEmpty() && !Validators.isValidEmail(email)) {
            "Enter a valid email address."
        } else null
        val creditError = when {
            creditText.isEmpty() -> null
            credit == null -> "Enter a valid amount."
            credit < 0.0 -> "Enter 0 or more."
            else -> null
        }
        return state.copy(
            nameError = nameError,
            phoneError = phoneError,
            emailError = emailError,
            creditBalanceError = creditError
        )
    }

    private fun isValidCreditInput(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return true
        val parsed = trimmed.toDoubleOrNull() ?: return false
        return parsed >= 0.0
    }

    private fun formatCreditInput(value: Double): String {
        if (value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
    }

    companion object {
        private const val ADD_FORM_KEY = "add"
    }
}
