package com.livesklad.callerid.settings

interface CredentialsProvider {
    fun load(): ApiCredentialsStore.Credentials?
}
