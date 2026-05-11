package com.batya.oncampus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.batya.oncampus.ui.Route
import com.batya.oncampus.viewmodel.AuthViewModel

/**
 * Single screen with three phases: enter ID → register (set PIN twice) OR sign-in
 * (enter PIN). Phase is selected automatically based on whether the ID already
 * has a profile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdLoginScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    campusId: String
) {
    val state by authViewModel.state.collectAsState()

    // Push campus into the view-model whenever this screen recomposes with a
    // different campus.
    androidx.compose.runtime.LaunchedEffect(campusId) {
        authViewModel.setCampusId(campusId)
    }

    val title = when (state.phase) {
        AuthViewModel.Phase.SignIn -> "Welcome back"
        AuthViewModel.Phase.Register -> "Set a PIN"
        else -> "Sign in"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (state.phase != AuthViewModel.Phase.EnterId) {
                        IconButton(onClick = { authViewModel.backToIdEntry() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- Header icon ---
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .padding(top = 16.dp, bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (state.phase) {
                        AuthViewModel.Phase.EnterId -> Icons.Filled.Badge
                        else -> Icons.Filled.Lock
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
            }

            when (state.phase) {
                AuthViewModel.Phase.EnterId -> {
                    Text(
                        "Enter your student ID",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "We'll check it against the IDs your campus has approved.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(32.dp))

                    OutlinedTextField(
                        value = state.studentId,
                        onValueChange = authViewModel::setStudentId,
                        label = { Text("Student ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !state.isBusy
                    )
                    state.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = authViewModel::submitStudentId,
                        enabled = state.studentId.isNotBlank() && !state.isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (state.isBusy) ProgressDot() else Text("Continue")
                    }
                }

                AuthViewModel.Phase.Register -> {
                    Text(
                        "Choose a 4-digit PIN",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You'll use this PIN to sign in next time. Don't share it.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(32.dp))
                    OutlinedTextField(
                        value = state.pin,
                        onValueChange = authViewModel::setPin,
                        label = { Text("PIN") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !state.isBusy
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.confirmPin,
                        onValueChange = authViewModel::setConfirmPin,
                        label = { Text("Confirm PIN") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !state.isBusy
                    )
                    state.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            authViewModel.completeRegistration {
                                navController.navigate(Route.HOME) {
                                    popUpTo(Route.LOGIN) { inclusive = true }
                                }
                            }
                        },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (state.isBusy) ProgressDot() else Text("Create PIN")
                    }
                }

                AuthViewModel.Phase.SignIn -> {
                    Text(
                        "Enter your PIN",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "ID ${state.studentId} is registered. Enter the PIN you set.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(32.dp))
                    OutlinedTextField(
                        value = state.pin,
                        onValueChange = authViewModel::setPin,
                        label = { Text("PIN") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !state.isBusy
                    )
                    state.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            authViewModel.completeSignIn {
                                navController.navigate(Route.HOME) {
                                    popUpTo(Route.LOGIN) { inclusive = true }
                                }
                            }
                        },
                        enabled = !state.isBusy && state.pin.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (state.isBusy) ProgressDot() else Text("Sign in")
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun ProgressDot() {
    CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = MaterialTheme.colorScheme.onPrimary,
        strokeWidth = 2.dp
    )
}
