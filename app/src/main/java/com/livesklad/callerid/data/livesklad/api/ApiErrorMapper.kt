package com.livesklad.callerid.data.livesklad.api

import com.livesklad.callerid.data.livesklad.dto.ApiErrorEnvelope
import kotlinx.serialization.json.Json
import retrofit2.Response

object ApiErrorMapper {

    fun map(
        response: Response<*>,
        json: Json = LiveSkladApiFactory.json
    ): LiveSkladException {
        val envelope = readEnvelope(response, json)
        val apiError = envelope?.error
        val expireDate = apiError?.expireDate ?: envelope?.expireDate
        val message = apiError?.message ?: envelope?.message

        return when (response.code()) {
            401 -> LiveSkladException.Unauthorized()
            403 -> LiveSkladException.Forbidden(expireDate)
            429 -> LiveSkladException.RateLimited(expireDate)
            in 500..599 -> LiveSkladException.Server(response.code())
            else -> LiveSkladException.Http(response.code(), message)
        }
    }

    private fun readEnvelope(response: Response<*>, json: Json): ApiErrorEnvelope? {
        val raw = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        } ?: return null

        return try {
            json.decodeFromString<ApiErrorEnvelope>(raw)
        } catch (_: Exception) {
            null
        }
    }
}
