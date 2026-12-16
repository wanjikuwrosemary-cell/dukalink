package com.emvrm.dukalink.ui.screens.products

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.AppTextField
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.screens.customers.CustomerFieldError
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.viewmodel.ProductViewModel

@Composable
fun AddEditProductScreen(
    productId: String?,
    productViewModel: ProductViewModel,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val formState by productViewModel.formState.collectAsState()
    val busy by productViewModel.busy.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    val isEditing = productId != null

    LaunchedEffect(productId) {
        productViewModel.prepareForm(productId)
    }
    LaunchedEffect(Unit) {
        productViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showDeleteDialog && productId != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteDialog = false },
            title = { Text(strings.deleteProduct) },
            text = { Text(strings.deleteProductMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        productViewModel.deleteProduct(productId) { onBack() }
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

    AppScreenScaffold(
        title = if (isEditing) strings.editProduct else strings.addProduct,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (isEditing) {
                IconButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !busy && !formState.isLoading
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
        if (formState.isLoading) {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTextField(
                        value = formState.name,
                        onValueChange = { productViewModel.setName(it) },
                        label = strings.productName,
                        leadingIcon = Icons.Outlined.Store,
                        isError = formState.nameError != null,
                        enabled = !busy,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.nameError?.let { CustomerFieldError(it) }

                    AppTextField(
                        value = formState.category,
                        onValueChange = { productViewModel.setCategory(it) },
                        label = strings.category,
                        leadingIcon = Icons.Outlined.Category,
                        enabled = !busy,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth()
                    )

                    AppTextField(
                        value = formState.price,
                        onValueChange = { productViewModel.setPrice(it) },
                        label = strings.sellingPrice,
                        leadingIcon = Icons.Outlined.AttachMoney,
                        keyboardType = KeyboardType.Decimal,
                        isError = formState.priceError != null,
                        enabled = !busy,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.priceError?.let { CustomerFieldError(it) }

                    AppTextField(
                        value = formState.costPrice,
                        onValueChange = { productViewModel.setCostPrice(it) },
                        label = strings.costPriceLabel,
                        leadingIcon = Icons.Outlined.ShoppingCart,
                        keyboardType = KeyboardType.Decimal,
                        isError = formState.costPriceError != null,
                        enabled = !busy,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.costPriceError?.let { CustomerFieldError(it) }

                    AppTextField(
                        value = formState.stock,
                        onValueChange = { productViewModel.setStock(it) },
                        label = strings.stockQuantity,
                        leadingIcon = Icons.Outlined.Inventory2,
                        keyboardType = KeyboardType.Number,
                        isError = formState.stockError != null,
                        enabled = !busy,
                        imeAction = ImeAction.Done,
                        onImeAction = { focusManager.clearFocus() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.stockError?.let { CustomerFieldError(it) }

                    PrimaryButton(
                        text = strings.saveProduct,
                        onClick = {
                            focusManager.clearFocus()
                            productViewModel.saveProduct(productId, onDone = onBack)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 8.dp),
                        enabled = !busy,
                        loading = busy
                    )
                }
            }
        }
    }
}
