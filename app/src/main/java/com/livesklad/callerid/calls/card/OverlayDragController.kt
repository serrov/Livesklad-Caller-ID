package com.livesklad.callerid.calls.card

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs

/**
 * Перетаскивание карточки-оверлея по вертикали.
 *
 * Жест начинается только после превышения системного порога касания, поэтому
 * обычный тап по телу карточки ничего не сдвигает. Кнопки внутри карточки
 * («Копировать», «×») забирают касание себе и продолжают работать как раньше.
 */
class OverlayDragController(
    context: Context,
    private val windowManager: WindowManager,
    private val card: View,
    private val params: WindowManager.LayoutParams,
    private val topY: Int,
    private val travel: Int,
    private val onDragStart: () -> Unit = {},
    private val onDragEnd: (fraction: Float) -> Unit
) : View.OnTouchListener {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var downRawY = 0f
    private var startY = 0
    private var dragging = false

    val isDragging: Boolean
        get() = dragging

    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawY = event.rawY
                startY = params.y
                dragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val delta = event.rawY - downRawY
                if (!dragging && abs(delta) >= touchSlop) {
                    dragging = true
                    onDragStart()
                }
                if (dragging) {
                    params.y = CardVerticalLayout.clampY(
                        startY + delta.toInt(),
                        topY,
                        travel
                    )
                    val updated = runCatching {
                        windowManager.updateViewLayout(card, params)
                    }.isSuccess
                    if (!updated) {
                        dragging = false
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    onDragEnd(
                        CardVerticalLayout.fractionForY(params.y, topY, travel)
                    )
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                // Второй палец не должен обрывать перетаскивание.
                return true
            }
        }
        return false
    }
}
