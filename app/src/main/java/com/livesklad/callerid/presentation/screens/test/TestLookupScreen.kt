package com.livesklad.callerid.presentation.screens.test

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.LookupResult
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestLookupScreen(
    onBack: () -> Unit,
    viewModel: TestLookupViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Проверка номера") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Назад")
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
            OutlinedTextField(
                value = state.number,
                onValueChange = viewModel::onNumberChange,
                label = { Text("Номер телефона") },
                placeholder = { Text("+7 999 123-45-67") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = viewModel::search,
                enabled = !state.isSearching,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (state.isSearching) "Поиск…" else "Найти")
            }

            state.normalizedNumber?.let { normalized ->
                Text(
                    text = "Нормализованный номер: $normalized",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            when (val result = state.result) {
                null -> Unit

                is LookupResult.InvalidNumber -> ResultCard(
                    title = if (result.phone.isHidden) "Номер скрыт" else "Некорректный номер",
                    text = if (result.phone.isHidden) {
                        "Определить клиента по скрытому номеру нельзя."
                    } else {
                        "Проверьте номер и попробуйте снова."
                    }
                )

                is LookupResult.NotConfigured -> ResultCard(
                    title = "LiveSklad не настроен",
                    text = "Откройте настройки API и сохраните логин и пароль."
                )

                is LookupResult.NotFound -> ResultCard(
                    title = "Клиент не найден",
                    text = result.phone.e164 ?: result.phone.raw
                )

                is LookupResult.Ambiguous -> AmbiguousCard(result)

                is LookupResult.Found -> FoundCard(result)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ResultCard(title: String, text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AmbiguousCard(result: LookupResult.Ambiguous) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Найдено несколько клиентов",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = result.phone.e164 ?: result.phone.raw,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            result.candidates.forEach { customer ->
                CustomerRow(customer)
            }
        }
    }
}

@Composable
private fun FoundCard(result: LookupResult.Found) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = result.customer.name,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = result.customer.phones.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Активные заказы: ${result.orders.size}",
                style = MaterialTheme.typography.titleMedium
            )
            if (result.isStale) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Данные из кэша, могут быть устаревшими",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (result.fromCache) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Из кэша",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (result.orders.isEmpty()) {
        ResultCard(
            title = "Активных заказов нет",
            text = "У клиента нет заказов в активных статусах."
        )
    } else {
        result.orders.forEach { order ->
            OrderCard(order)
        }
    }
}

@Composable
private fun CustomerRow(customer: Customer) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = customer.name,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = customer.phones.joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OrderCard(order: Order) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelectionContainer {
                    Text(
                        text = order.number.ifBlank { "Без номера" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatusBadge(
                    name = order.statusName,
                    colorHex = order.statusColor
                )
            }

            Text(
                text = order.device,
                style = MaterialTheme.typography.bodyLarge
            )

            order.paymentText?.let { paymentText ->
                Text(
                    text = paymentText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = paymentColor(order.paymentKind)
                )
            }

            order.problem?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val date = formatDate(order.createdAt)
            if (date != null) {
                Text(
                    text = "Поступил: $date",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            order.shopName?.let { shop ->
                Text(
                    text = shop,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(name: String, colorHex: String?) {
    val background = remember(colorHex) { parseColor(colorHex) }
    val content = if (background.luminance() > 0.55f) Color.Black else Color.White

    Surface(
        color = background,
        contentColor = content,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = name,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun paymentColor(kind: PaymentKind): Color = when (kind) {
    PaymentKind.REMAINING -> MaterialTheme.colorScheme.error
    PaymentKind.PAID -> MaterialTheme.colorScheme.secondary
    PaymentKind.REFUND -> MaterialTheme.colorScheme.tertiary
    PaymentKind.NO_REPAIR,
    PaymentKind.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun parseColor(hex: String?): Color {
    if (hex.isNullOrBlank()) return Color(0xFF1A5FB4)
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF1A5FB4)
    }
}

private fun formatDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val instant = Instant.parse(iso)
        DateTimeFormatter
            .ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru-RU"))
            .withZone(ZoneId.systemDefault())
            .format(instant)
    } catch (_: Exception) {
        iso.take(10)
    }
}
