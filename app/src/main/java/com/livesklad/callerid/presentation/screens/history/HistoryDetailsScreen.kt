package com.livesklad.callerid.presentation.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.card.CallCardView
import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.HistoryResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailsScreen(
    onBack: () -> Unit,
    viewModel: HistoryDetailsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val entry = state.entry

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_details_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            entry == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.history_details_entry_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                HistoryDetailsContent(
                    entry = entry,
                    viewModelState = state,
                    modifier = Modifier.padding(paddingValues)
                )
            }
        }
    }
}

@Composable
private fun HistoryDetailsContent(
    entry: CallHistoryEntry,
    viewModelState: HistoryDetailsUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CallMetadataCard(entry)

        when {
            viewModelState.content != null -> {
                key(viewModelState.content, viewModelState.cardOptions) {
                    AndroidView(
                        factory = { context ->
                            CallCardView(
                                context = context,
                                content = viewModelState.content,
                                options = viewModelState.cardOptions,
                                showCloseButton = false
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    )
                }
            }

            entry.result == HistoryResult.FOUND -> {
                MissingDetailsCard(entry)
            }

            else -> {
                NoCardCard(entry)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CallMetadataCard(entry: CallHistoryEntry) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = formatTimestamp(entry.timestamp),
                style = MaterialTheme.typography.titleMedium
            )
            if (!entry.hidden) {
                SelectionContainer {
                    Text(
                        text = historyNumber(entry),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                Text(
                    text = historyNumber(entry),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Text(
                text = historyResultLabel(entry),
                style = MaterialTheme.typography.labelLarge,
                color = resultColor(entry)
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
private fun resultColor(entry: CallHistoryEntry) = when (entry.result) {
    HistoryResult.FOUND -> MaterialTheme.colorScheme.secondary
    HistoryResult.ERROR -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
