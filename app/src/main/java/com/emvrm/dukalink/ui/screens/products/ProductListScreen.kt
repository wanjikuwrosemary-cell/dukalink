package com.emvrm.dukalink.ui.screens.products

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Remove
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.EmptyState
import com.emvrm.dukalink.ui.components.ErrorMessage
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.theme.DarkBackground
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.AppSettings
import com.emvrm.dukalink.util.CurrencyFormatter
import com.emvrm.dukalink.viewmodel.ProductListState
import com.emvrm.dukalink.viewmodel.ProductViewModel

@Composable
fun ProductListScreen(
    productViewModel: ProductViewModel,
    onBack: () -> Unit,
    onNavigateToAddEdit: (String?) -> Unit
) {
    val strings = LocalStrings.current
    val settings by AppSettings.settings.collectAsState()
    val threshold = settings.lowStockThreshold
    val listState by productViewModel.listState.collectAsState()
    val searchQuery by productViewModel.searchQuery.collectAsState()
    val filteredProducts by productViewModel.filteredProducts.collectAsState()
    val busy by productViewModel.busy.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(Unit) {
        productViewModel.loadProducts()
    }
    LaunchedEffect(Unit) {
        productViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    pendingDelete?.let { product ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDelete = null },
            title = { Text(strings.deleteProduct) },
            text = { Text("${product.name}: ${strings.deleteProductMessage}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        productViewModel.deleteProduct(product.id) {}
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
        title = strings.products,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToAddEdit(null) },
                containerColor = LightPurple,
                contentColor = DarkBackground
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addProduct)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { productViewModel.setSearchQuery(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                label = { Text(strings.searchProductsList) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LightPurple,
                    focusedLabelColor = LightPurple,
                    cursorColor = LightPurple,
                    focusedLeadingIconColor = LightPurple,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            when (val state = listState) {
                is ProductListState.Loading -> LoadingIndicator()
                is ProductListState.Error -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorMessage(state.message)
                    PrimaryButton(text = strings.tryAgain, onClick = { productViewModel.loadProducts() })
                }
                is ProductListState.Empty -> EmptyState(message = strings.noProductsYet)
                is ProductListState.Data -> {
                    if (filteredProducts.isEmpty()) {
                        EmptyState(message = strings.noProductsMatchList)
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
                            items(filteredProducts, key = { it.id }) { product ->
                                ProductCard(
                                    product = product,
                                    lowStockThreshold = threshold,
                                    busy = busy,
                                    onClick = { onNavigateToAddEdit(product.id) },
                                    onDelete = { pendingDelete = product },
                                    onDecrease = { productViewModel.adjustStock(product.id, -1) },
                                    onIncrease = { productViewModel.adjustStock(product.id, 1) }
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
private fun ProductCard(
    product: Product,
    lowStockThreshold: Int,
    busy: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val strings = LocalStrings.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (product.category.isNotBlank()) {
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = CurrencyFormatter.format(product.price),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${strings.stock}: ${product.stock}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (product.stock <= lowStockThreshold) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (product.stock <= 0) {
                    Badge(text = strings.outOfStockBadge)
                } else if (product.stock <= lowStockThreshold) {
                    Badge(text = strings.lowStockBadge)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${product.stock} ${strings.stockLeft}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrease, enabled = !busy && product.stock > 0) {
                        Icon(Icons.Outlined.Remove, contentDescription = "-1")
                    }
                    IconButton(onClick = onIncrease, enabled = !busy) {
                        Icon(Icons.Outlined.Add, contentDescription = "+1")
                    }
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
