package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DefaultProtocols
import com.example.data.DeviceAction
import com.example.ui.JarvisViewModel
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CobaltTelemetry
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText

@Composable
fun ProtocolsScreen(
    viewModel: JarvisViewModel,
    onRunAndShowCore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshTelemetry()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.protocols_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = StarlightText
                    )
                    Text(
                        text = stringResource(R.string.protocols_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MistSecondary
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.protocols_controls_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan
                )
            }

            // Hardware Controls Card (Torch + Media Volume + Settings)
            item {
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (telemetry.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                    contentDescription = stringResource(R.string.protocol_torch),
                                    tint = if (telemetry.isTorchOn) AmberTactical else MistSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.protocol_torch),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StarlightText
                                    )
                                    Text(
                                        text = when {
                                            !telemetry.hasTorch -> stringResource(R.string.protocol_torch_unavailable)
                                            telemetry.isTorchOn -> "Active"
                                            else -> "Off"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (telemetry.isTorchOn) AmberTactical else MistSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = telemetry.isTorchOn,
                                enabled = telemetry.hasTorch,
                                onCheckedChange = { viewModel.setTorch(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = AmberTactical
                                ),
                                modifier = Modifier.testTag("torch_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = ArcCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.protocol_volume),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StarlightText
                                )
                            }
                            Text(
                                text = "${telemetry.volumePercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = ArcCyan
                            )
                        }
                        Slider(
                            value = telemetry.volumePercent.toFloat(),
                            onValueChange = { viewModel.setVolumePercent(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = ArcCyan,
                                activeTrackColor = ArcCyan
                            ),
                            modifier = Modifier.testTag("volume_slider")
                        )
                    }
                }
            }

            // Smart Action Tiles
            item {
                Text(
                    text = stringResource(R.string.protocols_utilities_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_youtube),
                            icon = Icons.Rounded.PlayCircle,
                            tint = com.example.ui.theme.CoralFault,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.OpenYouTube("")) },
                            modifier = Modifier.weight(1f)
                        )
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_photos),
                            icon = Icons.Rounded.PhotoLibrary,
                            tint = ArcCyan,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.OpenPhotos) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_timer_5),
                            icon = Icons.Rounded.Timer,
                            tint = EmeraldOnline,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.SetTimer(5, "Jarvis Timer")) },
                            modifier = Modifier.weight(1f)
                        )
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_alarm),
                            icon = Icons.Rounded.Alarm,
                            tint = AmberTactical,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.SetAlarm(7, 30, "Jarvis Alarm")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_search),
                            icon = Icons.Rounded.Search,
                            tint = ArcCyan,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.WebSearch("latest technology news")) },
                            modifier = Modifier.weight(1f)
                        )
                        UtilityActionCard(
                            title = stringResource(R.string.protocol_dial),
                            icon = Icons.Rounded.Call,
                            tint = CobaltTelemetry,
                            onClick = { viewModel.triggerQuickAction(DeviceAction.OpenDialer("")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    UtilityActionCard(
                        title = "System Settings",
                        icon = Icons.Rounded.Settings,
                        tint = MistSecondary,
                        onClick = { viewModel.triggerQuickAction(DeviceAction.OpenSettings) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // AI Routines Library
            item {
                Text(
                    text = stringResource(R.string.protocols_routines_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(DefaultProtocols, key = { it.id }) { protocol ->
                GlassHudCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("protocol_card_${protocol.id}")
                        .clickable {
                            viewModel.runProtocol(protocol)
                            onRunAndShowCore()
                        },
                    borderColor = protocol.accentColor.copy(alpha = 0.36f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = protocol.accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = protocol.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = StarlightText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = protocol.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSecondary
                            )
                        }
                        Text(
                            text = "RUN",
                            style = MaterialTheme.typography.labelMedium,
                            color = protocol.accentColor
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun UtilityActionCard(
    title: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassHudCard(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick),
        borderColor = HudBorderSubtle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StarlightText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
