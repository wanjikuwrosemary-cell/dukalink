package com.emvrm.dukalink.model

data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val lineTotal: Double = unitPrice * quantity
)
