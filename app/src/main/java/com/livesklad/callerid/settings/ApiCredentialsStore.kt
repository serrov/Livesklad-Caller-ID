package com.livesklad.callerid.settings

import com.livesklad.callerid.security.KeystoreSecretStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ApiCredentialsStore(
    private val secretStore: KeystoreSecretStore
) : CredentialsProvider {

    data class Credentials(
        val login: String,
        val password: String
    )

    private val _hasCredentials = MutableStateFlow(false)
    val hasCredentials: StateFlow<Boolean> = _hasCredentials.asStateFlow()

    init {
        _hasCredentials.value = readCredentials() != null
    }

    override fun load(): Credentials? {
        val credentials = readCredentials()
        _hasCredentials.value = credentials != null
        return credentials
    }

    fun save(login: String, password: String) {
        secretStore.put(KEY_LOGIN, login.trim())
        secretStore.put(KEY_PASSWORD, password)
        _hasCredentials.value = true
    }

    fun clear() {
        secretStore.clear()
        _hasCredentials.value = false
    }

    private fun readCredentials(): Credentials? {
        val login = secretStore.get(KEY_LOGIN) ?: return null
        val password = secretStore.get(KEY_PASSWORD) ?: return null
        if (login.isBlank() || password.isBlank()) return null
        return Credentials(login = login, password = password)
    }

    private companion object {
        const val KEY_LOGIN = "api_login"
        const val KEY_PASSWORD = "api_password"
    }
}
