package com.emvrm.dukalink.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.outlined.Store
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

@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    onNavigateToHome: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var businessName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val registerState by authViewModel.registerState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val confirmPasswordFocus = remember { FocusRequester() }
    val isLoading = registerState is UiState.Loading
    val nameInvalid = submitted && businessName.trim().isBlank()
    val emailInvalid = submitted && !Validators.isValidEmail(email.trim())
    val passwordInvalid = submitted && !Validators.isValidPassword(password.trim())
    val confirmInvalid = submitted && password.trim() != confirmPassword.trim()

    fun submit() {
        submitted = true
        focusManager.clearFocus()
        if (businessName.isNotBlank() &&
            Validators.isValidEmail(email.trim()) &&
            Validators.isValidPassword(password.trim()) &&
            password.trim() == confirmPassword.trim()
        ) {
            authViewModel.register(email, password, businessName, confirmPassword)
        }
    }

    LaunchedEffect(registerState) {
        when (val state = registerState) {
            is UiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                authViewModel.resetRegisterState()
            }
            is UiState.Success -> {
                authViewModel.resetRegisterState()
                onNavigateToHome()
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
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.dukalink_logo_transparent),
                        contentDescription = "DukaLink",
                        modifier = Modifier.fillMaxWidth(0.76f).height(68.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    Text("Create your account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Set up your business on DukaLink", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))

                    AppTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = "Business name",
                        leadingIcon = Icons.Outlined.Store,
                        imeAction = ImeAction.Next,
                        onImeAction = { emailFocus.requestFocus() },
                        isError = nameInvalid,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (nameInvalid) AuthFieldError("Enter your business name")
                    Spacer(Modifier.height(12.dp))
                    AppTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email address",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        onImeAction = { passwordFocus.requestFocus() },
                        isError = emailInvalid,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().focusRequester(emailFocus)
                    )
                    if (emailInvalid) AuthFieldError("Enter a valid email address")
                    Spacer(Modifier.height(12.dp))
                    AppTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        isError = passwordInvalid,
                        enabled = !isLoading,
                        imeAction = ImeAction.Next,
                        onImeAction = { confirmPasswordFocus.requestFocus() },
                        modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus)
                    )
                    if (passwordInvalid) AuthFieldError("Use at least 6 characters")
                    Spacer(Modifier.height(12.dp))
                    AppTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "Confirm password",
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        isError = confirmInvalid,
                        enabled = !isLoading,
                        imeAction = ImeAction.Done,
                        onImeAction = ::submit,
                        modifier = Modifier.fillMaxWidth().focusRequester(confirmPasswordFocus)
                    )
                    if (confirmInvalid) AuthFieldError("Passwords do not match")
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(
                        text = "Sign up",
                        onClick = ::submit,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = !isLoading,
                        loading = isLoading
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Already have an account?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = onNavigateToLogin,
                            enabled = !isLoading,
                            colors = ButtonDefaults.textButtonColors(contentColor = LightPurple)
                        ) { Text("Login") }
                    }
                }
            }
        }
    }
}
