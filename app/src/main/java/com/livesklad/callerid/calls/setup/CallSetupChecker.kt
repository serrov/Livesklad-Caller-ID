package com.livesklad.callerid.calls.setup

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class CallSetupStatus(
    val roleAvailable: Boolean,
    val roleHeld: Boolean,
    val phoneStateGranted: Boolean,
    val callLogGranted: Boolean,
    val overlayGranted: Boolean,
    val notificationsEnabled: Boolean,
    val batteryUnrestricted: Boolean
) {
    val screeningReady: Boolean get() = roleHeld
    val broadcastReady: Boolean get() = phoneStateGranted && callLogGranted

    /**
     * Телефонные события нужны не только для резервного определения номера,
     * но и для того, чтобы карточка скрывалась после ответа и завершения звонка.
     */
    val callReady: Boolean get() = phoneStateGranted && (roleHeld || callLogGranted)
    val cardReady: Boolean get() = overlayGranted || notificationsEnabled
    val accessReady: Boolean get() = callReady && cardReady
}

class CallSetupChecker(
    private val context: Context
) {
    fun getStatus(): CallSetupStatus {
        val roleManager = context.getSystemService(RoleManager::class.java)
        val roleAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
        val roleHeld = roleAvailable &&
            roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

        return CallSetupStatus(
            roleAvailable = roleAvailable,
            roleHeld = roleHeld,
            phoneStateGranted = hasPermission(Manifest.permission.READ_PHONE_STATE),
            callLogGranted = hasPermission(Manifest.permission.READ_CALL_LOG),
            overlayGranted = Settings.canDrawOverlays(context),
            notificationsEnabled = NotificationManagerCompat.from(context)
                .areNotificationsEnabled(),
            batteryUnrestricted = context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName) == true
        )
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
}
