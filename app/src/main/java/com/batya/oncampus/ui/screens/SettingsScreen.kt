package com.batya.oncampus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.batya.oncampus.data.model.AccessibilitySettings
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.viewmodel.SignalViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun SettingsScreen(
    viewModel: SignalViewModel,
    onNavigateToCampusSelection: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val accessibilitySettings by viewModel.accessibilitySettings.collectAsState()
    val radius by viewModel.radius.collectAsState()
    val campusId by viewModel.campusId.collectAsState()

    SettingsScreenContent(
        accessibilitySettings = accessibilitySettings,
        radius = radius,
        campusId = campusId,
        onNavigateToCampusSelection = onNavigateToCampusSelection,
        onNavigateToAdmin = onNavigateToAdmin,
        onSignOut = onSignOut,
        onRadiusChange = viewModel::setRadius,
        onAccessibilitySettingsChange = viewModel::updateAccessibilitySettings,
        isSubscribedFlow = viewModel::isSubscribed,
        onSubscriptionToggle = viewModel::updateSubscription
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreenContent(
    accessibilitySettings: AccessibilitySettings,
    radius: Float,
    campusId: String,
    onNavigateToCampusSelection: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onSignOut: () -> Unit,
    onRadiusChange: (Float) -> Unit,
    onAccessibilitySettingsChange: (AccessibilitySettings) -> Unit,
    isSubscribedFlow: (String) -> Flow<Boolean>,
    onSubscriptionToggle: (String, Boolean) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Settings", fontWeight = FontWeight.SemiBold) })
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {

            // --- Account & Campus ---
            item { SectionTitle("Account & Campus") }
            item {
                NavigationRow(
                    title = "Switch Campus",
                    subtitle = if (campusId.isBlank()) "No campus selected" else "Current: $campusId",
                    onClick = onNavigateToCampusSelection
                )
            }
            item {
                NavigationRow(
                    title = "Admin tools",
                    subtitle = "Manage campuses and approved student IDs",
                    onClick = onNavigateToAdmin
                )
            }
            item {
                NavigationRow(
                    title = "Sign out",
                    subtitle = "You'll need your student ID and PIN to sign back in",
                    onClick = onSignOut
                )
            }

            // --- Search radius ---
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
            item { SectionTitle("Default search radius") }
            item {
                RadiusSliderRow(
                    radius = radius,
                    onRadiusChange = onRadiusChange
                )
            }

            // --- Accessibility ---
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
            item { SectionTitle("Accessibility") }
            item {
                ToggleRow(
                    label = "High-contrast mode",
                    checked = accessibilitySettings.highContrast,
                    onCheckedChange = {
                        onAccessibilitySettingsChange(
                            accessibilitySettings.copy(highContrast = it)
                        )
                    }
                )
            }
            item {
                ToggleRow(
                    label = "Big-button mode",
                    checked = accessibilitySettings.bigButtons,
                    onCheckedChange = {
                        onAccessibilitySettingsChange(
                            accessibilitySettings.copy(bigButtons = it)
                        )
                    }
                )
            }
            item {
                ToggleRow(
                    label = "Vibration feedback",
                    checked = accessibilitySettings.vibration,
                    onCheckedChange = {
                        onAccessibilitySettingsChange(
                            accessibilitySettings.copy(vibration = it)
                        )
                    }
                )
            }
            item {
                ToggleRow(
                    label = "Read signals aloud (TTS)",
                    checked = accessibilitySettings.ttsEnabled,
                    onCheckedChange = {
                        onAccessibilitySettingsChange(
                            accessibilitySettings.copy(ttsEnabled = it)
                        )
                    }
                )
            }

            // --- Notifications per category ---
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
            item { SectionTitle("Notifications") }
            items(Signal.Categories) { category ->
                CategorySubscriptionRow(
                    category = category,
                    isSubscribedFlow = isSubscribedFlow(category),
                    onToggle = { onSubscriptionToggle(category, it) }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    SettingsScreenContent(
        accessibilitySettings = AccessibilitySettings(),
        radius = 1000f,
        campusId = "Sample Campus",
        onNavigateToCampusSelection = {},
        onNavigateToAdmin = {},
        onSignOut = {},
        onRadiusChange = {},
        onAccessibilitySettingsChange = {},
        isSubscribedFlow = { flowOf(true) },
        onSubscriptionToggle = { _, _ -> }
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun NavigationRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}


@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = "Toggle $label" }
        )
    }
}

@Composable
private fun RadiusSliderRow(radius: Float, onRadiusChange: (Float) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Radius", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${"%.1f".format(radius / 1000)} km",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = radius,
            onValueChange = onRadiusChange,
            valueRange = 500f..5000f,
            steps = 8
        )
    }
}

@Composable
private fun CategorySubscriptionRow(
    category: String,
    isSubscribedFlow: Flow<Boolean>,
    onToggle: (Boolean) -> Unit
) {
    val isSubscribed by isSubscribedFlow.collectAsState(initial = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(category, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = isSubscribed,
            onCheckedChange = onToggle,
            modifier = Modifier.semantics {
                contentDescription = "Toggle notifications for $category"
            }
        )
    }
}
