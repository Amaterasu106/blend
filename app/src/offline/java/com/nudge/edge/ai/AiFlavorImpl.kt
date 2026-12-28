package com.nudge.edge.ai

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.ui.theme.LocalNudgeColors

/**
 * Zero-network offline stub for the 'offline' build flavor.
 * No INTERNET permission, no HTTP code.
 */
object AiFlavorImpl : AiFlavorProvider {

    override val isAvailable: Boolean = false

    override suspend fun ask(
        context: Context,
        prompt: String,
        modeHint: String,
        imageBase64Jpeg: String?
    ): AiCommandResult = AiCommandResult.Error("AI is disabled in the Offline edition.")

    @Composable
    override fun SettingsCard(config: EdgeConfig, onTick: () -> Unit) {
        val c = LocalNudgeColors.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.pill),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, null, tint = c.text, modifier = Modifier.size(22.dp))
            }
            Text("BLEND Offline", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "This APK has zero INTERNET permission and makes no network requests. Install the BLEND AI edition (com.nudge.edge.ai) to add your own Gemini, OpenAI, Groq, OpenRouter, or Ollama API key and Ask About This Screen.",
                color = c.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    @Composable
    override fun FloatingBubbleOverlay(
        context: Context,
        config: EdgeConfig,
        prefilledText: String?,
        attachedImageBase64: String?,
        attachedImageLabel: String?,
        onClearAttachment: () -> Unit,
        onRequestScreenAsk: () -> Unit,
        onDismiss: () -> Unit,
        onExecuteAction: (AiCommandResult) -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    ) {
        // Intentionally empty in offline flavor
    }

    @Composable
    override fun ScreenAskOverlay(
        context: Context,
        config: EdgeConfig,
        capturedBitmap: Bitmap?,
        accessibilityConnected: Boolean,
        onOpenAccessibilitySettings: () -> Unit,
        onSubmitScreenQuery: (prompt: String, imageBase64Jpeg: String?, scopeLabel: String) -> Unit,
        onDismiss: () -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    ) {
        // Intentionally empty in offline flavor
    }
}
