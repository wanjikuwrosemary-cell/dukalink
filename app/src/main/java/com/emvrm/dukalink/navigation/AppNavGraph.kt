package com.emvrm.dukalink.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.emvrm.dukalink.ui.screens.auth.LoginScreen
import com.emvrm.dukalink.ui.screens.auth.RegisterScreen
import com.emvrm.dukalink.ui.screens.customers.CustomerDetailScreen
import com.emvrm.dukalink.ui.screens.customers.CustomerFormScreen
import com.emvrm.dukalink.ui.screens.customers.CustomerListScreen
import com.emvrm.dukalink.ui.screens.dashboard.DashboardScreen
import com.emvrm.dukalink.ui.screens.home.HomeScreen
import com.emvrm.dukalink.ui.screens.orders.CreateOrderScreen
import com.emvrm.dukalink.ui.screens.orders.OrderDetailScreen
import com.emvrm.dukalink.ui.screens.orders.OrderListScreen
import com.emvrm.dukalink.ui.screens.products.AddEditProductScreen
import com.emvrm.dukalink.ui.screens.products.ProductListScreen
import com.emvrm.dukalink.ui.screens.settings.SettingsScreen
import com.emvrm.dukalink.ui.screens.splash.SplashScreen
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.stringsFor
import com.emvrm.dukalink.util.AppSettings
import com.emvrm.dukalink.viewmodel.AuthViewModel
import com.emvrm.dukalink.viewmodel.CustomerViewModel
import com.emvrm.dukalink.viewmodel.DashboardViewModel
import com.emvrm.dukalink.viewmodel.OrderViewModel
import com.emvrm.dukalink.viewmodel.ProductViewModel
import com.emvrm.dukalink.viewmodel.SettingsViewModel

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val customerViewModel: CustomerViewModel = viewModel()
    val orderViewModel: OrderViewModel = viewModel()
    val dashboardViewModel: DashboardViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val productViewModel: ProductViewModel = viewModel()
    val settings by AppSettings.settings.collectAsState()
    val strings = stringsFor(settings.language)
    val resetSession = {
        customerViewModel.reset()
        orderViewModel.reset()
        dashboardViewModel.reset()
        settingsViewModel.reset()
        productViewModel.reset()
    }
    CompositionLocalProvider(LocalStrings provides strings) {
    NavHost(navController = navController, startDestination = Routes.Splash.route) {
        composable(Routes.Splash.route) {
            SplashScreen(
                onNavigate = {
                    val destination = if (authViewModel.isLoggedIn()) Routes.Home.route else Routes.Login.route
                    navController.navigate(destination) {
                        popUpTo(Routes.Splash.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Routes.Login.route) {
            LoginScreen(
                authViewModel = authViewModel,
                onNavigateToHome = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Routes.Register.route)
                }
            )
        }
        composable(Routes.Register.route) {
            RegisterScreen(
                authViewModel = authViewModel,
                onNavigateToHome = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToLogin = { navController.popBackStack() }
            )
        }
        composable(Routes.Home.route) {
            HomeScreen(
                authViewModel = authViewModel,
                onNavigateToProducts = { navController.navigate(Routes.ProductList.route) },
                onNavigateToCustomers = { navController.navigate(Routes.CustomerList.route) },
                onNavigateToOrders = { navController.navigate(Routes.OrderList.route) },
                onNavigateToDashboard = { navController.navigate(Routes.Dashboard.route) },
                onNavigateToSettings = { navController.navigate(Routes.Settings.route) },
                onLoggedOut = {
                    resetSession()
                },
                onNavigateToLogin = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(Routes.Home.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Routes.ProductList.route) {
            ProductListScreen(
                productViewModel = productViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToAddEdit = { productId ->
                    navController.navigate(Routes.AddEditProduct.createRoute(productId))
                }
            )
        }
        composable(
            route = Routes.AddEditProduct.route,
            arguments = listOf(navArgument("productId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId")
            AddEditProductScreen(
                productId = productId,
                productViewModel = productViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.OrderList.route) {
            OrderListScreen(
                orderViewModel = orderViewModel,
                onBack = { navController.popBackStack() },
                onCreateOrder = { navController.navigate(Routes.NewOrder.route) },
                onOpenOrder = { orderId ->
                    navController.navigate(Routes.OrderDetail.createRoute(orderId))
                }
            )
        }
        composable(Routes.NewOrder.route) {
            CreateOrderScreen(
                orderViewModel = orderViewModel,
                onBack = { navController.popBackStack() },
                onOrderCreated = { orderId ->
                    navController.navigate(Routes.OrderDetail.createRoute(orderId)) {
                        popUpTo(Routes.OrderList.route)
                    }
                }
            )
        }
        composable(
            route = Routes.OrderDetail.route,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId").orEmpty()
            OrderDetailScreen(
                orderId = orderId,
                orderViewModel = orderViewModel,
                onBack = { navController.popBackStack() },
                onOpenCustomer = { customerId ->
                    navController.navigate(Routes.CustomerDetail.createRoute(customerId))
                }
            )
        }
        composable(Routes.Dashboard.route) {
            DashboardScreen(
                dashboardViewModel = dashboardViewModel,
                onBack = { navController.popBackStack() },
                onOpenOrders = { navController.navigate(Routes.OrderList.route) },
                onOpenProducts = { navController.navigate(Routes.ProductList.route) }
            )
        }
        composable(Routes.Settings.route) {
            SettingsScreen(
                settingsViewModel = settingsViewModel,
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    resetSession()
                },
                onNavigateToLogin = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(Routes.Home.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Routes.CustomerList.route) {
            CustomerListScreen(
                customerViewModel = customerViewModel,
                onBack = { navController.popBackStack() },
                onAddCustomer = {
                    navController.navigate(Routes.CustomerForm.createRoute(null))
                },
                onOpenCustomer = { customerId ->
                    navController.navigate(Routes.CustomerDetail.createRoute(customerId))
                }
            )
        }
        composable(
            route = Routes.CustomerForm.route,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId")
            CustomerFormScreen(
                customerId = customerId,
                customerViewModel = customerViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.CustomerDetail.route,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId").orEmpty()
            CustomerDetailScreen(
                customerId = customerId,
                customerViewModel = customerViewModel,
                orderViewModel = orderViewModel,
                onBack = { navController.popBackStack() },
                onEdit = { id ->
                    navController.navigate(Routes.CustomerForm.createRoute(id))
                },
                onOpenOrder = { orderId ->
                    navController.navigate(Routes.OrderDetail.createRoute(orderId))
                }
            )
        }
    }
    }
}
