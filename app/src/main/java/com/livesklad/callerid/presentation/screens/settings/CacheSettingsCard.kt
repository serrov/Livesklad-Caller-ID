package com.livesklad.callerid.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.livesklad.callerid.R
import com.livesklad.callerid.settings.AppSettingsStore

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CacheSettingsCard(
    state: SettingsUiState,
    onPositiveTtl: (Int) -> Unit,
    onNegativeTtl: (Int) -> Unit,
    onClear: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.settings_cache_section),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_cache_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_cache_positive_ttl),
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppSettingsStore.POSITIVE_TTL_OPTIONS.forEach { minutes ->
                    FilterChip(
                        selected = state.positiveTtlMinutes == minutes,
                        onClick = { onPositiveTtl(minutes) },
                        label = {
                            Text(
                                stringResource(R.string.settings_cache_minutes, minutes)
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_cache_negative_ttl),
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppSettingsStore.NEGATIVE_TTL_OPTIONS.forEach { minutes ->
                    FilterChip(
                        selected = state.negativeTtlMinutes == minutes,
                        onClick = { onNegativeTtl(minutes) },
                        label = {
                            Text(
                                stringResource(R.string.settings_cache_minutes, minutes)
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_cache_ttl_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = onClear,
                enabled = !state.isClearingCache
            ) {
                Text(
                    if (state.isClearingCache) {
                        "Очистка…"
                    } else {
                        stringResource(R.string.action_clear_cache)
                    }
                )
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
