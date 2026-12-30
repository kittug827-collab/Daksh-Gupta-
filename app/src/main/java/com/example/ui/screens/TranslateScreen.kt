package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.JarvisViewModel
import com.example.ui.TranslateLanguage
import com.example.ui.TranslationTurn
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CoralFault
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassHighlight
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText

@Composable
fun TranslateScreen(
    viewModel: JarvisViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val state by viewModel.translationState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLiveTranslation()
        }
    }

    var inputDraft by rememberSaveable { mutableStateOf("") }
    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var showPermissionBanner by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showPermissionBanner = !granted
        if (granted) {
            viewModel.startLiveTranslationListening()
        }
    }

    fun toggleLiveMic() {
        if (isListening || state.isListening) {
            viewModel.stopLiveTranslation()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showPermissionBanner = false
            viewModel.startLiveTranslationListening()
        } else {
            showPermissionBanner = true
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language selector row
            item {
                GlassHudCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ArcCyan.copy(alpha = 0.42f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            LanguagePickerButton(
                                label = "FROM",
                                language = state.sourceLang,
                                onClick = { showSourceMenu = true },
                                testTag = "translate_source_picker"
                            )
                            DropdownMenu(
                                expanded = showSourceMenu,
                                onDismissRequest = { showSourceMenu = false },
                                containerColor = DeepSlate
                            ) {
                                TranslateLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${lang.label} (${lang.nativeHint})",
                                                color = if (lang == state.sourceLang) ArcCyan else StarlightText
                                            )
                                        },
                                        onClick = {
                                            showSourceMenu = false
                                            viewModel.setSourceLanguage(lang)
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.swapTranslationLanguages() },
                            modifier = Modifier.testTag("translate_swap_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Swap languages",
                                tint = ArcCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            LanguagePickerButton(
                                label = "TO",
                                language = state.targetLang,
                                onClick = { showTargetMenu = true },
                                testTag = "translate_target_picker"
                            )
                            DropdownMenu(
                                expanded = showTargetMenu,
                                onDismissRequest = { showTargetMenu = false },
                                containerColor = DeepSlate
                            ) {
                                TranslateLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${lang.label} (${lang.nativeHint})",
                                                color = if (lang == state.targetLang) EmeraldOnline else StarlightText
                                            )
                                        },
                                        onClick = {
                                            showTargetMenu = false
                                            viewModel.setTargetLanguage(lang)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Mic Orb + Live Conversation Toggle
            item {
                GlassHudCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (state.isListening) EmeraldOnline.copy(alpha = 0.65f) else HudBorderSubtle
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                state.isListening -> CoralFault.copy(alpha = 0.22f)
                                state.isTranslating -> AmberTactical.copy(alpha = 0.20f)
                                isSpeaking -> EmeraldOnline.copy(alpha = 0.20f)
                                else -> ArcCyan.copy(alpha = 0.18f)
                            },
                            border = BorderStroke(
                                width = 2.dp,
                                color = when {
                                    state.isListening -> CoralFault
                                    state.isTranslating -> AmberTactical
                                    isSpeaking -> EmeraldOnline
                                    else -> ArcCyan
                                }
                            ),
                            modifier = Modifier
                                .size(92.dp)
                                .testTag("live_translate_mic_button")
                                .clickable { toggleLiveMic() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when {
                                    state.isTranslating -> CircularProgressIndicator(
                                        modifier = Modifier.size(34.dp),
                                        color = AmberTactical,
                                        strokeWidth = 3.dp
                                    )
                                    state.isListening -> Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "Stop live translation",
                                        tint = CoralFault,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Start live voice translation",
                                        tint = ArcCyan,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }

                        val statusCaption = when {
                            state.isListening && partialTranscript.isNotBlank() -> "“$partialTranscript”"
                            state.isListening -> "Listening in ${state.sourceLang.label}… tap to stop"
                            state.isTranslating -> "Translating to ${state.targetLang.label}…"
                            isSpeaking -> "Speaking in ${state.targetLang.label}…"
                            else -> "Tap mic to talk live (${state.sourceLang.label} → ${state.targetLang.label})"
                        }
                        Text(
                            text = statusCaption,
                            style = if (state.isListening && partialTranscript.isNotBlank()) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = if (state.isListening) StarlightText else MistSecondary,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Loop,
                                    contentDescription = null,
                                    tint = if (state.liveLoopEnabled) EmeraldOnline else MistSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Continuous Live Loop",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StarlightText
                                )
                            }
                            Switch(
                                checked = state.liveLoopEnabled,
                                onCheckedChange = { viewModel.toggleTranslationLiveLoop(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = EmeraldOnline
                                ),
                                modifier = Modifier.testTag("live_loop_switch")
                            )
                        }
                    }
                }
            }

            // Mic permission prompt
            item {
                AnimatedVisibility(visible = showPermissionBanner) {
                    GlassHudCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = AmberTactical.copy(alpha = 0.55f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Microphone needed for Live Translate",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberTactical
                            )
                            Text(
                                text = "Grant microphone access to speak live, or type any sentence below to translate instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSecondary
                            )
                            Button(
                                onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberTactical, contentColor = ObsidianVoid),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Enable Microphone")
                            }
                        }
                    }
                }
            }

            // Error notice
            item {
                AnimatedVisibility(visible = state.error != null, enter = fadeIn(), exit = fadeOut()) {
                    state.error?.let { err ->
                        GlassHudCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = CoralFault.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralFault,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            // Latest live translation card
            if (state.currentSourceText.isNotBlank() || state.currentTranslatedText.isNotBlank()) {
                item {
                    GlassHudCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = EmeraldOnline.copy(alpha = 0.48f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = state.sourceLang.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MistSecondary
                            )
                            Text(
                                text = state.currentSourceText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = StarlightText
                            )
                            HorizontalDivider(color = HudBorderSubtle)
                            Text(
                                text = state.targetLang.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                            Text(
                                text = state.currentTranslatedText.ifBlank { "Translating…" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = StarlightText
                            )
                            if (state.currentTranslatedText.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { viewModel.speakTranslation(state.currentTranslatedText, state.targetLang) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Speak translation",
                                            tint = EmeraldOnline,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.copyToClipboard(state.currentTranslatedText) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy translation",
                                            tint = MistSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Session history header
            if (state.history.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = ArcCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "RECENT TRANSLATIONS",
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcCyan
                            )
                        }
                        IconButton(onClick = { viewModel.clearTranslationHistory() }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear translation history",
                                tint = MistSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                items(state.history, key = { it.id }) { turn ->
                    TranslationHistoryCard(
                        turn = turn,
                        onSpeak = { viewModel.speakTranslation(turn.translatedText, turn.targetLang) },
                        onCopy = { viewModel.copyToClipboard(turn.translatedText) }
                    )
                }
            }
        }

        // Docked quick text translation bar
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(ObsidianVoid.copy(alpha = 0.88f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputDraft,
                onValueChange = { inputDraft = it },
                placeholder = {
                    Text(
                        text = "Type in ${state.sourceLang.label} to translate…",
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
                    focusedBorderColor = ArcCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedContainerColor = GlassHighlight.copy(alpha = 0.55f),
                    unfocusedContainerColor = GlassElevated.copy(alpha = 0.55f),
                    cursorColor = ArcCyan
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputDraft.isNotBlank()) {
                            viewModel.translateTextInput(inputDraft)
                            inputDraft = ""
                            focusManager.clearFocus()
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("translate_text_input")
            )
            FilledIconButton(
                onClick = {
                    if (inputDraft.isNotBlank()) {
                        viewModel.translateTextInput(inputDraft)
                        inputDraft = ""
                        focusManager.clearFocus()
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = ArcCyan,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("translate_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Translate text"
                )
            }
        }
    }
}

@Composable
private fun LanguagePickerButton(
    label: String,
    language: TranslateLanguage,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GlassElevated.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, HudBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MistSecondary
                )
                Text(
                    text = language.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = StarlightText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Choose language",
                tint = MistSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TranslationHistoryCard(
    turn: TranslationTurn,
    onSpeak: () -> Unit,
    onCopy: () -> Unit
) {
    GlassHudCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = HudBorderSubtle
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${turn.sourceLang.label} → ${turn.targetLang.label}",
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyan
            )
            Text(
                text = turn.sourceText,
                style = MaterialTheme.typography.bodyMedium,
                color = MistSecondary
            )
            Text(
                text = turn.translatedText,
                style = MaterialTheme.typography.bodyLarge,
                color = StarlightText
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onSpeak) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Speak translation",
                        tint = EmeraldOnline,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy translation",
                        tint = MistSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
