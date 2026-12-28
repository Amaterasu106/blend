package com.nudge.edge.ui.notch

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.CapsuleFeature
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.EdgeSide
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.QuickActionType
import com.nudge.edge.system.RingerTarget
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class DialFeature(val tag: String, val capFeature: CapsuleFeature) {
    MOD("MOD", CapsuleFeature.MODE),
    APP("APP", CapsuleFeature.APPS),
    VOL("VOL", CapsuleFeature.CTRL),
    ACT("ACT", CapsuleFeature.QUICK),
    AI("AI", CapsuleFeature.AI)
}

private data class DialSlice(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val app: InstalledAppInfo? = null,
    val active: Boolean = false
)

/**
 * BLEND v1.5 Hakuspace-style Segmented Radial Donut Pie Circle Dial.
 * Dynamically shows only the features enabled on the active capsule!
 */
@Composable
fun EdgeBlendedCircleOverlay(
    config: EdgeConfig,
    side: EdgeSide,
    centerYFraction: Float,
    isLightNotch: Boolean,
    pinnedApps: List<InstalledAppInfo>,
    allowedFeatures: List<CapsuleFeature> = CapsuleFeature.entries.toList(),
    selectedModeIdx: Int,
    volumeFraction: Float,
    brightnessFraction: Float,
    torchOn: Boolean,
    autoRotateOn: Boolean,
    aiAvailable: Boolean,
    onSelectModeAndApply: (Int) -> Unit,
    onLaunchApp: (String) -> Unit,
    onQuickAction: (QuickActionType) -> Unit,
    onLockScreen: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onOpenAi: () -> Unit,
    onAskScreen: () -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit,
    onHapticLimit: () -> Unit,
    onHapticConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseShell = if (isLightNotch) Color(0xFFFFFFFF) else Color(0xFF000000)
    val shell = baseShell.copy(alpha = config.capsuleOpacity.coerceIn(0.84f, 1.0f))
    val ink = config.accentPreset.resolve(isLightNotch)
    val inv = config.accentPreset.onAccent(isLightNotch)
    val sliceOff = if (isLightNotch) Color(0xFFEBEBEB) else Color(0xFF18181B)
    val track = if (isLightNotch) Color(0x28000000) else Color(0x2EFFFFFF)
    val rim = if (isLightNotch) Color(0x28000000) else Color(0x36FFFFFF)

    val features = remember(allowedFeatures, aiAvailable) {
        DialFeature.entries.filter { df ->
            df.capFeature in allowedFeatures && (aiAvailable || df != DialFeature.AI)
        }.ifEmpty { listOf(DialFeature.MOD) }
    }
    var featureIdx by remember(features) { mutableIntStateOf(0) }
    val curFeature = features[featureIdx.coerceIn(0, features.lastIndex)]
    var centerReadout by remember { mutableStateOf("") }
    var lastArcBucket by remember { mutableIntStateOf(-1) }
    var activeAppPkg by remember { mutableStateOf<String?>(null) }

    val currentOnVol by rememberUpdatedState(onVolumeChange)
    val currentOnBri by rememberUpdatedState(onBrightnessChange)
    val currentOnTick by rememberUpdatedState(onHapticTick)
    val currentOnLimit by rememberUpdatedState(onHapticLimit)
    val currentOnConfirm by rememberUpdatedState(onHapticConfirm)

    val reveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = 340f, dampingRatio = 0.80f),
        label = "hakuDialReveal"
    )

    val slices: List<DialSlice> = remember(curFeature, selectedModeIdx, pinnedApps, activeAppPkg, torchOn, autoRotateOn) {
        when (curFeature) {
            DialFeature.MOD -> listOf(
                DialSlice("NORMAL", "NORMAL", Icons.Rounded.NotificationsActive, active = selectedModeIdx == 0),
                DialSlice("VIBRATE", "VIBRATE", Icons.Rounded.Vibration, active = selectedModeIdx == 1),
                DialSlice("SILENT", "SILENT", Icons.Rounded.NotificationsOff, active = selectedModeIdx == 2)
            )
            DialFeature.APP -> pinnedApps.take(5).map { app ->
                DialSlice(app.packageName, app.label, Icons.Rounded.Apps, app = app, active = app.packageName == activeAppPkg)
            }
            DialFeature.ACT -> listOf(
                DialSlice("torch", "TORCH", if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, active = torchOn),
                DialSlice("shot", "SHOT", Icons.Rounded.Screenshot, active = false),
                DialSlice("rot", "ROTATE", Icons.Rounded.ScreenRotation, active = autoRotateOn),
                DialSlice("lock", "LOCK", Icons.Rounded.Lock, active = false)
            )
            else -> emptyList()
        }
    }

    val defaultCenterLabel = when (curFeature) {
        DialFeature.MOD -> RingerTarget.entries[selectedModeIdx.coerceIn(0, 2)].label
        DialFeature.APP -> if (pinnedApps.isEmpty()) "NO APPS" else "${minOf(5, pinnedApps.size)} APPS"
        DialFeature.VOL -> "VOL ${(volumeFraction * 100).roundToInt()}"
        DialFeature.ACT -> "ACTIONS"
        DialFeature.AI -> "BLEND AI"
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val scale = ((config.notchWidthScale + config.notchHeightScale) * 0.5f).coerceIn(0.85f, 1.15f)
        val dialSizeDp = (268f * scale).dp
        val dialPx = with(density) { dialSizeDp.toPx() }
        val outerR = dialPx * 0.45f
        val innerR = dialPx * 0.255f
        val midR = (outerR + innerR) * 0.5f

        val cx = if (side == EdgeSide.RIGHT) wPx - dialPx * 0.5f - with(density) { 14.dp.toPx() }
        else dialPx * 0.5f + with(density) { 14.dp.toPx() }
        val minY = dialPx * 0.55f + with(density) { 24.dp.toPx() }
        val maxY = max(minY, hPx - dialPx * 0.72f - with(density) { 28.dp.toPx() })
        val cy = (hPx * centerYFraction).coerceIn(minY, maxY)

        // Centered dial container positioned toward the active edge
        Box(
            modifier = Modifier
                .offset { IntOffset((cx - dialPx * 0.5f).roundToInt(), (cy - dialPx * 0.5f).roundToInt()) }
                .size(dialSizeDp)
                .graphicsLayer {
                    alpha = reveal
                    scaleX = 0.90f + 0.10f * reveal
                    scaleY = 0.90f + 0.10f * reveal
                },
            contentAlignment = Alignment.Center
        ) {
            // Circular matte-black shell backdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(shell)
                    .border(1.dp, rim, CircleShape)
            )

            // Main radial donut canvas (VOL dual arcs, AI concentric ring, or segmented pie wedges)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(curFeature, slices, dialPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val dx = down.position.x - dialPx * 0.5f
                            val dy = down.position.y - dialPx * 0.5f
                            val dist = hypot(dx, dy)

                            if (curFeature == DialFeature.VOL) {
                                if (dist < innerR * 0.85f || dist > outerR * 1.12f) return@awaitEachGesture
                                fun applyVolBri(px: Float, py: Float) {
                                    val lx = px - dialPx * 0.5f
                                    val ly = py - dialPx * 0.5f
                                    if (ly < 0f) {
                                        // Upper arc: VOL (188° -> 352° maps 0%..100%)
                                        var deg = (atan2(ly, lx) * 180.0 / PI).toFloat()
                                        if (deg < 0f) deg += 360f
                                        val pct = ((deg - 188f) / 164f).coerceIn(0f, 1f)
                                        currentOnVol(pct)
                                        centerReadout = "VOL ${(pct * 100).roundToInt()}%"
                                        val b = (pct * 10f).toInt()
                                        if (pct <= 0.01f || pct >= 0.99f) currentOnLimit()
                                        else if (b != lastArcBucket) { lastArcBucket = b; currentOnTick() }
                                    } else {
                                        // Lower arc: BRI (172° -> 8° maps 0%..100%)
                                        var deg = (atan2(ly, lx) * 180.0 / PI).toFloat()
                                        if (deg < 0f) deg += 360f
                                        val pct = ((172f - deg) / 164f).coerceIn(0f, 1f)
                                        currentOnBri(pct)
                                        centerReadout = "BRI ${(pct * 100).roundToInt()}%"
                                        val b = (pct * 10f).toInt()
                                        if (pct <= 0.01f || pct >= 0.99f) currentOnLimit()
                                        else if (b != lastArcBucket) { lastArcBucket = b; currentOnTick() }
                                    }
                                }
                                applyVolBri(down.position.x, down.position.y)
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    applyVolBri(ch.position.x, ch.position.y)
                                    ch.consume()
                                }
                            } else if (slices.isNotEmpty() && dist in innerR..outerR) {
                                var deg = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                                if (deg < 0f) deg += 360f
                                val step = 360f / slices.size
                                val hitIdx = (deg / step).toInt().coerceIn(0, slices.lastIndex)
                                val hit = slices[hitIdx]
                                down.consume()
                                currentOnConfirm()
                                centerReadout = hit.label.uppercase()
                                when (curFeature) {
                                    DialFeature.MOD -> onSelectModeAndApply(hitIdx)
                                    DialFeature.APP -> {
                                        activeAppPkg = hit.id
                                        onLaunchApp(hit.id)
                                        onDismiss()
                                    }
                                    DialFeature.ACT -> when (hit.id) {
                                        "torch" -> onQuickAction(QuickActionType.FLASHLIGHT)
                                        "shot" -> onQuickAction(QuickActionType.SCREENSHOT)
                                        "rot" -> onQuickAction(QuickActionType.ROTATION)
                                        "lock" -> onLockScreen()
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
            ) {
                val cOffset = Offset(size.width * 0.5f, size.height * 0.5f)
                val arcRect = Rect(cOffset.x - midR, cOffset.y - midR, cOffset.x + midR, cOffset.y + midR)
                val arcStroke = outerR - innerR

                when (curFeature) {
                    DialFeature.VOL -> {
                        val sW = arcStroke * 0.48f
                        val tl = Offset(cOffset.x - midR, cOffset.y - midR)
                        val sz = Size(midR * 2f, midR * 2f)
                        // Top VOL track & value
                        drawArc(track, 188f, 164f, false, tl, sz, style = Stroke(sW, cap = StrokeCap.Round))
                        if (volumeFraction > 0.01f) {
                            drawArc(ink, 188f, 164f * volumeFraction.coerceIn(0f, 1f), false, tl, sz, style = Stroke(sW, cap = StrokeCap.Round))
                        }
                        // Bottom BRI track & value
                        drawArc(track, 172f, -164f, false, tl, sz, style = Stroke(sW, cap = StrokeCap.Round))
                        if (brightnessFraction > 0.01f) {
                            drawArc(ink, 172f, -164f * brightnessFraction.coerceIn(0f, 1f), false, tl, sz, style = Stroke(sW, cap = StrokeCap.Round))
                        }
                        // Center horizontal divider
                        drawLine(rim, Offset(cOffset.x - innerR * 0.6f, cOffset.y), Offset(cOffset.x + innerR * 0.6f, cOffset.y), 1.dp.toPx())
                    }
                    DialFeature.AI -> {
                        drawCircle(track, radius = midR, center = cOffset, style = Stroke(14.dp.toPx()))
                        drawCircle(
                            color = ink,
                            radius = midR,
                            center = cOffset,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f))
                            )
                        )
                        drawCircle(sliceOff, radius = innerR * 1.15f, center = cOffset)
                        drawCircle(rim, radius = innerR * 1.15f, center = cOffset, style = Stroke(1.dp.toPx()))
                    }
                    else -> {
                        if (slices.isNotEmpty()) {
                            val n = slices.size
                            val step = 360f / n
                            val gap = if (n <= 3) 4.8f else 3.6f
                            slices.forEachIndexed { idx, s ->
                                val startDeg = -90f + idx * step + gap * 0.5f
                                val sweepDeg = step - gap
                                val path = buildDonutWedgePath(cOffset, outerR, innerR, startDeg, sweepDeg)
                                drawPath(path = path, color = if (s.active) ink else sliceOff)
                                drawPath(path = path, color = if (s.active) ink else rim, style = Stroke(1.dp.toPx()))
                            }
                        } else {
                            drawCircle(sliceOff, radius = midR, center = cOffset, style = Stroke(arcStroke))
                        }
                        // Inner hub border
                        drawCircle(shell, radius = innerR - 4.dp.toPx(), center = cOffset)
                        drawCircle(rim, radius = innerR - 4.dp.toPx(), center = cOffset, style = Stroke(1.dp.toPx()))
                    }
                }
                // Suppress unused warning on arcRect
                arcRect.isEmpty
            }

            // Icons / app icons placed at each donut wedge centroid
            if (slices.isNotEmpty()) {
                val n = slices.size
                val step = 360.0 / n
                slices.forEachIndexed { idx, s ->
                    val midAngRad = ((-90.0 + (idx + 0.5) * step) * PI / 180.0)
                    val ix = (midR * cos(midAngRad)).toFloat()
                    val iy = (midR * sin(midAngRad)).toFloat()
                    Box(
                        modifier = Modifier.offset { IntOffset(ix.roundToInt(), iy.roundToInt()) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (s.app?.icon != null) {
                            Image(
                                bitmap = s.app.icon,
                                contentDescription = s.label,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .border(if (s.active) 2.dp else 0.dp, if (s.active) inv else Color.Transparent, CircleShape)
                            )
                        } else if (s.icon != null) {
                            Icon(
                                imageVector = s.icon,
                                contentDescription = s.label,
                                tint = if (s.active) inv else ink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Center Hub Content
            when (curFeature) {
                DialFeature.VOL -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("VOL", color = ink.copy(alpha = 0.55f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        Text("${(volumeFraction * 100).roundToInt()}%", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(6.dp))
                        Text("${(brightnessFraction * 100).roundToInt()}%", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        Text("BRI", color = ink.copy(alpha = 0.55f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                DialFeature.AI -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(ink)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    onHapticConfirm()
                                    onOpenAi()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.AutoAwesome, "Ask AI", tint = inv, modifier = Modifier.size(20.dp))
                                Text("ASK", color = inv, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(sliceOff)
                                .border(1.dp, rim, CircleShape)
                                .clickable {
                                    onHapticConfirm()
                                    onAskScreen()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("SCREEN", color = ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
                        }
                    }
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = curFeature.tag,
                            color = ink.copy(alpha = 0.52f),
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = (centerReadout.ifBlank { defaultCenterLabel }).take(10),
                            color = ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Feature Switcher Pill Bar directly below the Hakuspace Dial (`‹  MOD · APP · ...  ›`)
        if (features.size > 1) {
            val switcherY = (cy + dialPx * 0.5f + with(density) { 14.dp.toPx() })
                .coerceAtMost(hPx - with(density) { 64.dp.toPx() })
            val switcherWidthEstimate = with(density) { (76f + features.size * 44f).dp.toPx() }
            val switcherX = (cx - switcherWidthEstimate * 0.5f)
                .coerceIn(with(density) { 12.dp.toPx() }, max(with(density) { 12.dp.toPx() }, wPx - switcherWidthEstimate - with(density) { 12.dp.toPx() }))

            Row(
                modifier = Modifier
                    .offset { IntOffset(switcherX.roundToInt(), switcherY.roundToInt()) }
                    .clip(CircleShape)
                    .background(shell.copy(alpha = 0.96f))
                    .border(1.dp, rim, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            onHapticTick()
                            centerReadout = ""
                            featureIdx = (featureIdx - 1 + features.size) % features.size
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ChevronLeft, "Prev", tint = ink, modifier = Modifier.size(18.dp))
                }

                features.forEachIndexed { idx, f ->
                    val active = idx == featureIdx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) ink else Color.Transparent)
                            .clickable {
                                onHapticTick()
                                centerReadout = ""
                                featureIdx = idx
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = f.tag,
                            color = if (active) inv else ink.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            onHapticTick()
                            centerReadout = ""
                            featureIdx = (featureIdx + 1) % features.size
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ChevronRight, "Next", tint = ink, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun buildDonutWedgePath(
    center: Offset,
    outerR: Float,
    innerR: Float,
    startDeg: Float,
    sweepDeg: Float
): Path {
    val outerRect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR)
    val innerRect = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR)
    return Path().apply {
        arcTo(outerRect, startDeg, sweepDeg, forceMoveTo = true)
        arcTo(innerRect, startDeg + sweepDeg, -sweepDeg, forceMoveTo = false)
        close()
    }
}
