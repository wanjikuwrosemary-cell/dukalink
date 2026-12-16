package com.emvrm.dukalink.model

data class Product(
    val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val category: String = "",
    val price: Double = 0.0,
    val costPrice: Double = 0.0,
    val stock: Int = 0,
    val lowStockThreshold: Int = 5,
    val imageUrl: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class ProductDraft(
    val name: String = "",
    val category: String = "",
    val price: Double = 0.0,
    val costPrice: Double = 0.0,
    val stock: Int = 0
)

data class ProductFormState(
    val name: String = "",
    val category: String = "",
    val price: String = "",
    val costPrice: String = "",
    val stock: String = "0",
    val nameError: String? = null,
    val priceError: String? = null,
    val costPriceError: String? = null,
    val stockError: String? = null,
    val isLoading: Boolean = false
)
