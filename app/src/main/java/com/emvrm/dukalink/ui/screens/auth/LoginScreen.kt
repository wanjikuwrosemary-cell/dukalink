package com.emvrm.dukalink.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.R
import com.emvrm.dukalink.ui.components.AppTextField
import com.emvrm.dukalink.ui.components.PrimaryButton
import com.emvrm.dukalink.ui.theme.LightPurple
import com.emvrm.dukalink.util.UiState
import com.emvrm.dukalink.util.Validators
import com.emvrm.dukalink.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onNavigateToHome: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showEmailError by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val loginState by authViewModel.loginState.collectAsState()
    val resetState by authViewModel.passwordResetState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }
    val isBusy = loginState is UiState.Loading || resetState is UiState.Loading
    val emailInvalid = (submitted || showEmailError) && !Validators.isValidEmail(email.trim())
    val passwordInvalid = submitted && !Validators.isValidPassword(password.trim())

    LaunchedEffect(loginState) {
        when (val state = loginState) {
            is UiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                authViewModel.resetLoginState()
            }
            is UiState.Success -> {
                authViewModel.resetLoginState()
                onNavigateToHome()
            }
            else -> Unit
        }
    }
    LaunchedEffect(resetState) {
        when (val state = resetState) {
            is UiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                authViewModel.resetPasswordResetState()
            }
            is UiState.Success -> {
                snackbarHostState.showSnackbar("Password reset email sent. Check your inbox.")
                authViewModel.resetPasswordResetState()
            }
            else -> Unit
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { insets ->
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.dukalink_logo_transparent),
                        contentDescription = "DukaLink",
                        modifier = Modifier.fillMaxWidth(0.82f).height(76.dp)
                    )
                    Spacer(Modifier.height(26.dp))
                    Text("Welcome back", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Log in to manage your business", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(30.dp))

                    AppTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email address",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        onImeAction = { passwordFocus.requestFocus() },
                        isError = emailInvalid,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (emailInvalid) AuthFieldError("Enter a valid email address")
                    Spacer(Modifier.height(14.dp))
                    AppTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        isError = passwordInvalid,
                        enabled = !isBusy,
                        imeAction = ImeAction.Done,
                        onImeAction = {
                            submitted = true
                            focusManager.clearFocus()
                            authViewModel.login(email, password)
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus)
                    )
                    if (passwordInvalid) AuthFieldError("Password must be at least 6 characters")
                    TextButton(
                        onClick = {
                            showEmailError = true
                            focusManager.clearFocus()
                            authViewModel.sendPasswordReset(email)
                        },
                        enabled = !isBusy,
                        modifier = Modifier.align(Alignment.End),
                        colors = ButtonDefaults.textButtonColors(contentColor = LightPurple)
                    ) {
                        Text(if (resetState is UiState.Loading) "Sending reset email…" else "Forgot password?")
                    }
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(
                        text = "Login",
                        onClick = {
                            submitted = true
                            focusManager.clearFocus()
                            authViewModel.login(email, password)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = !isBusy,
                        loading = loginState is UiState.Loading
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("New to DukaLink?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = onNavigateToRegister,
                            enabled = !isBusy,
                            colors = ButtonDefaults.textButtonColors(contentColor = LightPurple)
                        ) { Text("Sign up") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AuthFieldError(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp)
    )
}
