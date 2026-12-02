package com.livesklad.callerid.presentation.common

import com.livesklad.callerid.data.livesklad.api.LiveSkladException

fun LiveSkladException.toUserMessage(): String = when (this) {
    is LiveSkladException.NotConfigured ->
        "LiveSklad не настроен. Введите логин и пароль API."

    is LiveSkladException.Unauthorized ->
        "Ошибка авторизации. Проверьте логин и пароль API."

    is LiveSkladException.Forbidden ->
        "Доступ к API заблокирован${untilText(expireDate)}."

    is LiveSkladException.RateLimited ->
        "Превышен лимит запросов${untilText(expireDate)}."

    is LiveSkladException.Server ->
        "Ошибка сервера LiveSklad (HTTP $code)."

    is LiveSkladException.Network ->
        "Нет соединения с LiveSklad. Проверьте интернет."

    is LiveSkladException.Timeout ->
        "LiveSklad не ответил вовремя."

    is LiveSkladException.Malformed ->
        "Некорректный ответ LiveSklad."

    is LiveSkladException.Http ->
        "Ошибка LiveSklad: HTTP $code."
}

private fun untilText(expireDate: String?): String {
    if (expireDate.isNullOrBlank()) return ""
    val formatted = expireDate
        .replace("T", " ")
        .take(16)
    return " до $formatted"
}
