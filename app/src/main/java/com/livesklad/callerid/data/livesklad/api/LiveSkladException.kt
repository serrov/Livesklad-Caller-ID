package com.livesklad.callerid.data.livesklad.api

sealed class LiveSkladException(message: String? = null, cause: Throwable? = null) :
    Exception(message, cause) {

    class NotConfigured : LiveSkladException("LiveSklad не настроен")

    class Unauthorized : LiveSkladException("Ошибка авторизации LiveSklad")

    class Forbidden(val expireDate: String?) :
        LiveSkladException("Доступ к API LiveSklad заблокирован")

    class RateLimited(val expireDate: String?) :
        LiveSkladException("Превышен лимит запросов LiveSklad")

    class Server(val code: Int) : LiveSkladException("Ошибка сервера LiveSklad: $code")

    class Network(cause: Throwable) : LiveSkladException("Нет соединения с LiveSklad", cause)

    class Timeout(cause: Throwable) : LiveSkladException("Таймаут запроса к LiveSklad", cause)

    class Malformed(cause: Throwable) : LiveSkladException("Некорректный ответ LiveSklad", cause)

    class Http(val code: Int, message: String?) : LiveSkladException(message ?: "HTTP $code")
}
