package com.batya.oncampus.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.ui.components.SignalItem
import com.batya.oncampus.viewmodel.SignalViewModel
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: SignalViewModel,
    campusId: String,
    onNavigateToPost: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToDetail: (String) -> Unit
) {
    val context = LocalContext.current

    val signals by viewModel.filteredSignals.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val radius by viewModel.radius.collectAsState()
    val currentTime by viewModel.currentTime.collectAsState()

    // --- Location permission (required for the radius filter) ---
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            viewModel.updateUserLocation()
        }
    }
    LaunchedEffect(Unit) {
        val needed = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val anyMissing = needed.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (anyMissing) permissionLauncher.launch(needed)
    }

    // --- Snackbar wired to ViewModel error events ---
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.errorEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    HomeScreenContent(
        signals = signals,
        isRefreshing = isRefreshing,
        selectedCategory = selectedCategory,
        radius = radius,
        currentTime = currentTime,
        campusId = campusId,
        snackbarHostState = snackbarHostState,
        onRefresh = { viewModel.refresh() },
        onCategorySelected = { viewModel.setCategory(it) },
        onRadiusChange = { viewModel.setRadius(it) },
        getDistance = viewModel::getDistanceTo,
        onReact = { signalId, type -> viewModel.reactToSignal(signalId, type) },
        getUserReaction = { viewModel.getUserReaction(it) },
        onItemClick = onNavigateToDetail
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreenContent(
    signals: List<Signal>,
    isRefreshing: Boolean,
    selectedCategory: String,
    radius: Float,
    currentTime: Long,
    campusId: String,
    snackbarHostState: SnackbarHostState,
    onRefresh: () -> Unit,
    onCategorySelected: (String) -> Unit,
    onRadiusChange: (Float) -> Unit,
    getDistance: (Signal) -> Double?,
    onReact: (String, String) -> Unit,
    getUserReaction: (String) -> Flow<String?>,
    onItemClick: (String) -> Unit
) {
    val categories = remember { listOf("All") + Signal.Categories }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Campus Signals", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // --- Category filter ---
                ScrollableTabRow(
                    selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    divider = {}
                ) {
                    categories.forEach { category ->
                        Tab(
                            selected = selectedCategory == category,
                            onClick = { onCategorySelected(category) },
                            text = { Text(category) }
                        )
                    }
                }

                // --- Radius filter ---
                RadiusSelector(radius = radius, onRadiusChange = onRadiusChange)

                Box(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
                    when {
                        campusId.isBlank() -> EmptyState(
                            "No campus selected.",
                            "Pick a campus from Settings to see signals."
                        )
                        signals.isEmpty() -> EmptyState(
                            if (selectedCategory == "All") "No signals nearby." else "No \"$selectedCategory\" signals nearby.",
                            "Be the first to broadcast what's happening on campus!"
                        )
                        else -> SignalsList(
                            signals = signals,
                            getDistance = getDistance,
                            currentTime = currentTime,
                            onReact = onReact,
                            getUserReaction = getUserReaction,
                            onItemClick = onItemClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadiusSelector(radius: Float, onRadiusChange: (Float) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search radius",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${"%.1f".format(radius / 1000)} km",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = radius,
            onValueChange = onRadiusChange,
            valueRange = 500f..5000f,
            steps = 8 // 500m increments
        )
    }
}

@Composable
private fun SignalsList(
    signals: List<Signal>,
    getDistance: (Signal) -> Double?,
    currentTime: Long,
    onReact: (String, String) -> Unit,
    getUserReaction: (String) -> Flow<String?>,
    onItemClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(signals, key = { it.id }) { signal ->
            val userReaction by getUserReaction(signal.id).collectAsState(initial = null)
            SignalItem(
                signal = signal,
                distanceMeters = getDistance(signal),
                currentTime = currentTime,
                userReaction = userReaction,
                onReact = { type -> onReact(signal.id, type) },
                onClick = { onItemClick(signal.id) }
            )
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.SignalWifiOff,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    val mockSignals = listOf(
        Signal(
            id = "1",
            text = "Free pizza at the student center!",
            category = "Food",
            campusId = "ku_main",
            userId = "user1",
            timestamp = System.currentTimeMillis(),
            expiryTimestamp = System.currentTimeMillis() + 3600000,
            latitude = -1.2921,
            longitude = 36.8219
        ),
        Signal(
            id = "2",
            text = "Study group for CS101 in the library",
            category = "Study",
            campusId = "ku_main",
            userId = "user2",
            timestamp = System.currentTimeMillis(),
            expiryTimestamp = System.currentTimeMillis() + 7200000,
            latitude = -1.2925,
            longitude = 36.8215
        )
    )

    MaterialTheme {
        HomeScreenContent(
            signals = mockSignals,
            isRefreshing = false,
            selectedCategory = "All",
            radius = 1000f,
            currentTime = System.currentTimeMillis(),
            campusId = "ku_main",
            snackbarHostState = remember { SnackbarHostState() },
            onRefresh = {},
            onCategorySelected = {},
            onRadiusChange = {},
            getDistance = { 150.0 },
            onReact = { _, _ -> },
            getUserReaction = { kotlinx.coroutines.flow.flowOf(null) },
            onItemClick = {}
        )
    }
}
