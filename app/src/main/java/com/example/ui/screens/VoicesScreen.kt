package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VoicePersona
import com.example.ui.JarvisViewModel
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText
import java.util.Locale

@Composable
fun VoicesScreen(
    viewModel: JarvisViewModel,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val activePersona = remember(settings.personaId) { VoicePersona.fromId(settings.personaId) }
    var selectedLocaleFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(Unit) {
        viewModel.voiceManager.refreshVoices()
    }

    val localeOptions = remember(availableVoices) {
        val prefixes = availableVoices
            .map { it.localeTag.substringBefore('-').uppercase(Locale.ROOT) }
            .distinct()
            .take(6)
        listOf("ALL") + prefixes
    }

    val filteredVoices = remember(availableVoices, selectedLocaleFilter) {
        if (selectedLocaleFilter == "ALL") availableVoices
        else availableVoices.filter {
            it.localeTag.substringBefore('-').uppercase(Locale.ROOT) == selectedLocaleFilter
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_voice_matrix)
    } else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Acoustic Matrix Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.2f)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_voice_matrix,
                        contentDescription = stringResource(R.string.cd_voice_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianVoid.copy(alpha = 0.90f),
                                        ObsidianVoid.copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.voices_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = StarlightText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.voices_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MistSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = CircleShape,
                            color = activePersona.accentColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, activePersona.accentColor.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "ACTIVE • ${activePersona.shortName.uppercase(Locale.ROOT)} • AARAV STYLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = StarlightText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.voices_personas_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan
                )
            }

            // 6 AI Personas (2 per row)
            items(VoicePersona.entries.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { persona ->
                        val isSelected = persona.id == activePersona.id
                        GlassHudCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("persona_card_${persona.id}")
                                .clickable { viewModel.selectPersona(persona, previewSpeak = true) },
                            borderColor = if (isSelected) persona.accentColor else HudBorderSubtle,
                            backgroundColor = if (isSelected) persona.accentColor.copy(alpha = 0.14f) else GlassElevated.copy(alpha = 0.72f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(persona.accentColor)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = persona.accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = persona.shortName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = StarlightText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = persona.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = persona.accentTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = persona.accentColor
                                )
                            }
                        }
                    }
                }
            }

            // Vocal Calibration Card
            item {
                Text(
                    text = stringResource(R.string.voices_tuning_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            item {
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.voices_rate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StarlightText
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", settings.speechRate),
                                style = MaterialTheme.typography.labelLarge,
                                color = activePersona.accentColor
                            )
                        }
                        Slider(
                            value = settings.speechRate,
                            onValueChange = { viewModel.setSpeechRate(it) },
                            valueRange = 0.5f..1.8f,
                            colors = SliderDefaults.colors(
                                thumbColor = activePersona.accentColor,
                                activeTrackColor = activePersona.accentColor
                            ),
                            modifier = Modifier.testTag("speech_rate_slider")
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.voices_pitch),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StarlightText
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", settings.speechPitch),
                                style = MaterialTheme.typography.labelLarge,
                                color = activePersona.accentColor
                            )
                        }
                        Slider(
                            value = settings.speechPitch,
                            onValueChange = { viewModel.setSpeechPitch(it) },
                            valueRange = 0.5f..1.6f,
                            colors = SliderDefaults.colors(
                                thumbColor = activePersona.accentColor,
                                activeTrackColor = activePersona.accentColor
                            ),
                            modifier = Modifier.testTag("speech_pitch_slider")
                        )

                        HorizontalDivider(color = HudBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.voices_auto_speak),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StarlightText
                            )
                            Switch(
                                checked = settings.autoSpeak,
                                onCheckedChange = { viewModel.setAutoSpeak(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = activePersona.accentColor
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.voices_sfx),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StarlightText
                            )
                            Switch(
                                checked = settings.sfxEnabled,
                                onCheckedChange = { viewModel.setSfxEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = activePersona.accentColor
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.testActiveVoice() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = activePersona.accentColor,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_voice_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.action_test_voice),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.openSystemTtsSettings() },
                            border = BorderStroke(1.dp, HudBorderSubtle),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("tts_settings_button")
                        ) {
                            Text(
                                text = "Get Studio HD Voices (System TTS)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StarlightText
                            )
                        }
                    }
                }
            }

            // Installed System TTS Voices Browser
            item {
                Text(
                    text = "${stringResource(R.string.voices_system_header)} (${availableVoices.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (localeOptions.size > 2) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        localeOptions.forEach { loc ->
                            val selected = loc == selectedLocaleFilter
                            Surface(
                                shape = CircleShape,
                                color = if (selected) activePersona.accentColor.copy(alpha = 0.2f) else GlassElevated,
                                border = BorderStroke(1.dp, if (selected) activePersona.accentColor else HudBorderSubtle),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { selectedLocaleFilter = loc }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (loc == "ALL") stringResource(R.string.voices_all_locales) else loc,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) activePersona.accentColor else StarlightText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Auto-select option
            item {
                val isAuto = settings.selectedVoiceId.isBlank()
                GlassHudCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectVoiceId("") },
                    borderColor = if (isAuto) activePersona.accentColor else HudBorderSubtle
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isAuto) activePersona.accentColor else MistSecondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.voices_system_default),
                                style = MaterialTheme.typography.titleMedium,
                                color = StarlightText
                            )
                            Text(
                                text = "Automatically picks the closest match for ${activePersona.codeName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSecondary
                            )
                        }
                        if (isAuto) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active",
                                tint = activePersona.accentColor
                            )
                        }
                    }
                }
            }

            if (filteredVoices.isEmpty()) {
                item {
                    GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = MistSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.voices_no_engines),
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredVoices.take(60), key = { it.id }) { voice ->
                    val isSelected = settings.selectedVoiceId == voice.id
                    GlassHudCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectVoiceId(voice.id) },
                        borderColor = if (isSelected) activePersona.accentColor else HudBorderSubtle
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StarlightText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${voice.languageLabel} • ${voice.qualityLabel}" +
                                        if (voice.requiresNetwork) " • Cloud" else " • Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected voice",
                                    tint = activePersona.accentColor
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
