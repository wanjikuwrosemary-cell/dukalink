package com.emvrm.dukalink.model

data class Customer(
    val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
    val creditBalance: Double = 0.0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val owesMoney: Boolean
        get() = creditBalance > 0.0
}

data class CustomerDraft(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
    val creditBalance: Double = 0.0
)

data class CustomerFormState(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
    val creditBalance: String = "",
    val nameError: String? = null,
    val phoneError: String? = null,
    val emailError: String? = null,
    val creditBalanceError: String? = null,
    val isLoading: Boolean = false
)
