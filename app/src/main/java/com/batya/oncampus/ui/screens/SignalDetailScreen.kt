package com.batya.oncampus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.ui.components.SignalItem
import com.batya.oncampus.viewmodel.SignalViewModel
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalDetailScreen(
    signalId: String?,
    viewModel: SignalViewModel,
    onBack: () -> Unit
) {
    // Guard against missing nav arg.
    val signal by if (signalId != null) {
        viewModel.getSignal(signalId).collectAsState(initial = null)
    } else {
        remember { mutableStateOf(null) }
    }

    val userReaction by if (signalId != null) {
        viewModel.getUserReaction(signalId).collectAsState(initial = null)
    } else {
        flowOf<String?>(null).collectAsState(initial = null)
    }

    val currentTime by viewModel.currentTime.collectAsState()

    SignalDetailContent(
        signalId = signalId,
        signal = signal,
        distanceMeters = signal?.let { viewModel.getDistanceTo(it) },
        currentTime = currentTime,
        userReaction = userReaction,
        onReact = { type -> signal?.id?.let { viewModel.reactToSignal(it, type) } },
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalDetailContent(
    signalId: String?,
    signal: Signal?,
    distanceMeters: Double?,
    currentTime: Long,
    userReaction: String?,
    onReact: (String) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Signal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when {
                signalId == null -> Text("No signal id provided.")
                signal != null -> {
                    SignalItem(
                        signal = signal,
                        distanceMeters = distanceMeters,
                        currentTime = currentTime,
                        userReaction = userReaction,
                        onReact = onReact
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Tap reactions to confirm, dispute, or thank.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SignalDetailScreenPreview() {
    SignalDetailContent(
        signalId = "test_signal",
        signal = Signal(
            id = "test_signal",
            text = "Testing signal details view. This is a longer text to see how it wraps.",
            category = "General",
            timestamp = System.currentTimeMillis(),
            expiryTimestamp = System.currentTimeMillis() + 7200000
        ),
        distanceMeters = 150.0,
        currentTime = System.currentTimeMillis(),
        userReaction = "confirm",
        onReact = {},
        onBack = {}
    )
}
