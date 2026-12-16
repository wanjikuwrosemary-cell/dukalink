package com.emvrm.dukalink.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.DashboardData
import com.emvrm.dukalink.model.DaySales
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.ErrorMessage
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.viewmodel.DashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    dashboardViewModel: DashboardViewModel,
    onBack: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenProducts: () -> Unit
) {
    val state by dashboardViewModel.state.collectAsState()
    val isRefreshing by dashboardViewModel.isRefreshing.collectAsState()

    LaunchedEffect(Unit) {
        dashboardViewModel.load()
    }

    val strings = LocalStrings.current
    AppScreenScaffold(title = strings.dashboard, onBack = onBack) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { dashboardViewModel.refresh() },
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            when (val current = state) {
                is UiState.Idle, is UiState.Loading -> LoadingIndicator()
                is UiState.Error -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorMessage(current.message)
                    PrimaryButton(
                        text = strings.tryAgain,
                        onClick = { dashboardViewModel.retry() }
                    )
                }
                is UiState.Success -> DashboardContent(
                    data = current.data,
                    onOpenOrders = onOpenOrders,
                    onOpenProducts = onOpenProducts
                )
            }
        }
    }
}

@Composable
private fun DashboardContent(
    data: DashboardData,
    onOpenOrders: () -> Unit,
    onOpenProducts: () -> Unit
) {
    val strings = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SalesOverviewCard(data)
        }

        item {
            Last7DaysCard(days = data.last7Days)
        }

        if (!data.hasOrders) {
            item {
                DashboardCard {
                    Text(
                        text = strings.noOrdersYet,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.noOrdersYetMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            PendingMoneyCard(
                pendingCount = data.pendingCount,
                pendingTotal = data.pendingTotal,
                totalCredit = data.totalCredit,
                onClick = onOpenOrders
            )
        }

        item {
            TopProductsCard(data = data)
        }

        item {
            LowStockCard(data = data, onOpenProducts = onOpenProducts)
        }
    }
}

@Composable
private fun SalesOverviewCard(data: DashboardData) {
    val strings = LocalStrings.current
    DashboardCard {
        Text(
            text = strings.sales,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        AmountRow(label = strings.today, amount = data.todaySales, highlight = true)
        AmountRow(label = strings.thisWeek, amount = data.weekSales)
        AmountRow(label = strings.thisMonth, amount = data.monthSales)
        Text(
            text = strings.salesByOrderDate,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AmountRow(label: String, amount: Double, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = CurrencyFormatter.format(amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) LightPurple else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun Last7DaysCard(days: List<DaySales>) {
    var selectedIndex by rememberSaveable { mutableIntStateOf(days.lastIndex.coerceAtLeast(0)) }
    val maxAmount = days.maxOfOrNull { it.amount } ?: 0.0
    val safeIndex = selectedIndex.coerceIn(0, (days.lastIndex).coerceAtLeast(0))
    val selectedDay = days.getOrNull(safeIndex)
    val strings = LocalStrings.current

    DashboardCard {
        Text(
            text = strings.last7Days,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (days.isEmpty() || maxAmount <= 0.0) {
            Text(
                text = strings.noSales7Days,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@DashboardCard
        }
        Text(
            text = if (selectedDay != null) {
                "${strings.tapBarHint} ${selectedDay.label}: ${CurrencyFormatter.format(selectedDay.amount)}"
            } else {
                strings.tapBarHint
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            days.forEachIndexed { index, day ->
                val fraction = (day.amount / maxAmount).toFloat().coerceIn(0f, 1f)
                val selected = index == safeIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "${day.label}: ${CurrencyFormatter.format(day.amount)}"
                        }
                        .clickable { selectedIndex = index },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(112.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (day.amount > 0.0) {
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .fillMaxHeight(fraction.coerceAtLeast(0.05f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        if (selected) LightPurple else LightPurple.copy(alpha = 0.5f)
                                    )
                            )
                        }
                    }
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) LightPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingMoneyCard(
    pendingCount: Int,
    pendingTotal: Double,
    totalCredit: Double,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.pendingMoney,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = strings.viewOrders,
                    style = MaterialTheme.typography.bodySmall,
                    color = LightPurple,
                    fontWeight = FontWeight.SemiBold
                )
            }
            AmountRow(
                label = "$pendingCount ${strings.unpaid}/${strings.partial} ${strings.orders.lowercase()}",
                amount = pendingTotal,
                highlight = pendingTotal > 0.0
            )
            AmountRow(label = strings.customerCreditDebt, amount = totalCredit, highlight = totalCredit > 0.0)
        }
    }
}

@Composable
private fun TopProductsCard(data: DashboardData) {
    val strings = LocalStrings.current
    DashboardCard {
        Text(
            text = strings.topProducts,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (data.topProducts.isEmpty()) {
            Text(
                text = strings.noProductsSold,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            data.topProducts.forEachIndexed { index, product ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${index + 1}. ${product.name}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "x${product.quantity}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = LightPurple
                    )
                }
            }
        }
    }
}

@Composable
private fun LowStockCard(data: DashboardData, onOpenProducts: () -> Unit) {
    val strings = LocalStrings.current
    DashboardCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${strings.lowStock} (${data.lowStockThreshold})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenProducts) {
                Text(strings.products, color = LightPurple)
            }
        }
        if (data.lowStock.isEmpty()) {
            Text(
                text = strings.noLowStock,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            data.lowStock.forEach { product ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (product.stock <= 0) strings.outOfStock else "${product.stock} ${strings.leftInStock}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}
