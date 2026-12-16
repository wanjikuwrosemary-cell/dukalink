package com.emvrm.dukalink.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.R
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.AppSettings
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.viewmodel.AuthViewModel

@Composable
fun HomeScreen(
    authViewModel: AuthViewModel,
    onNavigateToProducts: () -> Unit,
    onNavigateToCustomers: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLoggedOut: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val strings = LocalStrings.current
    val settings by AppSettings.settings.collectAsState()
    val authBusinessName by authViewModel.businessName.collectAsState()
    val businessName = settings.businessName.ifBlank { authBusinessName }
    val logoutState by authViewModel.logoutState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutConfirmation by remember { mutableStateOf(false) }
    val isLoggingOut = logoutState is UiState.Loading

    LaunchedEffect(logoutState) {
        when (val state = logoutState) {
            is UiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                authViewModel.resetLogoutState()
            }
            is UiState.Success -> {
                authViewModel.resetLogoutState()
                onLoggedOut()
                onNavigateToLogin()
            }
            else -> Unit
        }
    }

    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!isLoggingOut) showLogoutConfirmation = false },
            title = { Text("${strings.logout}?") },
            text = { Text("${strings.logout}: ${businessName.ifBlank { "your business" }}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirmation = false
                        authViewModel.logout()
                    },
                    enabled = !isLoggingOut
                ) { Text(strings.logout, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmation = false }, enabled = !isLoggingOut) {
                    Text(strings.cancel)
                }
            },
            containerColor = DarkSurface
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { insets ->
        Surface(
            modifier = Modifier.fillMaxSize().padding(insets),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Image(
                        painter = painterResource(R.drawable.dukalink_logo_transparent),
                        contentDescription = "DukaLink",
                        modifier = Modifier.fillMaxWidth(0.58f).height(44.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = strings.settings,
                                tint = LightPurple
                            )
                        }
                        TextButton(
                            onClick = { showLogoutConfirmation = true },
                            enabled = !isLoggingOut
                        ) {
                            Icon(Icons.Outlined.Logout, contentDescription = null, tint = LightPurple)
                            Text("  ${strings.logout}", color = LightPurple)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.welcome, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = businessName.ifBlank { "your business" },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(strings.whatManageToday, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                HomeFeatureCard(
                    icon = Icons.Outlined.Inventory2,
                    title = strings.products,
                    subtitle = strings.productsSubtitle,
                    onClick = onNavigateToProducts
                )
                HomeFeatureCard(
                    icon = Icons.Outlined.People,
                    title = strings.customers,
                    subtitle = strings.customersSubtitle,
                    onClick = onNavigateToCustomers
                )
                HomeFeatureCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = strings.orders,
                    subtitle = strings.ordersSubtitle,
                    onClick = onNavigateToOrders
                )
                HomeFeatureCard(
                    icon = Icons.Outlined.Dashboard,
                    title = strings.dashboard,
                    subtitle = strings.dashboardSubtitle,
                    onClick = onNavigateToDashboard
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HomeFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(118.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp),
                color = LightPurple.copy(alpha = 0.16f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = LightPurple,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
