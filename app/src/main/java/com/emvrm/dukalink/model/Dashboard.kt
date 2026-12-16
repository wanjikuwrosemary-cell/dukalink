package com.emvrm.dukalink.model

data class DaySales(
    val dayStart: Long,
    val label: String,
    val amount: Double
)

data class TopProduct(
    val name: String,
    val quantity: Int
)

data class LowStockProduct(
    val id: String,
    val name: String,
    val stock: Int
)

data class DashboardData(
    val todaySales: Double = 0.0,
    val weekSales: Double = 0.0,
    val monthSales: Double = 0.0,
    val last7Days: List<DaySales> = emptyList(),
    val topProducts: List<TopProduct> = emptyList(),
    val lowStock: List<LowStockProduct> = emptyList(),
    val pendingCount: Int = 0,
    val pendingTotal: Double = 0.0,
    val totalCredit: Double = 0.0,
    val hasOrders: Boolean = false,
    val lowStockThreshold: Int = 5
)
