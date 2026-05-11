package com.batya.oncampus.ui.screens

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.ui.theme.OnCampusTheme
import com.batya.oncampus.utils.VoiceToTextParser
import com.batya.oncampus.utils.VoiceToTextParserState
import com.batya.oncampus.viewmodel.SignalViewModel

/* ------------------------------------------------------------------ */
/*  Public entry point — used by the real app                          */
/* ------------------------------------------------------------------ */

@Composable
fun PostSignalScreen(
    viewModel: SignalViewModel,
    campusId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    val voiceParser = remember(isPreview) {
        if (isPreview) null
        else VoiceToTextParser(context.applicationContext as Application)
    }
    DisposableEffect(voiceParser) {
        onDispose { voiceParser?.destroy() }
    }

    val voiceState by (voiceParser?.state ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow(VoiceToTextParserState())
    }).collectAsState()

    val isPosting by viewModel.isPosting.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.errorEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) voiceParser?.startListening() }

    // --- Photo picker state ---
    var selectedPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> selectedPhotoUri = uri }

    PostSignalUi(
        isPosting = isPosting,
        voiceState = voiceState,
        snackbarHostState = snackbarHostState,
        photoUri = selectedPhotoUri,
        onPickPhoto = {
            photoPickerLauncher.launch(
                androidx.activity.result.PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        },
        onClearPhoto = { selectedPhotoUri = null },
        onBack = onBack,
        onMicTap = {
            if (voiceState.isSpeaking) {
                voiceParser?.stopListening()
            } else {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    voiceParser?.startListening()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        },
        onPost = { text, category ->
            viewModel.postSignal(text, category, campusId, selectedPhotoUri) { ok -> if (ok) onBack() }
        }
    )
}

/* ------------------------------------------------------------------ */
/*  Pure stateless UI — used by both the real screen and the preview  */
/* ------------------------------------------------------------------ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostSignalUi(
    isPosting: Boolean,
    voiceState: VoiceToTextParserState,
    snackbarHostState: SnackbarHostState,
    photoUri: android.net.Uri? = null,
    onPickPhoto: () -> Unit = {},
    onClearPhoto: () -> Unit = {},
    onBack: () -> Unit,
    onMicTap: () -> Unit,
    onPost: (text: String, category: String) -> Unit
) {
    // Use plain `remember { mutableStateOf(...) }` instead of `rememberSaveable`
    // — Compose previews don't always have a SavedStateRegistryOwner, and
    // unsaved local state is fine here (the screen is short-lived).
    var text by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(Signal.Categories.first()) }

    LaunchedEffect(voiceState.spokenText) {
        if (voiceState.spokenText.isNotBlank()) text = voiceState.spokenText
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Post a Signal") },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Category", style = MaterialTheme.typography.titleMedium)

            // Replaced FlowRow with a horizontally scrollable Row to resolve 
            // a NoSuchMethodError in the Android Studio Preview engine.
            // Horizontal scrolling is also a standard UI pattern for category chips.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Signal.Categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        enabled = !isPosting
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("What's happening on campus?") },
                    placeholder = { Text("e.g. Free coffee at the library!") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 150.dp),
                    enabled = !isPosting,
                    trailingIcon = {
                        IconButton(onClick = onMicTap) {
                            Icon(
                                imageVector = if (voiceState.isSpeaking) Icons.Default.MicOff
                                else Icons.Default.Mic,
                                contentDescription = if (voiceState.isSpeaking)
                                    "Stop listening"
                                else "Speak signal",
                                tint = if (voiceState.isSpeaking) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }

            AnimatedVisibility(visible = voiceState.isSpeaking) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (voiceState.spokenText.isEmpty()) "Listening..."
                            else voiceState.spokenText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            voiceState.error?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // --- Photo attachment ---
            PhotoAttachRow(
                photoUri = photoUri,
                isEnabled = !isPosting,
                onPickPhoto = onPickPhoto,
                onClearPhoto = onClearPhoto
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Your location will be attached automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { onPost(text, selectedCategory) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = text.isNotBlank() && !isPosting && !voiceState.isSpeaking,
                shape = MaterialTheme.shapes.medium
            ) {
                if (isPosting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Broadcast Signal")
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/*  Photo attachment row                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun PhotoAttachRow(
    photoUri: android.net.Uri?,
    isEnabled: Boolean,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit
) {
    if (photoUri == null) {
        // No photo yet — show "Attach photo" button.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = onPickPhoto,
                enabled = isEnabled,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.AddAPhoto,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Attach a photo (optional)")
            }
        }
    } else {
        // Photo selected — show preview thumbnail with a remove button overlay.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                coil.compose.AsyncImage(
                    model = photoUri,
                    contentDescription = "Selected photo",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
                IconButton(
                    onClick = onClearPhoto,
                    enabled = isEnabled,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Filled.Close,
                        contentDescription = "Remove photo",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(28.dp)
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/*  Preview — uses only the stateless UI, no Application/VM/Voice     */
/* ------------------------------------------------------------------ */

@Preview(showBackground = true, name = "Post Signal — empty")
@Composable
private fun PostSignalUiPreview() {
    OnCampusTheme {
        PostSignalUi(
            isPosting = false,
            voiceState = VoiceToTextParserState(),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onMicTap = {},
            onPost = { _, _ -> }
        )
    }
}

@Preview(showBackground = true, name = "Post Signal — listening")
@Composable
private fun PostSignalUiListeningPreview() {
    OnCampusTheme {
        PostSignalUi(
            isPosting = false,
            voiceState = VoiceToTextParserState(
                isSpeaking = true,
                spokenText = "Free coffee in the library"
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onMicTap = {},
            onPost = { _, _ -> }
        )
    }
}