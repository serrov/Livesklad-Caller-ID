package com.livesklad.callerid.presentation.screens.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.card.CallCardContent
import com.livesklad.callerid.calls.card.CallCardOrder
import com.livesklad.callerid.calls.card.CallCardView
import com.livesklad.callerid.calls.card.CardVerticalLayout
import com.livesklad.callerid.domain.model.PaymentKind
import kotlin.math.roundToInt

@Composable
fun CardPreviewScreen(
    onBack: () -> Unit,
    viewModel: CardPreviewViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val density = LocalDensity.current

    var previewLocked by remember { mutableStateOf(false) }
    var closedScenario by remember { mutableStateOf(false) }
    val fractionState = remember {
        mutableFloatStateOf(
            state.cardVerticalFraction.coerceIn(0f, CardVerticalLayout.MAX_FRACTION)
        )
    }
    var containerHeight by remember { mutableIntStateOf(0) }
    var cardHeight by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.cardVerticalFraction) {
        fractionState.floatValue = state.cardVerticalFraction
            .coerceIn(0f, CardVerticalLayout.MAX_FRACTION)
    }

    val fraction = fractionState.floatValue
    val maxOffset = (containerHeight - cardHeight).coerceAtLeast(0)
    val headerPx = with(density) { 52.dp.roundToPx() }
    val dragHeightPx = (cardHeight - headerPx).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF7A4A3A),
                        Color(0xFF2E5B57)
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.background(
                        color = Color(0x66000000),
                        shape = RoundedCornerShape(16.dp)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_back),
                        color = Color.White
                    )
                }
                TextButton(
                    onClick = { closedScenario = !closedScenario },
                    modifier = Modifier.background(
                        color = if (closedScenario) {
                            Color(0xFF3E6B4F)
                        } else {
                            Color(0x66000000)
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preview_closed_scenario),
                        color = if (closedScenario) Color(0xFF9CF8BC) else Color.White
                    )
                }
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.background(
                        color = Color(0x66000000),
                        shape = RoundedCornerShape(16.dp)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preview_done_action),
                        color = Color(0xFF9CF8BC)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { containerHeight = it.height }
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .background(
                            color = Color(0x66000000),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.settings_card_position_value,
                                (fraction * 100f).roundToInt()
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = stringResource(R.string.preview_privacy_short),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = previewLocked,
                        onCheckedChange = { previewLocked = it }
                    )
                }

                key(previewLocked, closedScenario, state.options) {
                    AndroidView(
                        factory = { ctx ->
                            CallCardView(
                                context = ctx,
                                content = sampleContent(
                                    previewLocked,
                                    closedScenario,
                                    state.options.showClosedOrders
                                ),
                                options = state.options,
                                showCloseButton = true,
                                onClose = onBack
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .wrapContentHeight()
                            .offset {
                                IntOffset(
                                    0,
                                    (fractionState.floatValue * maxOffset).roundToInt()
                                )
                            }
                            .onSizeChanged { cardHeight = it.height }
                    )
                }

                // Перетаскивание за тело карточки; шапка с «×» остаётся кликабельной.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset {
                            IntOffset(
                                0,
                                (fractionState.floatValue * maxOffset).roundToInt() +
                                    headerPx
                            )
                        }
                        .height(with(density) { dragHeightPx.toDp() })
                        .pointerInput(maxOffset, dragHeightPx) {
                            if (maxOffset <= 0 || dragHeightPx <= 0) return@pointerInput
                            detectDragGestures(
                                onDragEnd = {
                                    viewModel.setCardVerticalFraction(
                                        fractionState.floatValue
                                    )
                                },
                                onDragCancel = {
                                    viewModel.setCardVerticalFraction(
                                        fractionState.floatValue
                                    )
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                fractionState.floatValue = (
                                    fractionState.floatValue +
                                        dragAmount.y / maxOffset
                                    ).coerceIn(0f, CardVerticalLayout.MAX_FRACTION)
                            }
                        }
                )
            }
        }
    }
}

private fun sampleContent(
    privacyHidden: Boolean,
    closedScenario: Boolean,
    showClosedOrders: Boolean
): CallCardContent {
    if (privacyHidden) {
        return CallCardContent(
            customerName = null,
            orders = emptyList(),
            hiddenOrdersCount = 0,
            totalOrdersCount = 0,
            fromCache = false,
            isStale = false,
            privacyHidden = true
        )
    }

    if (closedScenario) {
        return CallCardContent(
            customerName = "Иванов Иван",
            orders = emptyList(),
            hiddenOrdersCount = 0,
            totalOrdersCount = 0,
            fromCache = false,
            isStale = false,
            privacyHidden = false,
            activeOrdersTotal = 0,
            closedOrdersCount = if (showClosedOrders) 3 else 0,
            lastClosedOrder = if (showClosedOrders) {
                CallCardOrder(
                    number = "12340",
                    statusName = "Выдан",
                    statusColor = "#8C9597",
                    device = "Samsung Galaxy S9",
                    paymentText = "Оплачен",
                    paymentKind = PaymentKind.PAID,
                    problem = "Замена экрана",
                    masterName = "Петров Пётр",
                    shopName = "Мастерская на Ленина",
                    serialNumber = "SN-123456",
                    isUrgent = false,
                    ageText = null
                )
            } else {
                null
            },
            lastClosedText = if (showClosedOrders) {
                "Закрыт: 12.11.2026 · 20 дней назад"
            } else {
                null
            }
        )
    }

    return CallCardContent(
        customerName = "Иванов Иван",
        orders = listOf(
            CallCardOrder(
                number = "12345",
                statusName = "Готов",
                statusColor = "#00B86A",
                device = "Samsung Galaxy S9",
                paymentText = "К оплате: 1 000 ₽",
                paymentKind = PaymentKind.REMAINING,
                problem = "Не заряжается, повреждён разъём",
                masterName = "Петров Пётр",
                shopName = "Мастерская на Ленина",
                serialNumber = "SN-123456",
                isUrgent = true,
                ageText = "3 дня в работе"
            ),
            CallCardOrder(
                number = "12346",
                statusName = "В работе",
                statusColor = "#1A5FB4",
                device = "Xiaomi 13T",
                paymentText = "Оплачен",
                paymentKind = PaymentKind.PAID,
                problem = "Замена экрана",
                masterName = "Сидоров Иван",
                shopName = "Мастерская на Мира",
                serialNumber = "SN-987654",
                isUrgent = false,
                ageText = "1 день в работе"
            )
        ),
        hiddenOrdersCount = 0,
        totalOrdersCount = 2,
        fromCache = false,
        isStale = false,
        privacyHidden = false
    )
}
