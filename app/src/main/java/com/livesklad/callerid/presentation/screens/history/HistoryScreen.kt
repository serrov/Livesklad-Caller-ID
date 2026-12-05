package com.livesklad.callerid.presentation.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.card.CallCardContentBuilder
import com.livesklad.callerid.calls.card.CallCardView
import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import com.livesklad.callerid.calls.history.HistoryResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showClearDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (state.entries.isNotEmpty()) {
                        TextButton(onClick = { showClearDialog = true }) {
                            Text(stringResource(R.string.history_clear))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
        ) {
            HistorySettingsCard(
                enabled = state.historyEnabled,
                onEnabledChange = viewModel::setHistoryEnabled
            )

            if (state.entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.historyEnabled) {
                            stringResource(R.string.history_empty)
                        } else {
                            stringResource(R.string.history_disabled_empty)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(state.entries, key = { it.id }) { entry ->
                        HistoryEntryItem(
                            entry = entry,
                            state = state,
                            onLoadDetails = viewModel::loadDetails,
                            onToggleExpanded = viewModel::toggleExpanded
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearHistory()
                    }
                ) {
                    Text(stringResource(R.string.history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }
}

@Composable
private fun HistoryEntryItem(
    entry: CallHistoryEntry,
    state: HistoryUiState,
    onLoadDetails: (CallHistoryEntry) -> Unit,
    onToggleExpanded: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryMetaRow(entry)

        if (entry.result == HistoryResult.FOUND) {
            FoundHistoryCard(
                entry = entry,
                state = state,
                onLoadDetails = onLoadDetails,
                onToggleExpanded = onToggleExpanded
            )
        } else {
            NoCardCard(entry)
        }
    }
}

@Composable
private fun HistoryMetaRow(entry: CallHistoryEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTimestamp(entry.timestamp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = historyResultLabel(entry),
                style = MaterialTheme.typography.labelMedium,
                color = resultColor(entry)
            )
        }
        if (!entry.hidden) {
            SelectionContainer {
                Text(
                    text = historyNumber(entry),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = historyNumber(entry),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FoundHistoryCard(
    entry: CallHistoryEntry,
    state: HistoryUiState,
    onLoadDetails: (CallHistoryEntry) -> Unit,
    onToggleExpanded: (Long) -> Unit
) {
    LaunchedEffect(entry.id, entry.hasDetails) {
        onLoadDetails(entry)
    }

    val detailsLoaded = state.detailsByEntryId.containsKey(entry.id)
    val snapshot = state.detailsByEntryId[entry.id]

    when {
        !entry.hasDetails -> MissingDetailsCard(entry)

        !detailsLoaded || entry.id in state.loadingDetails -> LoadingCard()

        snapshot == null -> MissingDetailsCard(entry)

        else -> {
            HistoryCallCard(
                entry = entry,
                snapshot = snapshot,
                state = state,
                onToggleExpanded = onToggleExpanded
            )
        }
    }
}

@Composable
private fun HistoryCallCard(
    entry: CallHistoryEntry,
    snapshot: CallHistorySnapshot,
    state: HistoryUiState,
    onToggleExpanded: (Long) -> Unit
) {
    val expanded = state.expandedEntryId == entry.id
    val content = CallCardContentBuilder.buildFromSnapshot(
        customerName = entry.customerName,
        snapshot = snapshot,
        options = state.cardOptions,
        maxVisibleOrders = if (expanded) null else 1
    ) ?: return MissingDetailsCard(entry)

    if (expanded && content.totalOrdersCount > 1) {
        TextButton(
            onClick = { onToggleExpanded(entry.id) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.history_collapse_orders))
        }
    }

    key(entry.id, snapshot, state.cardOptions, expanded) {
        AndroidView(
            factory = { context ->
                CallCardView(
                    context = context,
                    content = content,
                    options = state.cardOptions,
                    showCloseButton = false
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        )
    }

    if (!expanded && content.totalOrdersCount > 1) {
        TextButton(
            onClick = { onToggleExpanded(entry.id) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                pluralStringResource(
                    R.plurals.history_show_more_orders,
                    content.totalOrdersCount - 1,
                    content.totalOrdersCount - 1
                )
            )
        }
    }
}

@Composable
private fun LoadingCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.history_loading_card),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MissingDetailsCard(entry: CallHistoryEntry) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = historyTitle(entry),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.history_details_missing_title),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(
                    R.string.history_details_missing_description,
                    entry.ordersCount
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NoCardCard(entry: CallHistoryEntry) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = historyTitle(entry),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.history_details_no_card),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HistorySettingsCard(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_history_toggle),
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.settings_history_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange
            )
        }
    }
}

@Composable
private fun resultColor(entry: CallHistoryEntry) = when (entry.result) {
    HistoryResult.FOUND -> MaterialTheme.colorScheme.secondary
    HistoryResult.ERROR -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
internal fun historyTitle(entry: CallHistoryEntry): String = when {
    entry.hidden -> stringResource(R.string.history_hidden_number)
    entry.result == HistoryResult.FOUND ->
        entry.customerName ?: stringResource(R.string.history_result_found)
    entry.result == HistoryResult.NOT_FOUND ->
        stringResource(R.string.history_result_not_found)
    entry.result == HistoryResult.AMBIGUOUS ->
        stringResource(R.string.history_result_ambiguous)
    entry.result == HistoryResult.NOT_CONFIGURED ->
        stringResource(R.string.history_result_not_configured)
    entry.result == HistoryResult.INVALID ->
        stringResource(R.string.history_result_invalid)
    entry.result == HistoryResult.ERROR ->
        stringResource(R.string.history_result_error)
    else -> stringResource(R.string.history_result_unknown)
}

@Composable
internal fun historyResultLabel(entry: CallHistoryEntry): String = when (entry.result) {
    HistoryResult.FOUND -> stringResource(R.string.history_result_found)
    HistoryResult.NOT_FOUND -> stringResource(R.string.history_result_not_found)
    HistoryResult.AMBIGUOUS -> stringResource(R.string.history_result_ambiguous)
    HistoryResult.NOT_CONFIGURED -> stringResource(R.string.history_result_not_configured)
    HistoryResult.INVALID -> stringResource(R.string.history_result_invalid)
    HistoryResult.ERROR -> stringResource(R.string.history_result_error)
    HistoryResult.UNKNOWN -> stringResource(R.string.history_result_unknown)
}

@Composable
internal fun historyNumber(entry: CallHistoryEntry): String {
    if (entry.hidden) return stringResource(R.string.history_hidden_number)
    return entry.normalizedNumber ?: stringResource(R.string.history_unknown_number)
}

internal fun formatTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return try {
        DateTimeFormatter
            .ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru-RU"))
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(timestamp))
    } catch (_: Exception) {
        ""
    }
}
