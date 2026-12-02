package com.livesklad.callerid.calls.card

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.net.Uri
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.livesklad.callerid.BuildConfig
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.MainActivity
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.calls.CallPhase
import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.domain.model.PaymentKind
import com.livesklad.callerid.settings.CardDisplayOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CallCardService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var collectionJob: Job? = null
    private var hideJob: Job? = null
    private var cardShown = false
    private var stopping = false

    private var dragController: OverlayDragController? = null
    private var lastContent: CallCardContent? = null
    private var lastOptions: CardDisplayOptions? = null
    private var pendingContent: CallCardContent? = null
    private var pendingOptions: CardDisplayOptions? = null

    private val coordinator
        get() = (application as CallerIdApplication).container.callDetectionCoordinator

    private val settingsStore
        get() = (application as CallerIdApplication).container.settingsStore

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (
            BuildConfig.DEBUG &&
            (action == ACTION_DEBUG_SHOW || action == ACTION_DEBUG_SHOW_CLOSED)
        ) {
            // Только для отладочной сборки: показать карточку без входящего звонка.
            startForeground(FGS_ID, buildLowServiceNotification())
            val content = if (action == ACTION_DEBUG_SHOW_CLOSED) {
                debugClosedContent()
            } else {
                debugContent()
            }
            showOverlay(
                content,
                hideDetails = false,
                options = settingsStore.cardDisplayOptions.value
            )
            return START_NOT_STICKY
        }

        if (action == ACTION_HIDE) {
            // Сервис мог быть запущен через startForegroundService — контракт нужно выполнить.
            startForeground(FGS_ID, buildLowServiceNotification())
            dismissAndStop("user")
            return START_NOT_STICKY
        }

        val initialState = coordinator.state.value
        if (!canShow(initialState)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(FGS_ID, buildLowServiceNotification())

        collectionJob?.cancel()
        collectionJob = scope.launch {
            coordinator.state.collect { state ->
                handleState(state)
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        collectionJob?.cancel()
        scope.cancel()
        removeOverlay()
        getSystemService(NotificationManager::class.java).cancel(CARD_NOTIFICATION_ID)
        stopForeground(true)
        super.onDestroy()
    }

    private fun handleState(state: CallDetectionState) {
        if (state.phase == CallPhase.ENDED) {
            if (cardShown && settingsStore.cardDisplaySeconds.value > 0) {
                scheduleHideAfterEnd()
            } else {
                dismissAndStop("phase_ended")
            }
            return
        }

        if (state.phase != CallPhase.RINGING) {
            dismissAndStop("phase_${state.phase.name.lowercase()}")
            return
        }

        if (state.lookupStatus != LookupStatus.FOUND) {
            dismissAndStop("lookup_${state.lookupStatus.name.lowercase()}")
            return
        }

        val locked = isLocked()
        val hideDetails = settingsStore.hideOnLockScreen.value && locked
        val options = settingsStore.cardDisplayOptions.value
        val content = CallCardContentBuilder.build(state, hideDetails, options) ?: return

        hideJob?.cancel()
        if (Settings.canDrawOverlays(this)) {
            showOverlay(content, hideDetails, options)
        } else {
            showNotification(content, hideDetails)
        }
    }

    private fun scheduleHideAfterEnd() {
        if (hideJob?.isActive == true) return
        val seconds = settingsStore.cardDisplaySeconds.value
        Log.d(TAG, "event=card_hold seconds=$seconds")
        hideJob = scope.launch {
            delay(seconds * 1000L)
            dismissAndStop("display_timeout")
        }
    }

    private fun canShow(state: CallDetectionState): Boolean =
        state.phase == CallPhase.RINGING &&
            state.lookupStatus == LookupStatus.FOUND &&
            state.customer != null

    private fun buildLowServiceNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_SERVICE_LOW)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle("LiveSklad")
            .setContentText("Проверка входящего звонка")
            .setContentIntent(mainPendingIntent())
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun buildCardNotification(content: CallCardContent): Notification {
        val title = if (content.privacyHidden) {
            "Входящий звонок"
        } else {
            content.customerName ?: "Клиент LiveSklad"
        }
        val body = notificationBody(content)

        return NotificationCompat.Builder(this, CHANNEL_CARD_HIGH)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(mainPendingIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                R.drawable.ic_notification_call,
                "Скрыть",
                hidePendingIntent()
            )
            .build()
    }

    private fun notificationBody(content: CallCardContent): String {
        if (content.privacyHidden) {
            return "Данные клиента скрыты на экране блокировки"
        }
        if (content.orders.isEmpty()) {
            val closed = content.lastClosedOrder ?: return "Активных заказов нет"
            val lines = mutableListOf(
                "Активных заказов нет",
                "Закрытых заказов: ${content.closedOrdersCount}",
                buildString {
                    append("№")
                    append(closed.number.ifBlank { "без номера" })
                    append(" · ")
                    append(closed.statusName)
                    if (closed.device.isNotBlank()) {
                        append(" · ")
                        append(closed.device)
                    }
                    closed.paymentText?.let { payment ->
                        append(" · ")
                        append(payment)
                    }
                }
            )
            content.lastClosedText?.let { lines += it }
            return lines.joinToString("\n")
        }

        val lines = content.orders.map { order ->
            buildString {
                append("№")
                append(order.number.ifBlank { "без номера" })
                append(" · ")
                append(order.statusName)
                if (order.device.isNotBlank()) {
                    append(" · ")
                    append(order.device)
                }
                order.paymentText?.let { payment ->
                    append(" · ")
                    append(payment)
                }
            }
        }.toMutableList()

        if (content.hiddenOrdersCount > 0) {
            lines += "+ ещё ${content.hiddenOrdersCount}"
        }

        return lines.joinToString("\n")
    }

    private fun debugContent(): CallCardContent = CallCardContent(
        customerName = "Тестовый клиент",
        orders = listOf(
            CallCardOrder(
                number = "00000",
                statusName = "Готов",
                statusColor = "#00B86A",
                device = "Samsung Galaxy S9",
                paymentText = "К оплате: 1 000 ₽",
                paymentKind = PaymentKind.REMAINING,
                problem = "Не заряжается",
                masterName = "Мастер",
                shopName = "Мастерская",
                serialNumber = "SN-TEST",
                isUrgent = false,
                ageText = "3 дня в работе"
            )
        ),
        hiddenOrdersCount = 0,
        totalOrdersCount = 1,
        fromCache = false,
        isStale = false,
        privacyHidden = false
    )

    private fun debugClosedContent(): CallCardContent = CallCardContent(
        customerName = "Тестовый клиент",
        orders = emptyList(),
        hiddenOrdersCount = 0,
        totalOrdersCount = 0,
        fromCache = false,
        isStale = false,
        privacyHidden = false,
        activeOrdersTotal = 0,
        closedOrdersCount = 3,
        lastClosedOrder = CallCardOrder(
            number = "00000",
            statusName = "Выдан",
            statusColor = "#8C9597",
            device = "Samsung Galaxy S9",
            paymentText = "Оплачен",
            paymentKind = PaymentKind.PAID,
            problem = "Замена экрана",
            masterName = "Мастер",
            shopName = "Мастерская",
            serialNumber = "SN-TEST",
            isUrgent = false,
            ageText = null
        ),
        lastClosedText = "Закрыт: 12.11.2026 · 20 дней назад"
    )

    private fun showNotification(content: CallCardContent, hideDetails: Boolean) {
        removeOverlay()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(CARD_NOTIFICATION_ID, buildCardNotification(content))
        cardShown = true
        Log.d(
            TAG,
            "event=card_show mode=notification privacy=$hideDetails orders=${content.orders.size}"
        )
    }

    private fun showOverlay(
        content: CallCardContent,
        hideDetails: Boolean,
        options: CardDisplayOptions
    ) {
        if (overlayView != null && content == lastContent && options == lastOptions) {
            return
        }
        if (dragController?.isDragging == true) {
            pendingContent = content
            pendingOptions = options
            return
        }

        val card = CallCardView(
            context = this,
            content = content,
            options = options,
            showCloseButton = true,
            onClose = { dismissAndStop("user") }
        )
        val placement = overlayPlacement(card)

        removeOverlay()
        try {
            windowManager.addView(card, placement.params)
            overlayView = card
            lastContent = content
            lastOptions = options
            attachDrag(card, placement)
            cardShown = true
            Log.d(
                TAG,
                "event=card_show mode=overlay privacy=$hideDetails orders=${content.orders.size}"
            )
        } catch (e: Exception) {
            Log.d(TAG, "event=card_show_failed type=${e::class.simpleName}")
            showNotification(content, hideDetails)
        }
    }

    private fun attachDrag(card: View, placement: OverlayPlacement) {
        if (placement.travel < dp(CardVerticalLayout.MIN_TRAVEL_DP)) {
            Log.d(TAG, "event=card_drag_disabled travel=${placement.travel}")
            return
        }

        val controller = OverlayDragController(
            context = this,
            windowManager = windowManager,
            card = card,
            params = placement.params,
            topY = placement.topY,
            travel = placement.travel,
            onDragStart = { Log.d(TAG, "event=card_drag_start") },
            onDragEnd = { fraction ->
                settingsStore.setCardVerticalFraction(fraction)
                Log.d(TAG, "event=card_drag_end fraction=$fraction")
                // Обновление откладываем: нельзя пересоздавать view внутри его же touch-события.
                card.post { applyPendingUpdate() }
            }
        )
        dragController = controller
        card.setOnTouchListener(controller)
    }

    private fun applyPendingUpdate() {
        val content = pendingContent ?: return
        val options = pendingOptions ?: return
        pendingContent = null
        pendingOptions = null
        showOverlay(content, content.privacyHidden, options)
    }

    private fun removeOverlay() {
        dragController = null
        pendingContent = null
        pendingOptions = null
        lastContent = null
        lastOptions = null
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
    }

    private fun dismissAndStop(reason: String) {
        if (stopping) return
        stopping = true
        hideJob?.cancel()
        cardShown = false
        removeOverlay()
        getSystemService(NotificationManager::class.java).cancel(CARD_NOTIFICATION_ID)
        Log.d(TAG, "event=card_hide reason=$reason")
        stopForeground(true)
        stopSelf()
    }

    private data class OverlayPlacement(
        val params: WindowManager.LayoutParams,
        val topY: Int,
        val travel: Int
    )

    @Suppress("DEPRECATION")
    private fun overlayPlacement(card: View): OverlayPlacement {
        val width = (resources.displayMetrics.widthPixels - dp(24)).coerceAtMost(dp(560))
        card.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )

        val topY = statusBarHeight() + dp(8)
        val bottomMargin = dp(16)
        val travel = (
            resources.displayMetrics.heightPixels -
                topY -
                bottomMargin -
                card.measuredHeight
            ).coerceAtLeast(0)
        val fraction = settingsStore.cardVerticalFraction.value

        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = CardVerticalLayout.yForFraction(fraction, topY, travel)
        }

        return OverlayPlacement(params, topY, travel)
    }

    private fun isLocked(): Boolean {
        val keyguard = getSystemService(KeyguardManager::class.java)
        return keyguard?.isKeyguardLocked == true
    }

    private fun statusBarHeight(): Int {
        val resourceId = resources.getIdentifier(
            "status_bar_height",
            "dimen",
            "android"
        )
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            dp(24)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun mainPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hidePendingIntent(): PendingIntent {
        val intent = Intent(this, CallCardService::class.java).apply {
            action = ACTION_HIDE
        }
        return PendingIntent.getService(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)

        manager.deleteNotificationChannel(CHANNEL_CARD_HIGH_OLD)

        if (manager.getNotificationChannel(CHANNEL_CARD_HIGH) == null) {
            val silentUri = Uri.parse(
                "android.resource://$packageName/${R.raw.silent}"
            )
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                CHANNEL_CARD_HIGH,
                "Карточка клиента",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Карточка клиента при входящем звонке"
                // Беззвучный ресурс: Samsung показывает такие уведомления
                // как heads-up, а не складывает в «Уведомления без звука».
                setSound(silentUri, audioAttributes)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        if (manager.getNotificationChannel(CHANNEL_SERVICE_LOW) == null) {
            val channel = NotificationChannel(
                CHANNEL_SERVICE_LOW,
                "Определение звонка",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Служебное уведомление во время проверки звонка"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "LiveSkladCard"
        private const val ACTION_HIDE = "com.livesklad.callerid.action.HIDE_CARD"
        private const val ACTION_DEBUG_SHOW = "com.livesklad.callerid.action.DEBUG_SHOW_CARD"
        private const val ACTION_DEBUG_SHOW_CLOSED =
            "com.livesklad.callerid.action.DEBUG_SHOW_CLOSED_CARD"
        private const val CHANNEL_CARD_HIGH = "call_card_high_v2"
        private const val CHANNEL_CARD_HIGH_OLD = "call_card_high"
        private const val CHANNEL_SERVICE_LOW = "call_service_low"
        private const val FGS_ID = 1001
        private const val CARD_NOTIFICATION_ID = 1002

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, CallCardService::class.java)
                )
            } catch (e: Exception) {
                Log.d(TAG, "event=card_start_failed type=${e::class.simpleName}")
            }
        }
    }
}
