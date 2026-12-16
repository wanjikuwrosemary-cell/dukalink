package com.emvrm.dukalink.model

data class BusinessSettings(
    val businessName: String = "",
    val businessPhone: String = "",
    val lowStockThreshold: Int = 5,
    val currencyPrefix: String = "KSh ",
    val language: String = "en"
)
