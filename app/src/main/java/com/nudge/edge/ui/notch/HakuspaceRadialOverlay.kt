package com.nudge.edge.ui.notch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.ConfirmMode
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.QuickActionType
import com.nudge.edge.system.RingerTarget
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hakuspace-inspired circular segmented radial pie & dual arc-gauge overlay.
 * - Mode (Stage 1): 3-slice radial pie wheel (NORMAL / VIBRATE / SILENT with red muted bell)
 * - Apps (Stage 2): 5-slice radial pie launcher wheel
 * - CTRL (Stage 3): Dual top-VOL / bottom-BRI rounded arc gauges + crisp center % readout
 * - Actions (Stage 4): 3-slice quick actions pie (Torch / Screenshot / Rotation)
 */
@Composable
fun HakuspaceRadialOverlay(
    config: EdgeConfig,
    stage: NotchStage,
    diameterDp: Dp,
    isLightNotch: Boolean,
    pinnedApps: List<InstalledAppInfo>,
    selectedModeIdx: Int,
    selectedAppIdx: Int,
    selectedActionIdx: Int,
    volumeFraction: Float,
    brightnessFraction: Float,
    torchOn: Boolean,
    autoRotateOn: Boolean,
    holdProgress: Float,
    aiAvailable: Boolean,
    onStageChange: (NotchStage) -> Unit,
    onSelectMode: (Int) -> Unit,
    onSelectApp: (Int) -> Unit,
    onSelectAction: (Int) -> Unit,
    onConfirmCurrent: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onOpenAi: () -> Unit,
    onHapticTick: () -> Unit,
    onHapticLimit: () -> Unit,
    onHapticStage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val diaPx = with(density) { diameterDp.toPx() }
    val radiusPx = diaPx * 0.5f

    val shellColor = (if (isLightNotch) Color(0xFFF4F5F8) else Color(0xFF0B0C0F))
        .copy(alpha = config.capsuleOpacity.coerceIn(0.65f, 1.0f))
    val sliceOff = if (isLightNotch) Color(0xFFE6E8EE) else Color(0xFF181A20)
    val hubBg = if (isLightNotch) Color.White else Color(0xFF121317)
    val rimColor = if (isLightNotch) Color(0x240E1014) else Color(0x24FFFFFF)
    val ink = if (isLightNotch) Color(0xFF0E1014) else Color(0xFFF5F5F7)
    val mutedInk = if (isLightNotch) Color(0xFF5A6170) else Color(0xFFA0A5B3)
    val accent = config.accentPreset.resolve(isLightNotch)
    val onAccent = config.accentPreset.onAccent(isLightNotch)

    var lastSliderBucket by remember { mutableIntStateOf(-1) }
    var lastVol by remember(volumeFraction) { mutableFloatStateOf(volumeFraction) }
    var lastBri by remember(brightnessFraction) { mutableFloatStateOf(brightnessFraction) }
    val currentOnConfirm by rememberUpdatedState(onConfirmCurrent)
    val currentConfirmMode by rememberUpdatedState(config.confirmMode)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(diameterDp)
                .pointerInput(stage, pinnedApps.size) {
                    if (stage == NotchStage.CONTROLS) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun applyPoint(pos: Offset) {
                                val pct = ((pos.x / size.width - 0.14f) / 0.72f).coerceIn(0f, 1f)
                                val isTop = pos.y < size.height * 0.5f
                                val bucket = (pct * 8f).toInt()
                                if (isTop) {
                                    lastVol = pct
                                    onVolumeChange(pct)
                                } else {
                                    lastBri = pct
                                    onBrightnessChange(pct)
                                }
                                if (pct <= 0.005f || pct >= 0.995f) {
                                    onHapticLimit()
                                } else if (bucket != lastSliderBucket) {
                                    lastSliderBucket = bucket
                                    onHapticTick()
                                }
                            }
                            applyPoint(down.position)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                applyPoint(ch.position)
                                ch.consume()
                            }
                        }
                    } else {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val count = when (stage) {
                                NotchStage.APPS -> pinnedApps.size.coerceAtLeast(1)
                                else -> 3
                            }
                            fun sliceAt(pos: Offset): Int {
                                val dx = pos.x - cx
                                val dy = pos.y - cy
                                val dist = hypot(dx, dy)
                                if (dist < size.width * 0.16f) return -1 // hub
                                val deg = ((atan2(dy, dx) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                                return (deg / (360.0 / count)).toInt().coerceIn(0, count - 1)
                            }
                            val first = sliceAt(down.position)
                            if (first == -1) {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) {
                                        currentOnConfirm()
                                        break
                                    }
                                }
                                return@awaitEachGesture
                            }
                            var active = first
                            when (stage) {
                                NotchStage.SOUND_MODE -> onSelectMode(active)
                                NotchStage.APPS -> onSelectApp(active)
                                NotchStage.ACTIONS -> onSelectAction(active)
                                else -> Unit
                            }
                            onHapticTick()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    if (currentConfirmMode == ConfirmMode.SLIDE_ONLY || currentConfirmMode == ConfirmMode.BOTH) {
                                        currentOnConfirm()
                                    }
                                    break
                                }
                                val next = sliceAt(ch.position)
                                if (next >= 0 && next != active) {
                                    active = next
                                    when (stage) {
                                        NotchStage.SOUND_MODE -> onSelectMode(active)
                                        NotchStage.APPS -> onSelectApp(active)
                                        NotchStage.ACTIONS -> onSelectAction(active)
                                        else -> Unit
                                    }
                                    onHapticTick()
                                }
                                ch.consume()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val rShell = size.minDimension * 0.48f
                val rOuter = rShell * 0.90f
                val rInner = rShell * 0.36f
                val rHub = rShell * 0.29f

                if (config.edgeGlowEnabled) {
                    drawCircle(
                        color = accent.copy(alpha = 0.20f),
                        radius = rShell + 3.dp.toPx(),
                        center = c,
                        style = Stroke(width = 7.dp.toPx())
                    )
                }
                // Matte-black outer shell + hairline concentric rim
                drawCircle(color = shellColor, radius = rShell, center = c)
                drawCircle(color = rimColor, radius = rShell, center = c, style = Stroke(width = 1.2.dp.toPx()))

                if (stage == NotchStage.CONTROLS) {
                    // Dual Top (VOL) / Bottom (BRI) rounded radial arc gauges
                    val rArc = rShell * 0.72f
                    val arcStroke = 15.dp.toPx()
                    val trackCol = if (isLightNotch) Color(0xFFE2E5EC) else Color(0xFF1B1D24)
                    val tl = Offset(c.x - rArc, c.y - rArc)
                    val sz = Size(rArc * 2f, rArc * 2f)

                    // Top arc (Volume)
                    drawArc(trackCol, -164f, 148f, false, tl, sz, style = Stroke(arcStroke, cap = StrokeCap.Round))
                    if (lastVol > 0.01f) {
                        drawArc(accent, -164f, 148f * lastVol.coerceIn(0f, 1f), false, tl, sz, style = Stroke(arcStroke, cap = StrokeCap.Round))
                    }
                    // Bottom arc (Brightness, left->right across bottom)
                    drawArc(trackCol, 164f, -148f, false, tl, sz, style = Stroke(arcStroke, cap = StrokeCap.Round))
                    if (lastBri > 0.01f) {
                        drawArc(accent, 164f, -148f * lastBri.coerceIn(0f, 1f), false, tl, sz, style = Stroke(arcStroke, cap = StrokeCap.Round))
                    }

                    // Hairline center separator
                    drawLine(
                        color = rimColor,
                        start = Offset(c.x - rShell * 0.34f, c.y),
                        end = Offset(c.x + rShell * 0.34f, c.y),
                        strokeWidth = 1.dp.toPx()
                    )
                } else {
                    val count = when (stage) {
                        NotchStage.APPS -> pinnedApps.size.coerceAtLeast(1)
                        else -> 3
                    }
                    val activeIdx = when (stage) {
                        NotchStage.SOUND_MODE -> selectedModeIdx
                        NotchStage.APPS -> selectedAppIdx
                        NotchStage.ACTIONS -> selectedActionIdx
                        else -> 0
                    }
                    val step = 360f / count
                    val gap = if (count <= 3) 4.5f else 3.2f

                    for (i in 0 until count) {
                        val a0 = i * step + gap * 0.5f
                        val a1 = (i + 1) * step - gap * 0.5f
                        val isAct = i == activeIdx
                        val sliceColor = if (isAct) {
                            if (stage == NotchStage.SOUND_MODE && config.semanticModeColors && RingerTarget.entries[i] == RingerTarget.SILENT) {
                                Color(0xFFFF3B30)
                            } else {
                                accent
                            }
                        } else sliceOff

                        val wedge = buildDonutWedgePath(c.x, c.y, rOuter, rInner, a0, a1)
                        drawPath(wedge, sliceColor)
                    }

                    // Inner hub
                    drawCircle(color = hubBg, radius = rHub, center = c)
                    drawCircle(color = rimColor, radius = rHub, center = c, style = Stroke(width = 1.dp.toPx()))
                    if (holdProgress > 0.01f) {
                        val rr = rHub - 2.dp.toPx()
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * holdProgress,
                            useCenter = false,
                            topLeft = Offset(c.x - rr, c.y - rr),
                            size = Size(rr * 2f, rr * 2f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Overlay vector icons inside each slice OR center VOL/BRI readout
            if (stage == NotchStage.CONTROLS) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("VOL", color = mutedInk, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text(
                        text = if (config.showSliderPercent) "${(lastVol * 100).roundToInt()}%" else "●",
                        color = ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (config.showSliderPercent) "${(lastBri * 100).roundToInt()}%" else "☀",
                        color = ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text("BRI", color = mutedInk, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            } else {
                val count = when (stage) {
                    NotchStage.APPS -> pinnedApps.size.coerceAtLeast(1)
                    else -> 3
                }
                val activeIdx = when (stage) {
                    NotchStage.SOUND_MODE -> selectedModeIdx
                    NotchStage.APPS -> selectedAppIdx
                    NotchStage.ACTIONS -> selectedActionIdx
                    else -> 0
                }
                val step = 360f / count
                val rMid = radiusPx * 0.60f

                for (i in 0 until count) {
                    val midRad = ((i + 0.5f) * step - 90f) * PI / 180.0
                    val ox = (rMid * cos(midRad)).toFloat()
                    val oy = (rMid * sin(midRad)).toFloat()
                    val isAct = i == activeIdx
                    val tint = when {
                        isAct && stage == NotchStage.SOUND_MODE && config.semanticModeColors && RingerTarget.entries[i] == RingerTarget.SILENT -> Color.White
                        isAct -> onAccent
                        stage == NotchStage.SOUND_MODE && config.semanticModeColors && RingerTarget.entries[i] == RingerTarget.SILENT -> Color(0xFFFF3B30)
                        else -> mutedInk
                    }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(ox.roundToInt(), oy.roundToInt()) }
                            .size(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (stage) {
                            NotchStage.SOUND_MODE -> {
                                val icon = when (RingerTarget.entries[i]) {
                                    RingerTarget.NORMAL -> Icons.Rounded.NotificationsActive
                                    RingerTarget.VIBRATE -> Icons.Rounded.Vibration
                                    RingerTarget.SILENT -> Icons.Rounded.NotificationsOff
                                }
                                Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                            }
                            NotchStage.APPS -> {
                                val app = pinnedApps.getOrNull(i)
                                if (app?.icon != null) {
                                    Image(app.icon, app.label, modifier = Modifier.size(19.dp).clip(CircleShape))
                                } else {
                                    Icon(Icons.Rounded.Apps, null, tint = tint, modifier = Modifier.size(16.dp))
                                }
                            }
                            NotchStage.ACTIONS -> {
                                val icon = when (QuickActionType.entries[i]) {
                                    QuickActionType.FLASHLIGHT -> if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
                                    QuickActionType.SCREENSHOT -> Icons.Rounded.Screenshot
                                    QuickActionType.ROTATION -> Icons.Rounded.ScreenRotation
                                }
                                val actionTint = if (i == 0 && torchOn && !isAct) accent else tint
                                Icon(icon, null, tint = actionTint, modifier = Modifier.size(16.dp))
                            }
                            else -> Unit
                        }
                    }
                }

                // Center hub icon
                val hubColor = if (stage == NotchStage.SOUND_MODE && config.semanticModeColors && RingerTarget.entries[activeIdx.coerceIn(0, 2)] == RingerTarget.SILENT) {
                    Color(0xFFFF3B30)
                } else accent
                when (stage) {
                    NotchStage.SOUND_MODE -> {
                        val icon = when (RingerTarget.entries[activeIdx.coerceIn(0, 2)]) {
                            RingerTarget.NORMAL -> Icons.Rounded.NotificationsActive
                            RingerTarget.VIBRATE -> Icons.Rounded.Vibration
                            RingerTarget.SILENT -> Icons.Rounded.NotificationsOff
                        }
                        Icon(icon, null, tint = hubColor, modifier = Modifier.size(15.dp))
                    }
                    NotchStage.APPS -> {
                        val app = pinnedApps.getOrNull(activeIdx)
                        if (app?.icon != null) Image(app.icon, null, modifier = Modifier.size(18.dp).clip(CircleShape))
                        else Icon(Icons.Rounded.Apps, null, tint = hubColor, modifier = Modifier.size(15.dp))
                    }
                    NotchStage.ACTIONS -> {
                        val icon = when (QuickActionType.entries[activeIdx.coerceIn(0, 2)]) {
                            QuickActionType.FLASHLIGHT -> if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
                            QuickActionType.SCREENSHOT -> Icons.Rounded.Screenshot
                            QuickActionType.ROTATION -> Icons.Rounded.ScreenRotation
                        }
                        Icon(icon, null, tint = if (activeIdx == 2 && autoRotateOn) accent else hubColor, modifier = Modifier.size(15.dp))
                    }
                    else -> Unit
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Orbiting stage selector bar beneath dial (Mode / Apps / CTRL / Actions + optional AI)
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isLightNotch) Color(0xE6FFFFFF) else Color(0xCC0B0C0F))
                .border(0.8.dp, rimColor, CircleShape)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            listOf(NotchStage.SOUND_MODE, NotchStage.APPS, NotchStage.CONTROLS, NotchStage.ACTIONS).forEach { s ->
                val act = s == stage
                Box(
                    modifier = Modifier
                        .width(if (act) 14.dp else 6.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(if (act) accent else mutedInk.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onHapticStage()
                            onStageChange(s)
                        }
                )
            }
            if (aiAvailable) {
                Box(
                    modifier = Modifier
                        .padding(start = 3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .clickable {
                            onHapticStage()
                            onOpenAi()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, "AI", tint = accent, modifier = Modifier.size(11.dp))
                }
            }
        }
    }
}

private fun buildDonutWedgePath(
    cx: Float,
    cy: Float,
    rOut: Float,
    rIn: Float,
    startDeg: Float,
    endDeg: Float
): Path {
    val p = Path()
    val sRad = ((startDeg - 90f) * PI / 180.0)
    val eRad = ((endDeg - 90f) * PI / 180.0)
    val sweep = endDeg - startDeg
    val outerRect = androidx.compose.ui.geometry.Rect(cx - rOut, cy - rOut, cx + rOut, cy + rOut)
    val innerRect = androidx.compose.ui.geometry.Rect(cx - rIn, cy - rIn, cx + rIn, cy + rIn)

    p.moveTo((cx + rOut * cos(sRad)).toFloat(), (cy + rOut * sin(sRad)).toFloat())
    p.arcTo(outerRect, startDeg - 90f, sweep, false)
    p.lineTo((cx + rIn * cos(eRad)).toFloat(), (cy + rIn * sin(eRad)).toFloat())
    p.arcTo(innerRect, endDeg - 90f, -sweep, false)
    p.close()
    return p
}
