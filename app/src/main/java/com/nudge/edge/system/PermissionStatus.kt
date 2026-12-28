package com.nudge.edge.system

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.nudge.edge.service.EdgeLockAccessibilityService

data class PermissionSnapshot(
    val overlayGranted: Boolean,
    val dndGranted: Boolean,
    val writeSettingsGranted: Boolean,
    val accessibilityGranted: Boolean
) {
    val grantedCount: Int
        get() = listOf(overlayGranted, dndGranted, writeSettingsGranted, accessibilityGranted).count { it }
}

object PermissionHelper {

    fun snapshot(context: Context): PermissionSnapshot {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return PermissionSnapshot(
            overlayGranted = Settings.canDrawOverlays(context),
            dndGranted = nm.isNotificationPolicyAccessGranted,
            writeSettingsGranted = Settings.System.canWrite(context),
            accessibilityGranted = isAccessibilityEnabled(context)
        )
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, EdgeLockAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun overlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun dndSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun writeSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
