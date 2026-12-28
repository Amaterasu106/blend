package com.nudge.edge.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import kotlin.math.max

/**
 * Minimal, privacy-first AccessibilityService used strictly for:
 * - GLOBAL_ACTION_LOCK_SCREEN (double-tap on idle edge handle)
 * - GLOBAL_ACTION_TAKE_SCREENSHOT (Quick Actions screenshot button)
 * - API 30+ takeScreenshot() strictly in RAM for user-initiated "Ask About This Screen"
 * Never reads view trees, passwords, or touches outside the edge handle.
 */
class EdgeLockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: EdgeLockAccessibilityService? = null

        fun isConnected(): Boolean = instance != null

        fun lockScreenNow(): Boolean {
            val svc = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                svc.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
        }

        fun takeScreenshotNow(): Boolean {
            val svc = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                svc.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            } else {
                false
            }
        }

        /**
         * Captures the current display into an in-memory software Bitmap (never written to disk).
         * Immediately closes the HardwareBuffer after copying to avoid graphics leaks.
         */
        fun captureScreenBitmap(maxLongEdgePx: Int = 1080, onResult: (Bitmap?) -> Unit) {
            val svc = instance
            if (svc == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                onResult(null)
                return
            }
            runCatching {
                svc.takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    svc.mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            val bmp = runCatching {
                                val buffer = screenshot.hardwareBuffer
                                val cs = screenshot.colorSpace
                                val hw = Bitmap.wrapHardwareBuffer(buffer, cs)
                                val soft = hw?.copy(Bitmap.Config.ARGB_8888, false)
                                hw?.recycle()
                                buffer.close()
                                soft?.let { scaleDownIfNeeded(it, maxLongEdgePx) }
                            }.getOrNull()
                            onResult(bmp)
                        }

                        override fun onFailure(errorCode: Int) {
                            onResult(null)
                        }
                    }
                )
            }.onFailure {
                onResult(null)
            }
        }

        private fun scaleDownIfNeeded(src: Bitmap, maxLongEdge: Int): Bitmap {
            val longEdge = max(src.width, src.height)
            if (longEdge <= maxLongEdge) return src
            val ratio = maxLongEdge.toFloat() / longEdge.toFloat()
            val nw = (src.width * ratio).toInt().coerceAtLeast(1)
            val nh = (src.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(src, nw, nh, true)
            if (scaled !== src) src.recycle()
            return scaled
        }
    }
}
