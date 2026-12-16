package com.emvrm.dukalink.model

data class Payment(
    val id: String = "",
    val ownerId: String = "",
    val orderId: String = "",
    val customerId: String? = null,
    val amount: Double = 0.0,
    val method: PaymentMethod = PaymentMethod.CASH,
    val transactionCode: String = "",
    val note: String = "",
    val createdAt: Long = 0L
)
