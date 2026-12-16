package com.emvrm.dukalink.ui.screens.orders

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.model.OrderStatus
import com.emvrm.dukalink.model.Payment
import com.emvrm.dukalink.model.PaymentMethod
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.ErrorMessage
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.screens.customers.CustomerFieldError
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.util.UiState
import androidx.core.content.FileProvider
import com.emvrm.dukalink.viewmodel.OrderViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun OrderDetailScreen(
    orderId: String,
    orderViewModel: OrderViewModel,
    onBack: () -> Unit,
    onOpenCustomer: (String) -> Unit
) {
    val detailState by orderViewModel.detailState.collectAsState()
    val payments by orderViewModel.payments.collectAsState()
    val busy by orderViewModel.busy.collectAsState()
    val receiptBusy by orderViewModel.receiptBusy.collectAsState()
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }

    LaunchedEffect(orderId) {
        orderViewModel.loadOrderDetail(orderId)
    }
    LaunchedEffect(Unit) {
        orderViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val order = (detailState as? UiState.Success)?.data

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteDialog = false },
            title = { Text(strings.deleteOrder) },
            text = {
                Text(strings.deleteOrderMessage)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        orderViewModel.deleteOrder(orderId) { onBack() }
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

    if (showPaymentDialog && order != null) {
        RecordPaymentDialog(
            order = order,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { amountText, method, code ->
                showPaymentDialog = false
                orderViewModel.recordPayment(orderId, amountText, method, code) {}
            }
        )
    }

    if (showStatusDialog && order != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showStatusDialog = false },
            title = { Text(strings.changeStatusTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.statusNoPayment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OrderStatus.entries.forEach { status ->
                        TextButton(
                            onClick = {
                                showStatusDialog = false
                                orderViewModel.updateStatus(orderId, status)
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.statusLabel(status) + if (status == order.status) " *" else "",
                                color = if (status == order.status) MaterialTheme.colorScheme.onSurfaceVariant else LightPurple
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }, enabled = !busy) { Text(strings.cancel) }
            },
            containerColor = DarkSurface
        )
    }

    AppScreenScaffold(
        title = strings.order,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (order != null) {
                IconButton(onClick = { showStatusDialog = true }, enabled = !busy) {
                    Icon(Icons.Outlined.Flag, contentDescription = "Change status")
                }
                IconButton(onClick = { showDeleteDialog = true }, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete order",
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
                        text = strings.tryAgain,
                        onClick = { orderViewModel.loadOrderDetail(orderId, force = true) }
                    )
                }
                is UiState.Success -> OrderDetailContent(
                    order = state.data,
                    payments = payments,
                    busy = busy,
                    receiptBusy = receiptBusy,
                    onOpenCustomer = onOpenCustomer,
                    onRecordPayment = { showPaymentDialog = true },
                    onShareReceipt = {
                        orderViewModel.prepareReceipt(context.cacheDir) { file ->
                            if (!shareReceipt(context, file)) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Unable to share the receipt. Please try again.")
                                }
                            }
                        }
                    }
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun OrderDetailContent(
    order: Order,
    payments: List<Payment>,
    busy: Boolean,
    receiptBusy: Boolean,
    onOpenCustomer: (String) -> Unit,
    onRecordPayment: () -> Unit,
    onShareReceipt: () -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Order #${order.shortId}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OrderStatusChip(status = order.status)
                }
                if (order.customerId != null) {
                    Text(
                        text = order.displayCustomerName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LightPurple,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenCustomer(order.customerId) }
                    )
                } else {
                    Text(
                        text = strings.walkInCustomer,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Text(
                    text = formatOrderDate(order.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (order.note.isNotBlank()) {
                    Text(
                        text = "Note: ${order.note}",
                        style = MaterialTheme.typography.bodySmall,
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
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.items,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                order.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${item.quantity} × ${CurrencyFormatter.format(item.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CurrencyFormatter.format(item.lineTotal),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                HorizontalDivider()
                DetailAmountRow(strings.subtotal, CurrencyFormatter.format(order.subtotal))
                if (order.discount > 0.0) {
                    DetailAmountRow(strings.discount, "- ${CurrencyFormatter.format(order.discount)}")
                }
                DetailAmountRow(strings.total, CurrencyFormatter.format(order.total), bold = true)
                DetailAmountRow(strings.amountPaidLabel, CurrencyFormatter.format(order.amountPaid))
                DetailAmountRow(
                    label = strings.balanceDue,
                    value = CurrencyFormatter.format(order.balanceDue),
                    bold = order.balanceDue > 0.0,
                    error = order.balanceDue > 0.0
                )
                DetailAmountRow(strings.paymentMethod, order.paymentMethod.label)
            }
        }

        if (order.balanceDue > 0.0001 && !order.isPaid) {
            PrimaryButton(
                text = strings.recordPayment,
                onClick = onRecordPayment,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !busy,
                loading = busy
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.payments,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (payments.isEmpty()) {
                    Text(
                        text = strings.noPaymentsRecorded,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    payments.forEach { payment ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = payment.method.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = CurrencyFormatter.format(payment.amount),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = formatOrderDate(payment.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (payment.transactionCode.isNotBlank()) {
                                Text(
                                    text = "Code: ${payment.transactionCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        PrimaryButton(
            text = strings.shareReceipt,
            onClick = onShareReceipt,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = !receiptBusy && !busy,
            loading = receiptBusy
        )
    }
}

@Composable
private fun DetailAmountRow(
    label: String,
    value: String,
    bold: Boolean = false,
    error: Boolean = false
) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = color
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    order: Order,
    onDismiss: () -> Unit,
    onConfirm: (String, PaymentMethod, String) -> Unit
) {
    val defaultAmount = remember(order.id) {
        if (order.balanceDue % 1.0 == 0.0) order.balanceDue.toLong().toString()
        else String.format(Locale.US, "%.2f", order.balanceDue)
    }
    var amountText by rememberSaveable { mutableStateOf(defaultAmount) }
    var method by rememberSaveable { mutableStateOf(PaymentMethod.CASH) }
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val strings = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recordPayment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.balanceDue}: ${CurrencyFormatter.format(order.balanceDue)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { option ->
                        FilterChip(
                            selected = method == option,
                            onClick = {
                                method = option
                                error = null
                            },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LightPurple.copy(alpha = 0.22f),
                                selectedLabelColor = LightPurple
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { value ->
                        amountText = value.filter { it.isDigit() || it == '.' }
                        error = null
                    },
                    label = { Text("Amount (KSh)") },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = dialogFieldColors()
                )
                if (method == PaymentMethod.MPESA) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("M-Pesa code (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors()
                    )
                    Text(
                        text = "Leave blank to use the stub M-Pesa code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                error?.let { CustomerFieldError(it) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    when {
                        amount == null || amount <= 0.0 -> error = "Enter an amount greater than 0."
                        amount > order.balanceDue + 0.0001 -> error = "Amount is more than the balance due."
                        else -> onConfirm(amountText.trim(), method, code.trim())
                    }
                }
            ) { Text(strings.save, color = LightPurple) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
        containerColor = DarkSurface
    )
}

private fun shareReceipt(context: Context, file: File): Boolean {
    return try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Receipt")
            clipData = ClipData.newUri(context.contentResolver, "Receipt", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Receipt").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LightPurple,
    focusedLabelColor = LightPurple,
    cursorColor = LightPurple,
    errorBorderColor = MaterialTheme.colorScheme.error,
    errorLabelColor = MaterialTheme.colorScheme.error
)
