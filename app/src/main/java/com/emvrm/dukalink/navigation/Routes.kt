package com.emvrm.dukalink.navigation

sealed class Routes(val route: String) {
    object Splash : Routes("splash")
    object Login : Routes("login")
    object Register : Routes("register")
    object Home : Routes("home")
    object ProductList : Routes("product_list")
    object AddEditProduct : Routes("add_edit_product?productId={productId}") {
        fun createRoute(productId: String? = null): String {
            return if (productId != null) "add_edit_product?productId=$productId" else "add_edit_product"
        }
    }
    object OrderList : Routes("order_list")
    object NewOrder : Routes("new_order")
    object OrderDetail : Routes("order_detail/{orderId}") {
        fun createRoute(orderId: String): String = "order_detail/$orderId"
    }
    object Dashboard : Routes("dashboard")
    object Settings : Routes("settings")
    object CustomerList : Routes("customer_list")
    object CustomerForm : Routes("customer_form?customerId={customerId}") {
        fun createRoute(customerId: String? = null): String {
            return if (customerId != null) "customer_form?customerId=$customerId" else "customer_form"
        }
    }
    object CustomerDetail : Routes("customer_detail/{customerId}") {
        fun createRoute(customerId: String): String = "customer_detail/$customerId"
    }
}
