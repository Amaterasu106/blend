package com.nudge.edge.ai

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import com.nudge.edge.data.EdgeConfig

/**
 * Flavor-dispatched AI contract:
 * - 'offline' flavor provides zero-network no-op stubs (no INTERNET permission).
 * - 'ai' flavor provides Keystore-encrypted BYO-Key Gemini / OpenAI-compatible / Ollama integration
 *   with Gemini-replica B&W chat UI and RAM-only multimodal "Ask About This Screen".
 */
sealed interface AiCommandResult {
    data class Reply(val text: String) : AiCommandResult
    data class SetRinger(val mode: String, val message: String) : AiCommandResult
    data class SetVolume(val percent: Int, val message: String) : AiCommandResult
    data class SetBrightness(val percent: Int, val message: String) : AiCommandResult
    data class SetTorch(val enabled: Boolean, val message: String) : AiCommandResult
    data class TakeScreenshot(val message: String) : AiCommandResult
    data class ToggleRotation(val message: String) : AiCommandResult
    data class LaunchApp(val query: String, val message: String) : AiCommandResult
    data class Error(val message: String) : AiCommandResult
}

interface AiFlavorProvider {
    val isAvailable: Boolean

    suspend fun ask(
        context: Context,
        prompt: String,
        modeHint: String = "chat",
        imageBase64Jpeg: String? = null
    ): AiCommandResult

    @Composable
    fun SettingsCard(config: EdgeConfig, onTick: () -> Unit)

    @Composable
    fun FloatingBubbleOverlay(
        context: Context,
        config: EdgeConfig,
        prefilledText: String?,
        attachedImageBase64: String? = null,
        attachedImageLabel: String? = null,
        onClearAttachment: () -> Unit = {},
        onRequestScreenAsk: () -> Unit = {},
        onDismiss: () -> Unit,
        onExecuteAction: (AiCommandResult) -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    )

    @Composable
    fun ScreenAskOverlay(
        context: Context,
        config: EdgeConfig,
        capturedBitmap: Bitmap?,
        accessibilityConnected: Boolean,
        onOpenAccessibilitySettings: () -> Unit,
        onSubmitScreenQuery: (prompt: String, imageBase64Jpeg: String?, scopeLabel: String) -> Unit,
        onDismiss: () -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    )
}
