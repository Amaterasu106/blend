package com.nudge.edge.system

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt

enum class RingerTarget(val label: String) {
    NORMAL("NORMAL"),
    VIBRATE("VIBRATE"),
    SILENT("SILENT")
}

sealed interface RingerApplyResult {
    data object Applied : RingerApplyResult
    data object NeedsDndPermission : RingerApplyResult
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

class SystemControllers(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val packageManager = context.packageManager

    fun currentRingerTarget(): RingerTarget = when (audioManager.ringerMode) {
        AudioManager.RINGER_MODE_VIBRATE -> RingerTarget.VIBRATE
        AudioManager.RINGER_MODE_SILENT -> RingerTarget.SILENT
        else -> RingerTarget.NORMAL
    }

    fun applyRinger(target: RingerTarget): RingerApplyResult {
        if (target == RingerTarget.SILENT && !notificationManager.isNotificationPolicyAccessGranted) {
            return RingerApplyResult.NeedsDndPermission
        }
        val mode = when (target) {
            RingerTarget.NORMAL -> AudioManager.RINGER_MODE_NORMAL
            RingerTarget.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerTarget.SILENT -> AudioManager.RINGER_MODE_SILENT
        }
        return runCatching {
            audioManager.ringerMode = mode
            RingerApplyResult.Applied
        }.getOrElse {
            RingerApplyResult.NeedsDndPermission
        }
    }

    fun getVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (clamped * max).roundToInt().coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun getBrightnessFraction(): Float {
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(180)
        return (raw / 255f).coerceIn(0.02f, 1f)
    }

    fun setBrightnessFraction(fraction: Float): Boolean {
        if (!Settings.System.canWrite(context)) return false
        val value = (fraction.coerceIn(0.02f, 1f) * 255f).roundToInt().coerceIn(5, 255)
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
            true
        }.getOrDefault(false)
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun loadInstalledApps(includeIcons: Boolean = true, iconSizePx: Int = 96): List<InstalledAppInfo> {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val ownPackage = context.packageName

        return resolved
            .asSequence()
            .filter { it.activityInfo.packageName != ownPackage }
            .distinctBy { it.activityInfo.packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                val label = ri.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val bmp = if (includeIcons) {
                    runCatching { ri.loadIcon(packageManager).toImageBitmap(iconSizePx) }.getOrNull()
                } else null
                InstalledAppInfo(packageName = pkg, label = label, icon = bmp)
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun loadAppsByPackages(packages: List<String>, iconSizePx: Int = 96): List<InstalledAppInfo> =
        packages.mapNotNull { pkg ->
            runCatching {
                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                val label = packageManager.getApplicationLabel(appInfo).toString().trim().ifEmpty { pkg }
                val icon = packageManager.getApplicationIcon(appInfo).toImageBitmap(iconSizePx)
                InstalledAppInfo(packageName = pkg, label = label, icon = icon)
            }.getOrNull()
        }

    private fun Drawable.toImageBitmap(sizePx: Int): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, sizePx, sizePx)
        draw(canvas)
        return bitmap.asImageBitmap()
    }
}
