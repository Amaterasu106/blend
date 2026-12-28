package com.nudge.edge.system

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.Settings
import com.nudge.edge.service.EdgeLockAccessibilityService

enum class QuickActionType(val label: String) {
    FLASHLIGHT("TORCH"),
    SCREENSHOT("SHOT"),
    ROTATION("ROTATE")
}

class QuickActionsController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var torchEnabled = false

    private val torchCameraId: String? by lazy {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }

    fun isTorchOn(): Boolean = torchEnabled

    fun setTorch(enabled: Boolean): Boolean {
        val camId = torchCameraId ?: return false
        return runCatching {
            cameraManager?.setTorchMode(camId, enabled)
            torchEnabled = enabled
            true
        }.getOrDefault(false)
    }

    fun toggleTorch(): Boolean = setTorch(!torchEnabled)

    fun isAutoRotateOn(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    }.getOrDefault(false)

    fun toggleAutoRotate(): Boolean? {
        if (!Settings.System.canWrite(context)) return null
        val next = !isAutoRotateOn()
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (next) 1 else 0
            )
            next
        }.getOrNull()
    }

    fun takeScreenshot(): Boolean = EdgeLockAccessibilityService.takeScreenshotNow()
}
