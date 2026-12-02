package com.livesklad.callerid.calls.card

/**
 * Общая геометрия вертикального положения карточки.
 *
 * Доля считается от полного свободного хода: высота экрана минус верхний отступ,
 * нижний отступ и высота самой карточки. Поэтому позиция не зависит от количества
 * заказов и одинаково работает в боевом overlay и в предпросмотре.
 */
object CardVerticalLayout {

    /**
     * Максимальная доля хода. Карточка не опускается в нижнюю зону экрана,
     * где обычно находятся кнопки «Ответить» и «Отклонить».
     */
    const val MAX_FRACTION = 0.85f

    /** Минимальный свободный ход в dp, при котором перетаскивание имеет смысл. */
    const val MIN_TRAVEL_DP = 48

    fun clampFraction(fraction: Float): Float =
        fraction.coerceIn(0f, MAX_FRACTION)

    fun yForFraction(fraction: Float, topY: Int, travel: Int): Int {
        if (travel <= 0) return topY
        return topY + (travel * clampFraction(fraction)).toInt()
    }

    fun fractionForY(y: Int, topY: Int, travel: Int): Float {
        if (travel <= 0) return 0f
        return ((y - topY).toFloat() / travel).coerceIn(0f, MAX_FRACTION)
    }

    fun clampY(y: Int, topY: Int, travel: Int): Int {
        if (travel <= 0) return topY
        val maxY = topY + (travel * MAX_FRACTION).toInt()
        return y.coerceIn(topY, maxY)
    }
}
