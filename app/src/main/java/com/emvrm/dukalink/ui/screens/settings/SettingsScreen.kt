package com.emvrm.dukalink.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.components.AppScreenScaffold
import com.emvrm.dukalink.ui.components.AppTextField
import com.emvrm.dukalink.ui.components.LoadingIndicator
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.screens.customers.CustomerFieldError
import com.emvrm.dukalink.ui.theme.DarkSurface
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.viewmodel.AuthViewModel
import com.emvrm.dukalink.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val strings = LocalStrings.current
    val state by settingsViewModel.state.collectAsState()
    val logoutState by authViewModel.logoutState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutDialog by remember { mutableStateOf(false) }
    val isLoggingOut = logoutState is UiState.Loading

    LaunchedEffect(Unit) {
        settingsViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(logoutState) {
        when (val current = logoutState) {
            is UiState.Error -> {
                snackbarHostState.showSnackbar(current.message)
                authViewModel.resetLogoutState()
            }
            is UiState.Success -> {
                authViewModel.resetLogoutState()
                settingsViewModel.reset()
                onLoggedOut()
                onNavigateToLogin()
            }
            else -> Unit
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { if (!isLoggingOut) showLogoutDialog = false },
            title = { Text("${strings.logout}?") },
            text = { Text(strings.logout) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        authViewModel.logout()
                    },
                    enabled = !isLoggingOut
                ) { Text(strings.logout, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }, enabled = !isLoggingOut) {
                    Text(strings.cancel)
                }
            },
            containerColor = DarkSurface
        )
    }

    AppScreenScaffold(
        title = strings.settings,
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (state.isLoading) {
            LoadingIndicator()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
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
                        Text(
                            text = strings.signedInAs,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = LightPurple
                            )
                            Text(
                                text = state.email.ifBlank { "—" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppTextField(
                            value = state.businessName,
                            onValueChange = { settingsViewModel.setBusinessName(it) },
                            label = strings.businessName,
                            leadingIcon = Icons.Outlined.Store,
                            isError = state.businessNameError != null,
                            enabled = !state.isSaving,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.businessNameError?.let { CustomerFieldError(it) }
                        AppTextField(
                            value = state.businessPhone,
                            onValueChange = { settingsViewModel.setBusinessPhone(it) },
                            label = strings.businessPhone,
                            leadingIcon = Icons.Outlined.Phone,
                            keyboardType = KeyboardType.Phone,
                            enabled = !state.isSaving,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AppTextField(
                            value = state.lowStockThreshold,
                            onValueChange = { settingsViewModel.setLowStockThreshold(it) },
                            label = strings.lowStockThreshold + " (0-100)",
                            keyboardType = KeyboardType.Number,
                            isError = state.thresholdError != null,
                            enabled = !state.isSaving,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.thresholdError?.let { CustomerFieldError(it) }
                        AppTextField(
                            value = state.currencyPrefix,
                            onValueChange = { settingsViewModel.setCurrencyPrefix(it) },
                            label = strings.currency,
                            leadingIcon = Icons.Outlined.Payments,
                            enabled = !state.isSaving,
                            imeAction = ImeAction.Done,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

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
                            text = strings.language,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = state.language == "en",
                                onClick = { settingsViewModel.setLanguage("en") },
                                label = { Text(strings.english) },
                                enabled = !state.isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LightPurple.copy(alpha = 0.22f),
                                    selectedLabelColor = LightPurple
                                )
                            )
                            FilterChip(
                                selected = state.language == "sw",
                                onClick = { settingsViewModel.setLanguage("sw") },
                                label = { Text(strings.swahili) },
                                enabled = !state.isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LightPurple.copy(alpha = 0.22f),
                                    selectedLabelColor = LightPurple
                                )
                            )
                        }
                    }
                }

                PrimaryButton(
                    text = strings.saveSettings,
                    onClick = { settingsViewModel.save() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = !state.isSaving,
                    loading = state.isSaving
                )

                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    enabled = !isLoggingOut,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Outlined.Logout, contentDescription = null, tint = LightPurple)
                    Text("  ${strings.logout}", color = LightPurple)
                }
            }
        }
    }
}
