package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.JarvisStatus
import com.example.data.VoicePersona
import com.example.ui.JarvisViewModel
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.GlassHudCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CoralFault
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassHighlight
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText

@Composable
fun CoreScreen(
    viewModel: JarvisViewModel,
    onOpenVoices: () -> Unit,
    onOpenTranslate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isRecognitionAvailable by viewModel.isRecognitionAvailable.collectAsStateWithLifecycle()

    val persona = remember(settings.personaId) { VoicePersona.fromId(settings.personaId) }
    var commandText by rememberSaveable { mutableStateOf("") }
    var showPermissionPrompt by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showPermissionPrompt = !granted
        if (granted) {
            viewModel.startVoiceCapture()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageUri(uri)
        }
    }

    fun triggerVoiceOrRequestPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showPermissionPrompt = false
            viewModel.toggleCoreInteraction()
        } else {
            showPermissionPrompt = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val quickChips = remember {
        listOf(
            "Translate" to "__OPEN_TRANSLATE__",
            "YouTube" to "open youtube",
            "Photos" to "open photos",
            "Battery" to "battery status",
            "5m timer" to "set timer for 5 minutes",
            "Flashlight" to "toggle flashlight",
            "Cheer me up" to "Bro, cheer me up with something fun and positive!"
        )
    }

    val statusText = when (uiState.status) {
        JarvisStatus.STANDBY -> stringResource(R.string.status_standby)
        JarvisStatus.LISTENING -> stringResource(R.string.status_listening)
        JarvisStatus.PROCESSING -> stringResource(R.string.status_processing)
        JarvisStatus.SPEAKING -> stringResource(R.string.status_speaking)
        JarvisStatus.ERROR -> stringResource(R.string.status_error)
    }
    val statusColor = when (uiState.status) {
        JarvisStatus.PROCESSING -> AmberTactical
        JarvisStatus.ERROR -> CoralFault
        JarvisStatus.SPEAKING -> EmeraldOnline
        else -> persona.accentColor
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Compact Website-Style Status Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = persona.accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, persona.accentColor.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("persona_chip")
                        .clickable { onOpenVoices() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(persona.accentColor)
                        )
                        Text(
                            text = "${persona.shortName} • ${persona.accentTag}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StarlightText
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GlassElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, HudBorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                contentDescription = "Battery",
                                tint = if (telemetry.isCharging) EmeraldOnline else persona.accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${telemetry.batteryPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = StarlightText
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GlassElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, HudBorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = "Network",
                                tint = if (telemetry.isOnline) EmeraldOnline else CoralFault,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = telemetry.networkLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = StarlightText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Subtle Clock & Hands-Free / Reset Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.clockDate} • ${uiState.clockTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.setHandsFreeLoop(!settings.handsFreeLoop) },
                        modifier = Modifier.testTag("hands_free_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Loop,
                            contentDescription = stringResource(R.string.action_hands_free),
                            tint = if (settings.handsFreeLoop) EmeraldOnline else MistSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.resetSession() },
                        modifier = Modifier.testTag("new_session_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_new_session),
                            tint = MistSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Central Animated Arc Reactor Core
            ArcReactorCore(
                status = uiState.status,
                accentColor = persona.accentColor,
                audioLevel = audioLevel,
                onClick = { triggerVoiceOrRequestPermission() },
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .widthIn(max = 276.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            StatusPill(
                label = statusText,
                accentColor = statusColor,
                pulsing = uiState.status != JarvisStatus.STANDBY
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Helper / Live partial speech transcript
            val captionText = when {
                uiState.status == JarvisStatus.LISTENING && partialTranscript.isNotBlank() ->
                    "“$partialTranscript”"
                uiState.status == JarvisStatus.LISTENING -> "Speak clearly — listening now…"
                !isRecognitionAvailable -> stringResource(R.string.mic_unavailable)
                uiState.status == JarvisStatus.SPEAKING -> "Tap core to interrupt audio"
                else -> stringResource(R.string.action_listen)
            }
            Text(
                text = captionText,
                style = if (uiState.status == JarvisStatus.LISTENING && partialTranscript.isNotBlank()) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = if (uiState.status == JarvisStatus.LISTENING) StarlightText else MistSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            // Microphone permission explanation card
            AnimatedVisibility(visible = showPermissionPrompt) {
                GlassHudCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    borderColor = AmberTactical.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.mic_permission_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberTactical
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.mic_permission_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MistSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberTactical, contentColor = ObsidianVoid),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_grant_mic))
                        }
                    }
                }
            }

            // Error banner
            AnimatedVisibility(
                visible = uiState.errorMessage != null,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut()
            ) {
                uiState.errorMessage?.let { err ->
                    GlassHudCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        borderColor = CoralFault.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralFault,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.lastUserPrompt.isNotBlank()) {
                                TextButton(onClick = { viewModel.submitCommand(uiState.lastUserPrompt) }) {
                                    Text(stringResource(R.string.action_retry), color = StarlightText)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active Conversation Response Card
            AnimatedVisibility(
                visible = uiState.lastUserPrompt.isNotBlank() || uiState.activeResponse.isNotBlank(),
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut()
            ) {
                GlassHudCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = persona.accentColor.copy(alpha = 0.42f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        if (uiState.lastUserPrompt.isNotBlank()) {
                            Text(
                                text = "YOU • ${uiState.lastUserPrompt}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        uiState.lastActionBadge?.let { badge ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EmeraldOnline.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.48f))
                            ) {
                                Text(
                                    text = "ACTION • $badge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldOnline,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Text(
                            text = uiState.activeResponse.ifBlank { "Synthesizing response…" },
                            style = MaterialTheme.typography.bodyLarge,
                            color = StarlightText
                        )

                        if (uiState.activeResponse.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isSpeaking) viewModel.stopSpeaking()
                                        else viewModel.speakText(uiState.activeResponse)
                                    },
                                    modifier = Modifier.testTag("speak_reply_button")
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = stringResource(if (isSpeaking) R.string.action_stop_speech else R.string.action_speak),
                                        tint = persona.accentColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.copyToClipboard(uiState.activeResponse) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy),
                                        tint = MistSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.shareText(uiState.activeResponse) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.action_share),
                                        tint = MistSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Command Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { (label, prompt) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GlassElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, HudBorderSubtle),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                if (prompt == "__OPEN_TRANSLATE__") onOpenTranslate()
                                else viewModel.submitCommand(prompt)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = StarlightText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Docked Command Composer Bar
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(ObsidianVoid.copy(alpha = 0.88f))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            AnimatedVisibility(visible = uiState.attachedImageUri != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = uiState.attachedImageUri,
                        contentDescription = stringResource(R.string.cd_attached_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = "Visual input attached",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.attachImageUri(null) }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_remove_photo),
                            tint = MistSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("attach_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.action_attach_photo),
                        tint = MistSecondary
                    )
                }

                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.hint_command),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistSecondary.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = StarlightText),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = persona.accentColor,
                        unfocusedBorderColor = HudBorder,
                        focusedContainerColor = GlassHighlight.copy(alpha = 0.55f),
                        unfocusedContainerColor = GlassElevated.copy(alpha = 0.55f),
                        cursorColor = persona.accentColor
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandText.isNotBlank() || uiState.attachedBitmap != null) {
                                viewModel.submitCommand(commandText)
                                commandText = ""
                                focusManager.clearFocus()
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_input")
                )

                val hasPayload = commandText.isNotBlank() || uiState.attachedBitmap != null
                FilledIconButton(
                    onClick = {
                        if (hasPayload) {
                            viewModel.submitCommand(commandText)
                            commandText = ""
                            focusManager.clearFocus()
                        } else {
                            triggerVoiceOrRequestPermission()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = persona.accentColor,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_or_mic_button")
                ) {
                    Icon(
                        imageVector = if (hasPayload) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                        contentDescription = stringResource(if (hasPayload) R.string.action_send else R.string.action_listen)
                    )
                }
            }
        }
    }
}
