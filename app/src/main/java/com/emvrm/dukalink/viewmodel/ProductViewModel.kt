package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.ProductRepository
import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.model.ProductDraft
import com.emvrm.dukalink.model.ProductFormState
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

sealed interface ProductListState {
    data object Loading : ProductListState
    data object Empty : ProductListState
    data class Error(val message: String) : ProductListState
    data class Data(val products: List<Product>) : ProductListState
}

class ProductViewModel(
    private val repository: ProductRepository = ProductRepository()
) : ViewModel() {
    private val _listState = MutableStateFlow<ProductListState>(ProductListState.Loading)
    val listState: StateFlow<ProductListState> = _listState.asStateFlow()

    private val _allProducts = MutableStateFlow<List<Product>>(emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredProducts: StateFlow<List<Product>> =
        combine(_allProducts, _searchQuery) { products, query ->
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                products
            } else {
                products.filter { product ->
                    product.name.contains(trimmed, ignoreCase = true) ||
                        product.category.contains(trimmed, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _formState = MutableStateFlow(ProductFormState())
    val formState: StateFlow<ProductFormState> = _formState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadProducts() {
        if (_listState.value !is ProductListState.Data) {
            _listState.value = ProductListState.Loading
        }
        viewModelScope.launch {
            repository.getProducts()
                .onSuccess { products ->
                    _allProducts.value = products
                    _listState.value = if (products.isEmpty()) {
                        ProductListState.Empty
                    } else {
                        ProductListState.Data(products)
                    }
                }
                .onFailure { error ->
                    _listState.value = ProductListState.Error(
                        error.message ?: "Unable to load products."
                    )
                }
        }
    }

    fun prepareForm(productId: String?) {
        if (productId == null) {
            _formState.value = ProductFormState()
            return
        }
        _formState.value = ProductFormState(isLoading = true)
        viewModelScope.launch {
            repository.getProduct(productId)
                .onSuccess { product ->
                    _formState.value = ProductFormState(
                        name = product.name,
                        category = product.category,
                        price = formatNumber(product.price),
                        costPrice = formatNumber(product.costPrice),
                        stock = product.stock.toString(),
                        isLoading = false
                    )
                }
                .onFailure { error ->
                    _formState.value = ProductFormState(isLoading = false)
                    _messages.tryEmit(error.message ?: "Unable to load this product.")
                }
        }
    }

    fun setName(value: String) {
        _formState.update { it.copy(name = value, nameError = null) }
    }

    fun setCategory(value: String) {
        _formState.update { it.copy(category = value) }
    }

    fun setPrice(value: String) {
        _formState.update {
            it.copy(price = value.filter { ch -> ch.isDigit() || ch == '.' }, priceError = null)
        }
    }

    fun setCostPrice(value: String) {
        _formState.update {
            it.copy(costPrice = value.filter { ch -> ch.isDigit() || ch == '.' }, costPriceError = null)
        }
    }

    fun setStock(value: String) {
        _formState.update {
            it.copy(stock = value.filter { ch -> ch.isDigit() }, stockError = null)
        }
    }

    fun saveProduct(productId: String?, onDone: () -> Unit) {
        if (_busy.value) return
        val state = _formState.value
        val name = state.name.trim()
        val priceText = state.price.trim()
        val costText = state.costPrice.trim()
        val stockText = state.stock.trim()
        val priceValue = priceText.toDoubleOrNull()
        val costValue = if (costText.isEmpty()) 0.0 else costText.toDoubleOrNull()
        val stockValue = stockText.toIntOrNull()

        val nameError = if (name.isEmpty()) "Enter a product name." else null
        val priceError = when {
            priceText.isEmpty() -> "Enter the selling price."
            priceValue == null -> "Enter a valid price."
            priceValue < 0.0 -> "Price cannot be negative."
            else -> null
        }
        val costPriceError = when {
            costText.isEmpty() -> null
            costValue == null -> "Enter a valid cost price."
            costValue < 0.0 -> "Cost price cannot be negative."
            else -> null
        }
        val stockError = when {
            stockText.isEmpty() -> "Enter the stock quantity."
            stockValue == null -> "Enter a whole number for stock."
            stockValue < 0 -> "Stock cannot be negative."
            else -> null
        }
        if (nameError != null || priceError != null || costPriceError != null || stockError != null) {
            _formState.update {
                it.copy(
                    nameError = nameError,
                    priceError = priceError,
                    costPriceError = costPriceError,
                    stockError = stockError
                )
            }
            return
        }

        val draft = ProductDraft(
            name = name,
            category = state.category.trim(),
            price = priceValue ?: 0.0,
            costPrice = costValue ?: 0.0,
            stock = stockValue ?: 0
        )
        _busy.value = true
        viewModelScope.launch {
            val result = if (productId == null) {
                repository.addProduct(draft)
            } else {
                repository.updateProduct(productId, draft)
            }
            result.onSuccess {
                _busy.value = false
                _messages.tryEmit("Product saved.")
                loadProducts()
                onDone()
            }.onFailure { error ->
                _busy.value = false
                _messages.tryEmit(error.message ?: "Unable to save this product.")
            }
        }
    }

    fun deleteProduct(id: String, onDone: () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            repository.deleteProduct(id)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit("Product deleted.")
                    loadProducts()
                    onDone()
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to delete this product.")
                }
        }
    }

    fun adjustStock(productId: String, delta: Int) {
        if (_busy.value) return
        val current = _allProducts.value.firstOrNull { it.id == productId }
        if (delta < 0 && current != null && current.stock + delta < 0) {
            _messages.tryEmit("Stock cannot be less than 0.")
            return
        }
        _busy.value = true
        viewModelScope.launch {
            repository.adjustStock(productId, delta)
                .onSuccess {
                    _busy.value = false
                    loadProducts()
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to adjust stock.")
                }
        }
    }

    fun reset() {
        _listState.value = ProductListState.Loading
        _allProducts.value = emptyList()
        _searchQuery.value = ""
        _formState.value = ProductFormState()
        _busy.value = false
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
    }
}
