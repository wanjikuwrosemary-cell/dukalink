package com.emvrm.dukalink.ui.screens.customers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.ErrorMessage
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.ui.screens.orders.OrderStatusChip
import com.emvrm.dukalink.ui.screens.orders.formatOrderDate
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.viewmodel.CustomerViewModel
import com.emvrm.dukalink.viewmodel.OrderViewModel

@Composable
fun CustomerDetailScreen(
    customerId: String,
    customerViewModel: CustomerViewModel,
    orderViewModel: OrderViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenOrder: (String) -> Unit
) {
    val detailState by customerViewModel.detailState.collectAsState()
    val allOrders by orderViewModel.allOrders.collectAsState()
    val busy by customerViewModel.busy.collectAsState()
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var creditAction by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(customerId) {
        customerViewModel.loadCustomer(customerId)
    }
    LaunchedEffect(Unit) {
        orderViewModel.loadOrders()
    }
    LaunchedEffect(Unit) {
        customerViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteDialog = false },
            title = { Text(strings.deleteCustomer) },
            text = { Text(strings.deleteCustomerMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        customerViewModel.deleteCustomer(customerId) { onBack() }
                    },
                    enabled = !busy
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, enabled = !busy) {
                    Text(strings.cancel)
                }
            },
            containerColor = DarkSurface
        )
    }

    val customer = (detailState as? UiState.Success)?.data
    creditAction?.let { action ->
        if (customer != null) {
            CreditAmountDialog(
                isAdd = action == "add",
                customerName = customer.name,
                onDismiss = { creditAction = null },
                onConfirm = { amount ->
                    creditAction = null
                    val delta = if (action == "add") amount else -amount
                    customerViewModel.adjustCredit(customer.id, customer.creditBalance, delta)
                }
            )
        }
    }

    AppScreenScaffold(
        title = strings.customer,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (customer != null) {
                IconButton(
                    onClick = { onEdit(customerId) },
                    enabled = !busy
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = strings.editCustomer
                    )
                }
                IconButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !busy
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (val state = detailState) {
                is UiState.Loading -> LoadingIndicator()
                is UiState.Error -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorMessage(state.message)
                    PrimaryButton(
                        text = "Try again",
                        onClick = { customerViewModel.loadCustomer(customerId, force = true) }
                    )
                }
                is UiState.Success -> CustomerDetailContent(
                    customer = state.data,
                    orders = allOrders.filter { it.customerId == customerId }
                        .sortedByDescending { it.createdAt },
                    onOpenOrder = onOpenOrder,
                    busy = busy,
                    onCall = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${state.data.phone.trim()}"))
                            )
                        } catch (_: ActivityNotFoundException) {
                            // ACTION_DIAL needs no permission; nothing to do if no dialer exists.
                        }
                    },
                    onAddCredit = { creditAction = "add" },
                    onReduceCredit = { creditAction = "reduce" }
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun CustomerDetailContent(
    customer: Customer,
    orders: List<Order>,
    onOpenOrder: (String) -> Unit,
    busy: Boolean,
    onCall: () -> Unit,
    onAddCredit: () -> Unit,
    onReduceCredit: () -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = customer.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        if (customer.phone.isNotBlank()) {
            DetailRow(
                icon = Icons.Outlined.Call,
                text = customer.phone,
                trailing = {
                    IconButton(onClick = onCall) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Call ${customer.name}",
                            tint = LightPurple
                        )
                    }
                }
            )
        }

        if (customer.email.isNotBlank()) {
            DetailRow(icon = Icons.Outlined.Email, text = customer.email)
        }

        if (customer.notes.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.notesOptional,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = customer.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.creditBalance,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyFormatter.format(customer.creditBalance),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (customer.owesMoney) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (customer.owesMoney) "This customer owes you." else "No outstanding balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onAddCredit,
                        modifier = Modifier.weight(1f),
                        enabled = !busy
                    ) { Text(strings.addCredit) }
                    OutlinedButton(
                        onClick = onReduceCredit,
                        modifier = Modifier.weight(1f),
                        enabled = !busy && customer.owesMoney
                    ) { Text(strings.reduceCredit) }
                }
            }
        }

        val totalSpent = orders.sumOf { it.amountPaid }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.orders,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = orders.size.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.orders,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = CurrencyFormatter.format(totalSpent),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.totalSpent,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (orders.isEmpty()) {
                    Text(
                        text = strings.noOrdersYetCustomer,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    orders.take(5).forEach { order ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenOrder(order.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Order #${order.shortId} · ${CurrencyFormatter.format(order.total)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = formatOrderDate(order.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OrderStatusChip(status = order.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    text: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LightPurple,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
private fun CreditAmountDialog(
    isAdd: Boolean,
    customerName: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAdd) "Add credit" else "Reduce credit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isAdd) {
                        "How much does $customerName owe you now?"
                    } else {
                        "How much did $customerName pay?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { value ->
                        amountText = value.filter { it.isDigit() || it == '.' }
                        error = null
                    },
                    label = { Text(LocalStrings.current.amountPaid) },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LightPurple,
                        focusedLabelColor = LightPurple,
                        cursorColor = LightPurple,
                        errorBorderColor = MaterialTheme.colorScheme.error,
                        errorLabelColor = MaterialTheme.colorScheme.error
                    )
                )
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        error = "Enter an amount greater than 0."
                    } else {
                        onConfirm(amount)
                    }
                }
            ) { Text(if (isAdd) "Add" else "Reduce", color = LightPurple) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalStrings.current.cancel) }
        },
        containerColor = DarkSurface
    )
}
