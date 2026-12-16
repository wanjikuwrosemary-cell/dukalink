package com.emvrm.dukalink.ui.screens.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.EmptyState
import com.emvrm.dukalink.ui.components.ErrorMessage
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.theme.DarkBackground
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.viewmodel.CustomerListState
import com.emvrm.dukalink.viewmodel.CustomerViewModel

@Composable
fun CustomerListScreen(
    customerViewModel: CustomerViewModel,
    onBack: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenCustomer: (String) -> Unit
) {
    val listState by customerViewModel.listState.collectAsState()
    val searchQuery by customerViewModel.searchQuery.collectAsState()
    val filteredCustomers by customerViewModel.filteredCustomers.collectAsState()
    val busy by customerViewModel.busy.collectAsState()
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<Customer?>(null) }

    LaunchedEffect(Unit) {
        customerViewModel.loadCustomers()
    }
    LaunchedEffect(Unit) {
        customerViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    pendingDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDelete = null },
            title = { Text(strings.deleteCustomer) },
            text = { Text("${customer.name}: ${strings.deleteCustomerMessage}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        customerViewModel.deleteCustomer(customer.id)
                    },
                    enabled = !busy
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }, enabled = !busy) {
                    Text(strings.cancel)
                }
            },
            containerColor = DarkSurface
        )
    }

    AppScreenScaffold(
        title = strings.customers,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddCustomer,
                containerColor = LightPurple,
                contentColor = DarkBackground
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addCustomer)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { customerViewModel.setSearchQuery(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                label = { Text(strings.searchByNameOrPhone) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LightPurple,
                    focusedLabelColor = LightPurple,
                    cursorColor = LightPurple,
                    focusedLeadingIconColor = LightPurple,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            when (val state = listState) {
                is CustomerListState.Loading -> LoadingIndicator()
                is CustomerListState.Error -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorMessage(state.message)
                    PrimaryButton(text = strings.tryAgain, onClick = { customerViewModel.loadCustomers() })
                }
                is CustomerListState.Empty -> EmptyState(
                    message = strings.noCustomersYet
                )
                is CustomerListState.Data -> {
                    if (filteredCustomers.isEmpty()) {
                        EmptyState(message = strings.noCustomersMatch)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredCustomers, key = { it.id }) { customer ->
                                CustomerCard(
                                    customer = customer,
                                    onClick = { onOpenCustomer(customer.id) },
                                    onDelete = { pendingDelete = customer }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerCard(
    customer: Customer,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (customer.phone.isNotBlank()) {
                    Text(
                        text = customer.phone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (customer.owesMoney) {
                    Text(
                        text = "${strings.owes} ${CurrencyFormatter.format(customer.creditBalance)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete ${customer.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
