package com.emvrm.dukalink.model

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    MPESA("M-Pesa"),
    CREDIT("Credit");

    companion object {
        fun from(value: String?): PaymentMethod =
            entries.firstOrNull { it.name == value } ?: CASH
    }
}

enum class OrderStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    UNPAID("Unpaid");

    companion object {
        fun from(value: String?): OrderStatus =
            entries.firstOrNull { it.name == value } ?: UNPAID
    }
}

data class Order(
    val id: String = "",
    val ownerId: String = "",
    val customerId: String? = null,
    val customerName: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val status: OrderStatus = OrderStatus.UNPAID,
    val note: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isPaid: Boolean
        get() = status == OrderStatus.PAID

    val itemCount: Int
        get() = items.sumOf { it.quantity }

    val displayCustomerName: String
        get() = customerName.ifBlank { "Walk-in" }

    val shortId: String
        get() = if (id.length > 6) id.takeLast(6).uppercase() else id.uppercase()
}

data class OrderDraft(
    val customerId: String? = null,
    val customerName: String = "",
    val items: List<OrderItem> = emptyList(),
    val discount: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val amountPaid: Double = 0.0,
    val note: String = ""
) {
    val subtotal: Double
        get() = items.sumOf { it.lineTotal }

    val total: Double
        get() = (subtotal - discount).coerceAtLeast(0.0)

    val balanceDue: Double
        get() = (total - amountPaid).coerceAtLeast(0.0)

    val status: OrderStatus
        get() = when {
            amountPaid >= total - 0.0001 -> OrderStatus.PAID
            amountPaid > 0.0 -> OrderStatus.PARTIAL
            else -> OrderStatus.UNPAID
        }
}

data class CartLine(
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val stockAvailable: Int = 0
) {
    val lineTotal: Double
        get() = unitPrice * quantity
}

data class CreateOrderState(
    val customerId: String? = null,
    val customerName: String = "",
    val customerSelected: Boolean = false,
    val customerQuery: String = "",
    val productQuery: String = "",
    val cart: List<CartLine> = emptyList(),
    val discount: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val amountPaid: String = "",
    val note: String = "",
    val customerError: String? = null,
    val cartError: String? = null,
    val discountError: String? = null,
    val amountPaidError: String? = null,
    val isLoading: Boolean = false
) {
    val subtotal: Double
        get() = cart.sumOf { it.lineTotal }

    val discountValue: Double
        get() = discount.trim().toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0

    val total: Double
        get() = (subtotal - discountValue).coerceAtLeast(0.0)

    val amountPaidValue: Double
        get() = amountPaid.trim().toDoubleOrNull() ?: 0.0

    val balanceDue: Double
        get() = (total - amountPaidValue).coerceAtLeast(0.0)
}
