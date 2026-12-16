package com.emvrm.dukalink.ui.screens.orders

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.PaymentMethod
import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.AppTextField
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.screens.customers.CustomerFieldError
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.viewmodel.OrderViewModel

@Composable
fun CreateOrderScreen(
    orderViewModel: OrderViewModel,
    onBack: () -> Unit,
    onOrderCreated: (String) -> Unit
) {
    val state by orderViewModel.createState.collectAsState()
    val customers by orderViewModel.customers.collectAsState()
    val products by orderViewModel.products.collectAsState()
    val busy by orderViewModel.busy.collectAsState()
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        orderViewModel.prepareCreateOrder()
    }
    LaunchedEffect(Unit) {
        orderViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    AppScreenScaffold(
        title = strings.newOrder,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (state.isLoading) {
            LoadingIndicator()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionCard(title = strings.customer) {
                        OutlinedTextField(
                            value = state.customerQuery,
                            onValueChange = { orderViewModel.setCustomerQuery(it) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(strings.searchCustomer) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors()
                        )
                        val query = state.customerQuery.trim()
                        val matchingCustomers = if (state.customerSelected && state.customerId != null) {
                            customers.filter { it.id == state.customerId }
                        } else if (query.isEmpty() || query.equals("Walk-in customer", ignoreCase = true)) {
                            customers
                        } else {
                            customers.filter {
                                it.name.contains(query, ignoreCase = true) ||
                                    it.phone.contains(query, ignoreCase = true)
                            }
                        }
                        SelectableRow(
                            title = strings.walkInCustomer,
                            subtitle = strings.noCustomerAccount,
                            selected = state.customerSelected && state.customerId == null,
                            onClick = { orderViewModel.selectWalkIn() },
                            enabled = !busy
                        )
                        matchingCustomers.take(8).forEach { customer ->
                            SelectableRow(
                                title = customer.name,
                                subtitle = customer.phone.ifBlank { "No phone" },
                                selected = state.customerSelected && state.customerId == customer.id,
                                onClick = { orderViewModel.selectCustomer(customer) },
                                enabled = !busy
                            )
                        }
                        state.customerError?.let { CustomerFieldError(it) }
                    }

                    SectionCard(title = strings.addProducts) {
                        OutlinedTextField(
                            value = state.productQuery,
                            onValueChange = { orderViewModel.setProductQuery(it) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(strings.searchProducts) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors()
                        )
                        val productQuery = state.productQuery.trim()
                        val matchingProducts: List<Product> = if (productQuery.isEmpty()) {
                            products
                        } else {
                            products.filter { it.name.contains(productQuery, ignoreCase = true) }
                        }
                        if (products.isEmpty()) {
                            Text(
                                text = strings.noProductsFound,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (matchingProducts.isEmpty()) {
                            Text(
                                text = strings.noProductsMatch,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            matchingProducts.take(8).forEach { product ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "${strings.stock}: ${product.stock} · ${CurrencyFormatter.format(product.price)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (product.stock <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { orderViewModel.addProduct(product) },
                                        enabled = !busy && product.stock > 0
                                    ) { Text(strings.add) }
                                }
                            }
                        }
                    }

                    SectionCard(title = strings.cart) {
                        if (state.cart.isEmpty()) {
                            Text(
                                text = strings.noProductsAdded,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.cart.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.productName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "${CurrencyFormatter.format(line.unitPrice)} each · ${CurrencyFormatter.format(line.lineTotal)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { orderViewModel.decrementLine(line.productId) },
                                        enabled = !busy
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease ${line.productName}")
                                    }
                                    Text(
                                        text = line.quantity.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    IconButton(
                                        onClick = { orderViewModel.incrementLine(line.productId) },
                                        enabled = !busy
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase ${line.productName}")
                                    }
                                    IconButton(
                                        onClick = { orderViewModel.removeLine(line.productId) },
                                        enabled = !busy
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Remove ${line.productName}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        state.cartError?.let { CustomerFieldError(it) }
                    }

                    SectionCard(title = strings.totals) {
                        SummaryRow(label = strings.subtotal, value = CurrencyFormatter.format(state.subtotal))
                        AppTextField(
                            value = state.discount,
                            onValueChange = { orderViewModel.setDiscount(it) },
                            label = strings.discountOptional,
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                            isError = state.discountError != null,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.discountError?.let { CustomerFieldError(it) }
                        SummaryRow(
                            label = strings.total,
                            value = CurrencyFormatter.format(state.total),
                            bold = true
                        )
                    }

                    SectionCard(title = strings.payment) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaymentMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = state.paymentMethod == method,
                                    onClick = { orderViewModel.setPaymentMethod(method) },
                                    label = { Text(method.label) },
                                    enabled = !busy,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = LightPurple.copy(alpha = 0.22f),
                                        selectedLabelColor = LightPurple
                                    )
                                )
                            }
                        }
                        AppTextField(
                            value = state.amountPaid,
                            onValueChange = { orderViewModel.setAmountPaid(it) },
                            label = strings.amountPaid,
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                            onImeAction = { focusManager.clearFocus() },
                            isError = state.amountPaidError != null,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.amountPaidError?.let { CustomerFieldError(it) }
                        SummaryRow(
                            label = strings.balanceDue,
                            value = CurrencyFormatter.format(state.balanceDue),
                            bold = state.balanceDue > 0.0,
                            error = state.balanceDue > 0.0
                        )
                        OutlinedTextField(
                            value = state.note,
                            onValueChange = { orderViewModel.setNote(it) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(strings.noteOptional) },
                            enabled = !busy,
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors()
                        )
                    }

                    PrimaryButton(
                        text = "${strings.save} ${strings.order.lowercase()}",
                        onClick = {
                            focusManager.clearFocus()
                            orderViewModel.saveOrder(onSuccess = onOrderCreated)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = !busy,
                        loading = busy
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            content()
        }
    }
}

@Composable
private fun SelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean
) {
    val background = if (selected) LightPurple.copy(alpha = 0.18f) else MaterialTheme.colorScheme.background.copy(alpha = 0.35f)
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) LightPurple else MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    error: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LightPurple,
    focusedLabelColor = LightPurple,
    cursorColor = LightPurple,
    errorBorderColor = MaterialTheme.colorScheme.error,
    errorLabelColor = MaterialTheme.colorScheme.error,
    focusedLeadingIconColor = LightPurple,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
)
