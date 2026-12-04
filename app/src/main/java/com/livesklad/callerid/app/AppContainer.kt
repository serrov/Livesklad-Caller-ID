package com.livesklad.callerid.app

import android.content.Context
import androidx.room.Room
import com.livesklad.callerid.calls.CallDetectionCoordinator
import com.livesklad.callerid.calls.card.CallCardPresenter
import com.livesklad.callerid.calls.history.CallHistoryRecorder
import com.livesklad.callerid.calls.setup.CallSetupChecker
import com.livesklad.callerid.data.livesklad.LiveSkladRepository
import com.livesklad.callerid.data.livesklad.api.LiveSkladApi
import com.livesklad.callerid.data.livesklad.api.LiveSkladApiFactory
import com.livesklad.callerid.data.livesklad.api.TokenManager
import com.livesklad.callerid.data.local.CacheTtlProvider
import com.livesklad.callerid.data.local.room.AppDatabase
import com.livesklad.callerid.data.local.room.RoomCallHistoryStore
import com.livesklad.callerid.data.local.room.RoomLookupCacheStore
import com.livesklad.callerid.security.KeystoreSecretStore
import com.livesklad.callerid.settings.ApiCredentialsStore
import com.livesklad.callerid.settings.AppSettingsStore
import com.livesklad.callerid.util.PhoneNumberNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val secretStore: KeystoreSecretStore = KeystoreSecretStore(appContext)
    val credentialsStore: ApiCredentialsStore = ApiCredentialsStore(secretStore)
    val settingsStore: AppSettingsStore = AppSettingsStore(appContext)
    val phoneNumberNormalizer: PhoneNumberNormalizer = PhoneNumberNormalizer()
    val api: LiveSkladApi = LiveSkladApiFactory.create()
    val tokenManager: TokenManager = TokenManager(api, credentialsStore)

    val database: AppDatabase = Room.databaseBuilder(
        appContext,
        AppDatabase::class.java,
        "livesklad_cache.db"
    )
        .addMigrations(
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6
        )
        .build()

    val cacheStore: RoomLookupCacheStore = RoomLookupCacheStore(database)
    val historyStore: RoomCallHistoryStore = RoomCallHistoryStore(database)

    val repository: LiveSkladRepository = LiveSkladRepository(
        api = api,
        tokenManager = tokenManager,
        credentialsProvider = credentialsStore,
        normalizer = phoneNumberNormalizer,
        cacheStore = cacheStore,
        ttlProvider = object : CacheTtlProvider {
            override fun positiveTtlMillis(): Long =
                settingsStore.positiveTtlMinutes.value * 60_000L

            override fun negativeTtlMillis(): Long =
                settingsStore.negativeTtlMinutes.value * 60_000L
        }
    )

    val callSetupChecker: CallSetupChecker = CallSetupChecker(appContext)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val callDetectionCoordinator: CallDetectionCoordinator = CallDetectionCoordinator(
        repository = repository,
        normalizer = phoneNumberNormalizer,
        scope = appScope
    )

    private val callCardPresenter = CallCardPresenter(
        context = appContext,
        coordinator = callDetectionCoordinator,
        scope = appScope
    )

    private val callHistoryRecorder = CallHistoryRecorder(
        settingsStore = settingsStore,
        historyStore = historyStore,
        coordinator = callDetectionCoordinator,
        scope = appScope
    )

    init {
        callCardPresenter.start()
        callHistoryRecorder.start()
    }
}
