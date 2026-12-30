package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LogEntry
import com.example.data.VoicePersona
import com.example.ui.JarvisViewModel
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CoralFault
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter { ALL, PINNED, NOTES }

@Composable
fun LogScreen(
    viewModel: JarvisViewModel,
    onOpenCore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    var selectedEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }

    val timeFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    val selectedEntry = remember(logs, selectedEntryId) {
        selectedEntryId?.let { id -> logs.firstOrNull { it.id == id } }
    }

    val filteredLogs = remember(logs, searchQuery, filter) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        logs.filter { entry ->
            val matchFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.PINNED -> entry.isPinned
                LogFilter.NOTES -> entry.isNote
            }
            val matchQuery = q.isEmpty() ||
                entry.userPrompt.lowercase(Locale.ROOT).contains(q) ||
                entry.assistantReply.lowercase(Locale.ROOT).contains(q)
            matchFilter && matchQuery
        }
    }

    BackHandler(enabled = selectedEntry != null) {
        selectedEntryId = null
    }

    AnimatedContent(
        targetState = selectedEntry,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "chat_history_transition",
        modifier = modifier.fillMaxSize()
    ) { opened ->
        if (opened != null) {
            FullChatDetailView(
                entry = opened,
                timestampText = timeFmt.format(Date(opened.timestamp)),
                onBack = { selectedEntryId = null },
                onContinueInCore = {
                    viewModel.loadChatEntry(opened)
                    selectedEntryId = null
                    onOpenCore()
                },
                onSpeak = { viewModel.speakText(opened.assistantReply, opened.personaId) },
                onTogglePin = { viewModel.togglePin(opened) },
                onCopy = { viewModel.copyToClipboard(opened.assistantReply) },
                onShare = { viewModel.shareText(opened.assistantReply) },
                onDelete = {
                    viewModel.deleteEntry(opened)
                    selectedEntryId = null
                }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        viewModel.resetSession()
                                        onOpenCore()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_new_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddComment,
                                        contentDescription = null,
                                        tint = ArcCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("New Chat", color = ArcCyan, style = MaterialTheme.typography.titleSmall)
                                }
                                if (logs.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = { viewModel.summarizeLog() },
                                            enabled = !uiState.isSummarizing,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("summarize_log_button")
                                        ) {
                                            if (uiState.isSummarizing) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = ArcCyan
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = ArcCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.log_summarize), color = ArcCyan)
                                        }
                                        IconButton(
                                            onClick = { showClearDialog = true },
                                            modifier = Modifier.testTag("clear_log_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.log_clear_all),
                                                tint = MistSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Optional AI Summary Card
                        item {
                            AnimatedVisibility(visible = uiState.summaryText != null) {
                                uiState.summaryText?.let { summary ->
                                    GlassHudCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        borderColor = AmberTactical.copy(alpha = 0.55f)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "CHAT SUMMARY",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = AmberTactical
                                                )
                                                IconButton(onClick = { viewModel.dismissSummary() }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Dismiss summary",
                                                        tint = MistSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = summary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = StarlightText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Search bar
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.log_search_hint),
                                        color = MistSecondary.copy(alpha = 0.72f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MistSecondary
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = StarlightText),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ArcCyan,
                                    unfocusedBorderColor = HudBorder,
                                    focusedContainerColor = GlassElevated.copy(alpha = 0.7f),
                                    unfocusedContainerColor = GlassElevated.copy(alpha = 0.55f),
                                    cursorColor = ArcCyan
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("log_search_input")
                            )
                        }

                        // Filter chips
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    LogFilter.ALL to stringResource(R.string.log_filter_all),
                                    LogFilter.PINNED to stringResource(R.string.log_filter_pinned),
                                    LogFilter.NOTES to stringResource(R.string.log_filter_notes)
                                ).forEach { (f, label) ->
                                    val selected = filter == f
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) ArcCyan.copy(alpha = 0.18f) else GlassElevated,
                                        border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorderSubtle),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable { filter = f }
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) ArcCyan else StarlightText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredLogs.isEmpty()) {
                            item {
                                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = MistSecondary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = stringResource(R.string.log_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StarlightText,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.log_empty_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MistSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            // ChatGPT-style clean single-line title list
                            item {
                                GlassHudCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    borderColor = HudBorderSubtle
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        filteredLogs.forEachIndexed { index, entry ->
                                            ChatTitleRow(
                                                entry = entry,
                                                onClick = { selectedEntryId = entry.id }
                                            )
                                            if (index < filteredLogs.lastIndex) {
                                                HorizontalDivider(
                                                    color = HudBorderSubtle,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                FloatingActionButton(
                    onClick = { showAddNoteDialog = true },
                    containerColor = ArcCyan,
                    contentColor = ObsidianVoid,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .testTag("add_note_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.log_add_note)
                    )
                }
            }
        }
    }

    if (showAddNoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            containerColor = GlassElevated,
            title = {
                Text(stringResource(R.string.dialog_note_title), color = StarlightText)
            },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text(stringResource(R.string.dialog_note_hint)) },
                    minLines = 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = StarlightText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudBorder,
                        cursorColor = ArcCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addManualNote(noteDraft)
                        noteDraft = ""
                        showAddNoteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = ObsidianVoid)
                ) {
                    Text(stringResource(R.string.dialog_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel), color = MistSecondary)
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = GlassElevated,
            title = { Text(stringResource(R.string.dialog_clear_title), color = StarlightText) },
            text = { Text(stringResource(R.string.dialog_clear_body), color = MistSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearUnpinnedLogs()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralFault, contentColor = ObsidianVoid)
                ) {
                    Text(stringResource(R.string.dialog_confirm_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel), color = MistSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChatTitleRow(
    entry: LogEntry,
    onClick: () -> Unit
) {
    val title = remember(entry.isNote, entry.userPrompt, entry.assistantReply) {
        val raw = if (entry.isNote) entry.assistantReply else entry.userPrompt
        raw.replace(Regex("\\s+"), " ").trim().ifBlank { "Untitled Chat" }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("chat_title_row_${entry.id}")
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = when {
                entry.isPinned -> Icons.Rounded.PushPin
                entry.isNote -> Icons.Outlined.StickyNote2
                else -> Icons.Outlined.ChatBubbleOutline
            },
            contentDescription = null,
            tint = if (entry.isPinned) AmberTactical else MistSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = StarlightText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open chat",
            tint = MistSecondary.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun FullChatDetailView(
    entry: LogEntry,
    timestampText: String,
    onBack: () -> Unit,
    onContinueInCore: () -> Unit,
    onSpeak: () -> Unit,
    onTogglePin: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val persona = remember(entry.personaId) { VoicePersona.fromId(entry.personaId) }
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top detail bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Chat History",
                            tint = StarlightText
                        )
                    }
                    Column {
                        Text(
                            text = persona.shortName,
                            style = MaterialTheme.typography.titleMedium,
                            color = persona.accentColor
                        )
                        Text(
                            text = timestampText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MistSecondary
                        )
                    }
                }
                Row {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (entry.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.action_pin),
                            tint = if (entry.isPinned) AmberTactical else MistSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MistSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Full conversation body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!entry.isNote && entry.userPrompt.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                            color = persona.accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, persona.accentColor.copy(alpha = 0.45f)),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            Text(
                                text = entry.userPrompt,
                                style = MaterialTheme.typography.bodyLarge,
                                color = StarlightText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                GlassHudCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = HudBorderSubtle
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (entry.isNote) "SAVED NOTE" else persona.codeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = persona.accentColor
                            )
                            entry.actionLabel?.let { label ->
                                Text(
                                    text = label.uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberTactical
                                )
                            }
                        }
                        Text(
                            text = entry.assistantReply,
                            style = MaterialTheme.typography.bodyLarge,
                            color = StarlightText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = onSpeak) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.action_speak),
                                    tint = persona.accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onCopy) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.action_copy),
                                    tint = MistSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(onClick = onShare) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    tint = MistSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom action row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    border = BorderStroke(1.dp, HudBorderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Back", color = StarlightText)
                }
                Button(
                    onClick = onContinueInCore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = persona.accentColor,
                        contentColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("continue_chat_button")
                ) {
                    Text("Continue Chat")
                }
            }
        }
    }
}
