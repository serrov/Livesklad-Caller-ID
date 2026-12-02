package com.livesklad.callerid.data.livesklad.api

import com.livesklad.callerid.data.livesklad.dto.QuotaAware
import com.livesklad.callerid.settings.CredentialsProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class TokenManager(
    private val api: LiveSkladApi,
    private val credentialsProvider: CredentialsProvider,
    private val json: Json = LiveSkladApiFactory.json
) {

    @Volatile
    private var token: String? = null

    @Volatile
    private var expiresAtMillis: Long = 0L

    private val authMutex = Mutex()

    private val _remainRequest = MutableStateFlow<Int?>(null)
    val remainRequest: StateFlow<Int?> = _remainRequest.asStateFlow()

    private val _expireDate = MutableStateFlow<String?>(null)
    val expireDate: StateFlow<String?> = _expireDate.asStateFlow()

    suspend fun <T> withToken(block: suspend (String) -> Response<T>): T {
        var currentToken = getToken()
        var response = execute { block(currentToken) }

        if (response.code() == 401) {
            invalidate()
            currentToken = getToken()
            response = execute { block(currentToken) }
        }

        return handleResponse(response)
    }

    suspend fun getToken(): String {
        authMutex.lock()
        try {
            val current = token
            val now = System.currentTimeMillis()
            if (current != null && now < expiresAtMillis - TOKEN_EXPIRY_MARGIN_MS) {
                return current
            }

            val credentials = credentialsProvider.load()
                ?: throw LiveSkladException.NotConfigured()

            val response = execute {
                api.auth(credentials.login, credentials.password)
            }

            if (!response.isSuccessful) {
                throw mapError(response)
            }

            val body = response.body()
                ?: throw LiveSkladException.Malformed(IllegalStateException("Empty auth response"))

            token = body.token
            val ttlSeconds = body.ttl ?: DEFAULT_TTL_SECONDS
            expiresAtMillis = now + ttlSeconds * 1000L
            _remainRequest.value = body.remainRequest
            _expireDate.value = body.expireDate

            return body.token
        } finally {
            authMutex.unlock()
        }
    }

    fun invalidate() {
        token = null
        expiresAtMillis = 0L
    }

    private suspend fun <T> execute(block: suspend () -> Response<T>): Response<T> =
        try {
            block()
        } catch (e: SocketTimeoutException) {
            throw LiveSkladException.Timeout(e)
        } catch (e: IOException) {
            throw LiveSkladException.Network(e)
        } catch (e: SerializationException) {
            throw LiveSkladException.Malformed(e)
        }

    private fun <T> handleResponse(response: Response<T>): T {
        if (!response.isSuccessful) {
            throw mapError(response)
        }

        val body = response.body()
            ?: throw LiveSkladException.Malformed(IllegalStateException("Empty response body"))

        if (body is QuotaAware) {
            _remainRequest.value = body.remainRequest ?: _remainRequest.value
            _expireDate.value = body.expireDate ?: _expireDate.value
        }

        return body
    }

    private fun mapError(response: Response<*>): LiveSkladException =
        ApiErrorMapper.map(response, json)

    private companion object {
        const val DEFAULT_TTL_SECONDS = 900
        const val TOKEN_EXPIRY_MARGIN_MS = 30_000L
    }
}
