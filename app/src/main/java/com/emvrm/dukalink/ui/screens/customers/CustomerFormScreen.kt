package com.emvrm.dukalink.ui.screens.customers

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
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
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.viewmodel.CustomerViewModel

@Composable
fun CustomerFormScreen(
    customerId: String?,
    customerViewModel: CustomerViewModel,
    onBack: () -> Unit
) {
    val formState by customerViewModel.formState.collectAsState()
    val busy by customerViewModel.busy.collectAsState()
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    val isEditing = customerId != null

    LaunchedEffect(customerId) {
        customerViewModel.prepareForm(customerId)
    }
    LaunchedEffect(Unit) {
        customerViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showDeleteDialog && customerId != null) {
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

    AppScreenScaffold(
        title = if (isEditing) strings.editCustomer else strings.addCustomer,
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
                        onValueChange = { customerViewModel.updateName(it) },
                        label = strings.name,
                        leadingIcon = Icons.Outlined.Person,
                        isError = formState.nameError != null,
                        enabled = !busy,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.nameError?.let { CustomerFieldError(it) }

                    AppTextField(
                        value = formState.phone,
                        onValueChange = { customerViewModel.updatePhone(it) },
                        label = strings.phoneOptional,
                        leadingIcon = Icons.Outlined.Phone,
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                        isError = formState.phoneError != null,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.phoneError?.let { CustomerFieldError(it) }

                    AppTextField(
                        value = formState.email,
                        onValueChange = { customerViewModel.updateEmail(it) },
                        label = strings.emailOptional,
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        isError = formState.emailError != null,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formState.emailError?.let { CustomerFieldError(it) }

                    OutlinedTextField(
                        value = formState.notes,
                        onValueChange = { customerViewModel.updateNotes(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.notesOptional) },
                        enabled = !busy,
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LightPurple,
                            focusedLabelColor = LightPurple,
                            cursorColor = LightPurple,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    AppTextField(
                        value = formState.creditBalance,
                        onValueChange = { value ->
                            customerViewModel.updateCreditBalance(
                                value.filter { it.isDigit() || it == '.' }
                            )
                        },
                        label = if (isEditing) strings.creditBalance else strings.openingCreditBalance,
                        leadingIcon = Icons.Outlined.Payments,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                        onImeAction = { focusManager.clearFocus() },
                        isError = formState.creditBalanceError != null,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = strings.moneyCustomerOwes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                    formState.creditBalanceError?.let { CustomerFieldError(it) }

                    PrimaryButton(
                        text = if (isEditing) strings.saveChanges else strings.saveCustomer,
                        onClick = {
                            focusManager.clearFocus()
                            customerViewModel.saveCustomer(onDone = onBack)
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

@Composable
internal fun CustomerFieldError(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp)
    )
}
