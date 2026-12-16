package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.DashboardData
import com.emvrm.dukalink.model.DaySales
import com.emvrm.dukalink.model.LowStockProduct
import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.model.OrderStatus
import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.model.TopProduct
import com.emvrm.dukalink.util.AppSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DashboardRepository(
    private val orderRepository: OrderRepository = OrderRepository(),
    private val productRepository: ProductRepository = ProductRepository(),
    private val customerRepository: CustomerRepository = CustomerRepository()
) {
    suspend fun getDashboardData(): Result<DashboardData> {
        return try {
            coroutineScope {
                val ordersDeferred = async { orderRepository.getOrders() }
                val productsDeferred = async { productRepository.getProducts() }
                val customersDeferred = async { customerRepository.getCustomers() }

                val orders = ordersDeferred.await().getOrThrow()
                val products = productsDeferred.await().getOrThrow()
                val customers = customersDeferred.await().getOrThrow()

                Result.success(buildDashboard(orders, products, customers, System.currentTimeMillis()))
            }
        } catch (error: Exception) {
            Result.failure(IllegalStateException(error.message ?: "Unable to load the dashboard.", error))
        }
    }

    private fun buildDashboard(
        orders: List<Order>,
        products: List<Product>,
        customers: List<Customer>,
        nowMillis: Long
    ): DashboardData {
        val todayStart = startOfDay(nowMillis)
        val tomorrowStart = addDays(todayStart, 1)
        val weekStart = addDays(todayStart, -daysSinceMonday(todayStart))
        val monthStart = startOfMonth(nowMillis)

        val todaySales = sumSales(orders, todayStart, tomorrowStart)
        val weekSales = sumSales(orders, weekStart, tomorrowStart)
        val monthSales = sumSales(orders, monthStart, tomorrowStart)

        val labelFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val last7Days = (6 downTo 0).map { daysAgo ->
            val dayStart = addDays(todayStart, -daysAgo)
            val dayEnd = addDays(dayStart, 1)
            DaySales(
                dayStart = dayStart,
                label = labelFormat.format(dayStart),
                amount = sumSales(orders, dayStart, dayEnd)
            )
        }

        val topProducts = orders
            .flatMap { it.items }
            .filter { it.quantity > 0 }
            .groupBy { item -> item.productId.ifBlank { item.productName } }
            .map { (_, items) ->
                TopProduct(
                    name = items.first().productName.ifBlank { "Unnamed product" },
                    quantity = items.sumOf { it.quantity }
                )
            }
            .sortedByDescending { it.quantity }
            .take(5)

        val threshold = AppSettings.current.lowStockThreshold
        val lowStock = products
            .filter { it.stock <= threshold }
            .sortedWith(compareBy({ it.stock }, { it.name.lowercase() }))
            .map { LowStockProduct(id = it.id, name = it.name.ifBlank { "Unnamed product" }, stock = it.stock) }

        val pendingOrders = orders.filter {
            it.status == OrderStatus.UNPAID || it.status == OrderStatus.PARTIAL
        }

        return DashboardData(
            todaySales = todaySales,
            weekSales = weekSales,
            monthSales = monthSales,
            last7Days = last7Days,
            topProducts = topProducts,
            lowStock = lowStock,
            pendingCount = pendingOrders.size,
            pendingTotal = pendingOrders.sumOf { it.balanceDue },
            totalCredit = customers.sumOf { it.creditBalance },
            hasOrders = orders.isNotEmpty(),
            lowStockThreshold = threshold
        )
    }

    private fun sumSales(orders: List<Order>, startInclusive: Long, endExclusive: Long): Double =
        orders
            .filter { it.createdAt >= startInclusive && it.createdAt < endExclusive }
            .sumOf { it.total }

    private fun startOfDay(millis: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    private fun startOfMonth(millis: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    private fun addDays(millis: Long, days: Int): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = millis
            add(Calendar.DAY_OF_YEAR, days)
        }
        return calendar.timeInMillis
    }

    private fun daysSinceMonday(millis: Long): Int {
        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
        // Calendar.DAY_OF_WEEK: Sunday = 1, Monday = 2 ... Saturday = 7.
        return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

}
