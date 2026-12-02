package com.livesklad.callerid.presentation.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.settings.AppSettingsStore
import com.livesklad.callerid.settings.CardDisplayOptions

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardSettingsScreen(
    onBack: () -> Unit,
    onOpenPreview: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshStatuses()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.card_settings_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_card_section),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.card_settings_preview_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onOpenPreview) {
                        Text(stringResource(R.string.settings_card_preview))
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_card_display),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppSettingsStore.CARD_DISPLAY_OPTIONS.forEach { seconds ->
                            FilterChip(
                                selected = state.cardDisplaySeconds == seconds,
                                onClick = { viewModel.setCardDisplaySeconds(seconds) },
                                label = {
                                    Text(
                                        if (seconds == 0) {
                                            stringResource(
                                                R.string.settings_card_display_immediate
                                            )
                                        } else {
                                            stringResource(
                                                R.string.settings_card_display_seconds,
                                                seconds
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_card_display_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.card_settings_fields_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )

            OptionsGroup(
                title = stringResource(R.string.card_settings_group_order),
                options = ORDER_OPTIONS,
                current = state.cardDisplayOptions,
                onUpdate = viewModel::updateCardDisplayOptions
            )

            OptionsGroup(
                title = stringResource(R.string.card_settings_group_extra),
                options = EXTRA_OPTIONS,
                current = state.cardDisplayOptions,
                onUpdate = viewModel::updateCardDisplayOptions
            )

            OptionsGroup(
                title = stringResource(R.string.card_settings_group_appearance),
                options = APPEARANCE_OPTIONS,
                current = state.cardDisplayOptions,
                onUpdate = viewModel::updateCardDisplayOptions
            )

            OptionsGroup(
                title = stringResource(R.string.card_settings_group_orders),
                options = ORDER_LIST_OPTIONS,
                current = state.cardDisplayOptions,
                onUpdate = viewModel::updateCardDisplayOptions
            ) {
                MaxOrdersSetting(
                    current = state.cardDisplayOptions,
                    onUpdate = viewModel::updateCardDisplayOptions
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun OptionsGroup(
    title: String,
    options: List<CardOption>,
    current: CardDisplayOptions,
    onUpdate: ((CardDisplayOptions) -> CardDisplayOptions) -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                options.forEachIndexed { index, option ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    OptionSwitch(
                        title = stringResource(option.titleRes),
                        checked = option.read(current),
                        onCheckedChange = { checked ->
                            onUpdate { options -> option.update(options, checked) }
                        }
                    )
                }
                footer?.invoke()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaxOrdersSetting(
    current: CardDisplayOptions,
    onUpdate: ((CardDisplayOptions) -> CardDisplayOptions) -> Unit
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    Column(
        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.card_settings_max_orders),
            style = MaterialTheme.typography.bodyLarge
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1, 2, 3).forEach { count ->
                FilterChip(
                    selected = current.maxOrders == count,
                    onClick = {
                        onUpdate { options -> options.copy(maxOrders = count) }
                    },
                    label = { Text("$count") }
                )
            }
        }
    }
}

@Composable
private fun OptionSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private data class CardOption(
    @StringRes val titleRes: Int,
    val read: (CardDisplayOptions) -> Boolean,
    val update: (CardDisplayOptions, Boolean) -> CardDisplayOptions
)

private val ORDER_OPTIONS = listOf(
    CardOption(
        R.string.card_settings_show_status,
        { it.showStatus },
        { options, value -> options.copy(showStatus = value) }
    ),
    CardOption(
        R.string.card_settings_show_order_number,
        { it.showOrderNumber },
        { options, value -> options.copy(showOrderNumber = value) }
    ),
    CardOption(
        R.string.card_settings_show_device,
        { it.showDevice },
        { options, value -> options.copy(showDevice = value) }
    ),
    CardOption(
        R.string.card_settings_show_payment,
        { it.showPayment },
        { options, value -> options.copy(showPayment = value) }
    ),
    CardOption(
        R.string.card_settings_show_master,
        { it.showMaster },
        { options, value -> options.copy(showMaster = value) }
    ),
    CardOption(
        R.string.card_settings_show_problem,
        { it.showProblem },
        { options, value -> options.copy(showProblem = value) }
    )
)

private val EXTRA_OPTIONS = listOf(
    CardOption(
        R.string.card_settings_show_shop,
        { it.showShop },
        { options, value -> options.copy(showShop = value) }
    ),
    CardOption(
        R.string.card_settings_show_serial,
        { it.showSerial },
        { options, value -> options.copy(showSerial = value) }
    ),
    CardOption(
        R.string.card_settings_show_age,
        { it.showAge },
        { options, value -> options.copy(showAge = value) }
    ),
    CardOption(
        R.string.card_settings_show_urgent,
        { it.showUrgent },
        { options, value -> options.copy(showUrgent = value) }
    ),
    CardOption(
        R.string.card_settings_show_cache,
        { it.showCacheMarker },
        { options, value -> options.copy(showCacheMarker = value) }
    )
)

private val APPEARANCE_OPTIONS = listOf(
    CardOption(
        R.string.card_settings_show_header,
        { it.showHeader },
        { options, value -> options.copy(showHeader = value) }
    ),
    CardOption(
        R.string.card_settings_show_copy,
        { it.showCopyButton },
        { options, value -> options.copy(showCopyButton = value) }
    ),
    CardOption(
        R.string.card_settings_show_order_count,
        { it.showOrderCount },
        { options, value -> options.copy(showOrderCount = value) }
    ),
    CardOption(
        R.string.card_settings_compact,
        { it.compact },
        { options, value -> options.copy(compact = value) }
    )
)

private val ORDER_LIST_OPTIONS = listOf(
    CardOption(
        R.string.card_settings_show_closed,
        { it.showClosedOrders },
        { options, value -> options.copy(showClosedOrders = value) }
    ),
    CardOption(
        R.string.card_settings_only_with_debt,
        { it.onlyWithDebt },
        { options, value -> options.copy(onlyWithDebt = value) }
    )
)
