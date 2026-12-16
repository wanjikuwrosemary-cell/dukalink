package com.emvrm.dukalink.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emvrm.dukalink.data.repository.AuthRepository
import com.emvrm.dukalink.data.repository.CustomerRepository
import com.emvrm.dukalink.data.repository.OrderRepository
import com.emvrm.dukalink.data.repository.PaymentRepository
import com.emvrm.dukalink.data.repository.ProductRepository
import com.emvrm.dukalink.data.service.MpesaService
import com.emvrm.dukalink.data.service.StubMpesaService
import com.emvrm.dukalink.model.BusinessSettings
import com.emvrm.dukalink.model.CartLine
import com.emvrm.dukalink.model.CreateOrderState
import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.model.OrderDraft
import com.emvrm.dukalink.model.OrderItem
import com.emvrm.dukalink.model.OrderStatus
import com.emvrm.dukalink.model.Payment
import com.emvrm.dukalink.model.PaymentMethod
import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.util.ReceiptPdfGenerator
import com.emvrm.dukalink.util.UiState
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

sealed interface OrderListState {
    data object Loading : OrderListState
    data object Empty : OrderListState
    data class Error(val message: String) : OrderListState
    data class Data(val orders: List<Order>) : OrderListState
}

class OrderViewModel(
    private val orderRepository: OrderRepository = OrderRepository(),
    private val paymentRepository: PaymentRepository = PaymentRepository(),
    private val customerRepository: CustomerRepository = CustomerRepository(),
    private val productRepository: ProductRepository = ProductRepository(),
    private val authRepository: AuthRepository = AuthRepository(),
    private val mpesaService: MpesaService = StubMpesaService()
) : ViewModel() {
    private val _listState = MutableStateFlow<OrderListState>(OrderListState.Loading)
    val listState: StateFlow<OrderListState> = _listState.asStateFlow()

    private val _allOrders = MutableStateFlow<List<Order>>(emptyList())
    val allOrders: StateFlow<List<Order>> = _allOrders.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredOrders: StateFlow<List<Order>> =
        combine(_allOrders, _searchQuery) { orders, query ->
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                orders
            } else {
                orders.filter { order ->
                    order.displayCustomerName.contains(trimmed, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _detailState = MutableStateFlow<UiState<Order>>(UiState.Idle)
    val detailState: StateFlow<UiState<Order>> = _detailState.asStateFlow()

    private val _payments = MutableStateFlow<List<Payment>>(emptyList())
    val payments: StateFlow<List<Payment>> = _payments.asStateFlow()

    private val _createState = MutableStateFlow(CreateOrderState())
    val createState: StateFlow<CreateOrderState> = _createState.asStateFlow()

    private val _customers = MutableStateFlow<List<Customer>>(emptyList())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _receiptBusy = MutableStateFlow(false)
    val receiptBusy: StateFlow<Boolean> = _receiptBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var createPrepared = false

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadOrders() {
        if (_listState.value !is OrderListState.Data) {
            _listState.value = OrderListState.Loading
        }
        viewModelScope.launch {
            orderRepository.getOrders()
                .onSuccess { orders ->
                    _allOrders.value = orders
                    _listState.value = if (orders.isEmpty()) {
                        OrderListState.Empty
                    } else {
                        OrderListState.Data(orders)
                    }
                }
                .onFailure { error ->
                    _listState.value = OrderListState.Error(
                        error.message ?: "Unable to load orders."
                    )
                }
        }
    }

    fun loadOrderDetail(orderId: String, force: Boolean = false) {
        val current = _detailState.value
        if (!force && current is UiState.Success && current.data.id == orderId) return
        _detailState.value = UiState.Loading
        viewModelScope.launch {
            orderRepository.getOrder(orderId)
                .onSuccess { order ->
                    _detailState.value = UiState.Success(order)
                    paymentRepository.getPaymentsForOrder(orderId)
                        .onSuccess { list -> _payments.value = list }
                        .onFailure { _payments.value = emptyList() }
                }
                .onFailure { error ->
                    _detailState.value = UiState.Error(
                        error.message ?: "Unable to load this order."
                    )
                }
        }
    }

    fun prepareCreateOrder() {
        if (createPrepared) return
        createPrepared = true
        _createState.value = CreateOrderState(isLoading = true)
        viewModelScope.launch {
            val customersResult = customerRepository.getCustomers()
            val productsResult = productRepository.getProducts()
            customersResult.onSuccess { _customers.value = it }
                .onFailure { _messages.tryEmit(it.message ?: "Unable to load customers.") }
            productsResult.onSuccess { _products.value = it }
                .onFailure { _messages.tryEmit(it.message ?: "Unable to load products.") }
            _createState.update { it.copy(isLoading = false) }
        }
    }

    fun setCustomerQuery(query: String) {
        _createState.update {
            it.copy(
                customerQuery = query,
                customerSelected = false,
                customerId = null,
                customerName = "",
                customerError = null
            )
        }
    }

    fun selectCustomer(customer: Customer) {
        _createState.update {
            it.copy(
                customerId = customer.id,
                customerName = customer.name,
                customerSelected = true,
                customerQuery = customer.name,
                customerError = null
            )
        }
    }

    fun selectWalkIn() {
        _createState.update {
            it.copy(
                customerId = null,
                customerName = "",
                customerSelected = true,
                customerQuery = "Walk-in customer",
                customerError = null
            )
        }
    }

    fun setProductQuery(query: String) {
        _createState.update { it.copy(productQuery = query) }
    }

    fun addProduct(product: Product) {
        if (product.stock <= 0) {
            _messages.tryEmit("${product.name} is out of stock.")
            return
        }
        val state = _createState.value
        val existing = state.cart.firstOrNull { it.productId == product.id }
        val newQuantity = (existing?.quantity ?: 0) + 1
        if (newQuantity > product.stock) {
            _messages.tryEmit("Only ${product.stock} left in stock for ${product.name}.")
            return
        }
        val newCart = if (existing == null) {
            state.cart + CartLine(
                productId = product.id,
                productName = product.name,
                unitPrice = product.price,
                quantity = 1,
                stockAvailable = product.stock
            )
        } else {
            state.cart.map { line ->
                if (line.productId == product.id) {
                    line.copy(quantity = newQuantity, stockAvailable = product.stock)
                } else line
            }
        }
        _createState.value = refreshAmountPaid(state.copy(cart = newCart, cartError = null))
    }

    fun incrementLine(productId: String) {
        val state = _createState.value
        val line = state.cart.firstOrNull { it.productId == productId } ?: return
        val productStock = _products.value.firstOrNull { it.id == productId }?.stock ?: line.stockAvailable
        if (line.quantity + 1 > productStock) {
            _messages.tryEmit("Only $productStock left in stock for ${line.productName}.")
            return
        }
        val newCart = state.cart.map {
            if (it.productId == productId) it.copy(quantity = it.quantity + 1, stockAvailable = productStock) else it
        }
        _createState.value = refreshAmountPaid(state.copy(cart = newCart))
    }

    fun decrementLine(productId: String) {
        val state = _createState.value
        val newCart = state.cart.map { line ->
            if (line.productId == productId) line.copy(quantity = (line.quantity - 1).coerceAtLeast(1)) else line
        }
        _createState.value = refreshAmountPaid(state.copy(cart = newCart))
    }

    fun removeLine(productId: String) {
        val state = _createState.value
        val newCart = state.cart.filterNot { it.productId == productId }
        _createState.value = refreshAmountPaid(state.copy(cart = newCart, cartError = null))
    }

    fun setDiscount(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' }
        val state = _createState.value
        _createState.value = refreshAmountPaid(
            state.copy(discount = cleaned, discountError = null)
        )
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _createState.update { state ->
            val updated = state.copy(
                paymentMethod = method,
                amountPaid = when (method) {
                    PaymentMethod.CREDIT -> "0"
                    else -> formatAmount(state.total)
                },
                amountPaidError = null
            )
            updated
        }
    }

    fun setAmountPaid(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' }
        _createState.update { it.copy(amountPaid = cleaned, amountPaidError = null) }
    }

    fun setNote(value: String) {
        _createState.update { it.copy(note = value) }
    }

    fun saveOrder(onSuccess: (String) -> Unit) {
        if (_busy.value) return
        val validated = validateCreate(_createState.value)
        if (validated.customerError != null || validated.cartError != null ||
            validated.discountError != null || validated.amountPaidError != null
        ) {
            _createState.value = validated
            return
        }
        val draft = OrderDraft(
            customerId = validated.customerId,
            customerName = validated.customerName,
            items = validated.cart.map {
                OrderItem(
                    productId = it.productId,
                    productName = it.productName,
                    unitPrice = it.unitPrice,
                    quantity = it.quantity,
                    lineTotal = it.lineTotal
                )
            },
            discount = validated.discountValue,
            paymentMethod = validated.paymentMethod,
            amountPaid = validated.amountPaidValue,
            note = validated.note.trim()
        )
        _busy.value = true
        viewModelScope.launch {
            orderRepository.createOrder(draft)
                .onSuccess { order ->
                    _busy.value = false
                    _messages.tryEmit("Order saved.")
                    createPrepared = false
                    _createState.value = CreateOrderState()
                    loadOrders()
                    loadOrderDetail(order.id, force = true)
                    onSuccess(order.id)
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to save this order.")
                }
        }
    }

    fun recordPayment(
        orderId: String,
        amountText: String,
        method: PaymentMethod,
        transactionCode: String,
        onDone: () -> Unit
    ) {
        if (_busy.value) return
        val amount = amountText.trim().toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _messages.tryEmit("Enter an amount greater than 0.")
            return
        }
        val order = (_detailState.value as? UiState.Success)?.data
        if (order != null && amount > order.balanceDue + 0.0001) {
            _messages.tryEmit("Amount is more than the balance due.")
            return
        }
        _busy.value = true
        viewModelScope.launch {
            val typedCode = transactionCode.trim()
            val code = if (method == PaymentMethod.MPESA && typedCode.isEmpty()) {
                val result = mpesaService.initiatePayment(
                    phone = "",
                    amount = amount,
                    accountReference = orderId
                )
                result.getOrElse { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to record the M-Pesa payment.")
                    return@launch
                }.transactionCode
            } else {
                typedCode
            }
            orderRepository.recordPayment(orderId, amount, method, code)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit("Payment recorded.")
                    loadOrders()
                    loadOrderDetail(orderId, force = true)
                    onDone()
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to record this payment.")
                }
        }
    }

    fun updateStatus(orderId: String, status: OrderStatus) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            orderRepository.updateOrderStatus(orderId, status)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit("Order status updated.")
                    loadOrders()
                    loadOrderDetail(orderId, force = true)
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to update the status.")
                }
        }
    }

    fun deleteOrder(orderId: String, onDone: () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            orderRepository.deleteOrder(orderId)
                .onSuccess {
                    _busy.value = false
                    _messages.tryEmit("Order deleted.")
                    _detailState.value = UiState.Idle
                    _payments.value = emptyList()
                    loadOrders()
                    onDone()
                }
                .onFailure { error ->
                    _busy.value = false
                    _messages.tryEmit(error.message ?: "Unable to delete this order.")
                }
        }
    }

    fun prepareReceipt(cacheDir: File, onReady: (File) -> Unit) {
        if (_receiptBusy.value) return
        val order = (_detailState.value as? UiState.Success)?.data
        if (order == null) {
            _messages.tryEmit("Open an order first to share its receipt.")
            return
        }
        val paymentList = _payments.value
        _receiptBusy.value = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = authRepository.getBusinessSettings()
                        .getOrNull() ?: BusinessSettings()
                    val businessName = settings.businessName.ifBlank { "DukaLink" }
                    ReceiptPdfGenerator.generate(
                        cacheDir = cacheDir,
                        order = order,
                        payments = paymentList,
                        businessName = businessName,
                        businessPhone = settings.businessPhone
                    )
                }
            }
            _receiptBusy.value = false
            result.onSuccess { file -> onReady(file) }
                .onFailure {
                    _messages.tryEmit("Unable to create the receipt. Please try again.")
                }
        }
    }

    fun reset() {
        createPrepared = false
        _listState.value = OrderListState.Loading
        _allOrders.value = emptyList()
        _searchQuery.value = ""
        _detailState.value = UiState.Idle
        _payments.value = emptyList()
        _createState.value = CreateOrderState()
        _customers.value = emptyList()
        _products.value = emptyList()
        _busy.value = false
        _receiptBusy.value = false
    }

    private fun refreshAmountPaid(state: CreateOrderState): CreateOrderState {
        if (state.paymentMethod == PaymentMethod.CREDIT) return state
        return state.copy(amountPaid = formatAmount(state.total))
    }

    private fun validateCreate(state: CreateOrderState): CreateOrderState {
        val customerError = if (!state.customerSelected) {
            "Choose a customer or Walk-in customer."
        } else null
        val cartError = if (state.cart.isEmpty()) "Add at least one product." else null

        val discountText = state.discount.trim()
        val discountValue = if (discountText.isEmpty()) 0.0 else discountText.toDoubleOrNull()
        val discountError = when {
            discountText.isEmpty() -> null
            discountValue == null -> "Enter a valid discount."
            discountValue < 0.0 -> "Enter 0 or more."
            discountValue > state.subtotal + 0.0001 -> "Discount cannot be more than the subtotal."
            else -> null
        }

        val paidText = state.amountPaid.trim()
        val paidValue = if (paidText.isEmpty()) 0.0 else paidText.toDoubleOrNull()
        val total = state.subtotal - (discountValue ?: 0.0)
        val amountPaidError = when {
            paidText.isEmpty() -> if (state.paymentMethod == PaymentMethod.CREDIT) null else "Enter the amount paid."
            paidValue == null -> "Enter a valid amount."
            paidValue < 0.0 -> "Enter 0 or more."
            paidValue > total + 0.0001 -> "Amount paid cannot be more than the total."
            customerError == null && state.customerId == null && paidValue < total - 0.0001 ->
                "Choose a customer to track credit."
            else -> null
        }
        return state.copy(
            customerError = customerError,
            cartError = cartError,
            discountError = discountError,
            amountPaidError = amountPaidError
        )
    }

    private fun formatAmount(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }
}
