package com.nudge.edge.ui.notch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.AccentPreset
import com.nudge.edge.data.CapsuleFeature
import com.nudge.edge.data.CapsuleStyle
import com.nudge.edge.data.CapsuleTrigger
import com.nudge.edge.data.ConfirmMode
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.EdgeSide
import com.nudge.edge.data.HandleStyle
import com.nudge.edge.data.NotchThemeMode
import com.nudge.edge.data.OpenTriggerMode
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.QuickActionType
import com.nudge.edge.system.RingerTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Full v1.5 120Hz Compose OLED Edge Overlay:
 * - Supports both Blend Capsule (ROUNDED/FLAT/PILL) and Hakuspace Circle Dial (CIRCLE)
 * - Feature-filtered per capsule (MODE / APPS / CTRL / QUICK / AI)
 * - Enlarged APPS stage (74x208dp) larger than Mode Select (50x116dp) for clear visibility
 * - Configurable toggle gesture (PRESS / HOLD / BOTH)
 */
@Composable
fun EdgeNotchOverlay(
    config: EdgeConfig,
    stage: NotchStage,
    pinnedApps: List<InstalledAppInfo>,
    allowedFeatures: List<CapsuleFeature> = CapsuleFeature.entries.toList(),
    capsuleTrigger: CapsuleTrigger = CapsuleTrigger.PRESS,
    initialVolume: Float,
    initialBrightness: Float,
    torchOn: Boolean,
    autoRotateOn: Boolean,
    aiAvailable: Boolean,
    statusMessage: String?,
    onStageChange: (NotchStage) -> Unit,
    onApplyRinger: (RingerTarget) -> Unit,
    onLaunchApp: (String) -> Unit,
    onQuickAction: (QuickActionType) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onOpenAi: () -> Unit,
    onAskScreen: () -> Unit = {},
    onDoubleTapLock: () -> Unit,
    onHapticTick: () -> Unit,
    onHapticLimit: () -> Unit,
    onHapticStage: () -> Unit,
    onHapticCharge: (Int) -> Unit,
    onHapticConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemDark = isSystemInDarkTheme()
    val isLightNotch = when (config.notchTheme) {
        NotchThemeMode.OLED -> false
        NotchThemeMode.LIGHT -> true
        NotchThemeMode.AUTO -> !systemDark
    }

    val baseNotchColor = if (isLightNotch) Color(0xFFF4F5F8) else Color(0xFF000000)
    val notchBg = baseNotchColor.copy(alpha = config.capsuleOpacity.coerceIn(0.55f, 1.0f))
    val ink = if (isLightNotch) Color(0xFF0E1014) else Color.White
    val accent = config.accentPreset.resolve(isLightNotch)
    val onAccent = config.accentPreset.onAccent(isLightNotch)
    val inkMuted = if (isLightNotch) Color(0x380E1014) else Color(0x47FFFFFF)
    val trackColor = if (isLightNotch) Color(0x240E1014) else Color(0x29FFFFFF)
    val subtleBorder = if (isLightNotch) Color(0x1C0E1014) else Color(0x26FFFFFF)
    val labelShadow = if (isLightNotch) {
        Shadow(color = Color(0xE6FFFFFF), offset = Offset(0f, 1f), blurRadius = 10f)
    } else {
        Shadow(color = Color(0xE6000000), offset = Offset(0f, 2f), blurRadius = 12f)
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val currentConfig by rememberUpdatedState(config)
    val currentStage by rememberUpdatedState(stage)
    val currentApps by rememberUpdatedState(pinnedApps)

    var rubberDepthDp by remember { mutableFloatStateOf(0f) }
    var selectedModeIdx by remember { mutableIntStateOf(0) }
    var selectedAppIdx by remember { mutableIntStateOf((pinnedApps.size / 2).coerceAtLeast(0)) }
    var selectedActionIdx by remember { mutableIntStateOf(0) }
    var volumeFraction by remember(initialVolume) { mutableFloatStateOf(initialVolume) }
    var brightnessFraction by remember(initialBrightness) { mutableFloatStateOf(initialBrightness) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    val modePos = remember { Animatable(0f) }
    val appPos = remember { Animatable(selectedAppIdx.toFloat()) }
    val actionPos = remember { Animatable(0f) }
    val holdProgress = remember { Animatable(0f) }
    val confirmShock = remember { Animatable(0f) }
    val confirmCheckAlpha = remember { Animatable(0f) }
    val handleHoldProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var handleHoldJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(stage, config.autoDismissSeconds, interactionNonce) {
        if (stage != NotchStage.COLLAPSED && config.autoDismissSeconds > 0) {
            delay(config.autoDismissSeconds * 1000L)
            onStageChange(NotchStage.COLLAPSED)
        }
    }

    LaunchedEffect(pinnedApps.size) {
        if (pinnedApps.isNotEmpty() && selectedAppIdx >= pinnedApps.size) {
            selectedAppIdx = pinnedApps.lastIndex
            appPos.snapTo(selectedAppIdx.toFloat())
        }
    }

    val targetMetrics = NotchGeometry.targetMetrics(
        stage = stage,
        capsuleStyle = config.capsuleStyle,
        widthScale = config.notchWidthScale,
        heightScale = config.notchHeightScale,
        radiusDp = config.notchRadiusDp,
        filletSweepDp = config.filletSweepDp
    )

    val expanding = stage != NotchStage.COLLAPSED
    val shapeSpring = remember(expanding) {
        if (expanding) spring<Float>(stiffness = 300f, dampingRatio = 0.78f)
        else spring<Float>(stiffness = 380f, dampingRatio = Spring.DampingRatioNoBouncy)
    }

    val animDepthDp by animateFloatAsState((targetMetrics.depthDp + rubberDepthDp).coerceAtLeast(0f), shapeSpring, label = "depth")
    val animHalfBodyDp by animateFloatAsState(targetMetrics.halfBodyDp, shapeSpring, label = "halfB")
    val animFilletDp by animateFloatAsState(targetMetrics.filletDp, shapeSpring, label = "fillet")
    val animRadiusDp by animateFloatAsState(targetMetrics.innerRadiusDp, shapeSpring, label = "radius")
    val pressScale by animateFloatAsState(if (isHolding) 0.90f else 1.0f, spring(stiffness = 460f, dampingRatio = 0.65f), label = "press")

    val pillInsetPx = if (config.capsuleStyle == CapsuleStyle.PILL) with(density) { 8.dp.toPx() } else 0f

    fun cancelHold() {
        holdJob?.cancel(); holdJob = null; isHolding = false
        scope.launch { holdProgress.snapTo(0f) }
    }

    fun cancelHandleHold() {
        handleHoldJob?.cancel(); handleHoldJob = null
        scope.launch { handleHoldProgress.snapTo(0f) }
    }

    fun triggerConfirmVisual() {
        onHapticConfirm()
        scope.launch {
            launch { confirmShock.snapTo(0f); confirmShock.animateTo(1f, tween(420)) }
            launch { confirmCheckAlpha.snapTo(1f); delay(240); confirmCheckAlpha.animateTo(0f, tween(220)) }
        }
    }

    fun executeConfirm(targetStage: NotchStage) {
        triggerConfirmVisual()
        when (targetStage) {
            NotchStage.SOUND_MODE -> onApplyRinger(RingerTarget.entries[selectedModeIdx.coerceIn(0, 2)])
            NotchStage.APPS -> {
                val target = currentApps.getOrNull(selectedAppIdx)
                if (target != null) {
                    onLaunchApp(target.packageName)
                    scope.launch { delay(180); onStageChange(NotchStage.COLLAPSED) }
                }
            }
            NotchStage.ACTIONS -> {
                onQuickAction(QuickActionType.entries[selectedActionIdx.coerceIn(0, 2)])
            }
            else -> Unit
        }
    }

    fun startHoldConfirm() {
        cancelHold(); isHolding = true; onHapticCharge(0)
        holdJob = scope.launch {
            val totalMs = currentConfig.holdDurationMs.coerceIn(300, 900).toLong()
            val steps = 36
            val frameMs = (totalMs / steps).coerceAtLeast(8L)
            var pulseStage = 0
            for (s in 1..steps) {
                delay(frameMs)
                val p = s.toFloat() / steps.toFloat()
                holdProgress.snapTo(p)
                if (p >= 0.35f && pulseStage == 0) { pulseStage = 1; onHapticCharge(1) }
                else if (p >= 0.68f && pulseStage == 1) { pulseStage = 2; onHapticCharge(2) }
                else if (p >= 0.90f && pulseStage == 2) { pulseStage = 3; onHapticTick() }
            }
            isHolding = false; holdProgress.snapTo(0f)
            executeConfirm(currentStage)
        }
    }

    fun startHandleHoldOpen() {
        cancelHandleHold(); onHapticCharge(0)
        handleHoldJob = scope.launch {
            val totalMs = currentConfig.holdDurationMs.coerceIn(300, 900).toLong()
            val steps = 30
            val frameMs = (totalMs / steps).coerceAtLeast(8L)
            for (s in 1..steps) {
                delay(frameMs)
                handleHoldProgress.snapTo(s.toFloat() / steps.toFloat())
            }
            handleHoldProgress.snapTo(0f)
            onHapticStage()
            onStageChange(NotchStage.SOUND_MODE)
        }
    }

    fun modeIconColor(target: RingerTarget, isCentered: Boolean): Color {
        if (!config.semanticModeColors) return ink
        if (!isCentered && target != RingerTarget.SILENT) return ink
        return when (target) {
            RingerTarget.SILENT -> Color(0xFFFF3B30)
            RingerTarget.VIBRATE -> Color(0xFFF5A623)
            RingerTarget.NORMAL -> ink
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWPx = with(density) { maxWidth.toPx() }
        val screenHPx = with(density) { maxHeight.toPx() }
        val depthPx = with(density) { animDepthDp.dp.toPx() }
        val halfBodyPx = with(density) { animHalfBodyDp.dp.toPx() }
        val filletPx = with(density) { animFilletDp.dp.toPx() }
        val radiusPx = with(density) { animRadiusDp.dp.toPx() }

        val marginPx = if (stage == NotchStage.COLLAPSED) {
            with(density) { 46.dp.toPx() }
        } else {
            max(halfBodyPx + filletPx, with(density) { 104.dp.toPx() }) + with(density) { 20.dp.toPx() }
        }
        val targetCenterYPx = (screenHPx * config.yOffsetFraction)
            .coerceIn(marginPx, max(marginPx, screenHPx - marginPx))
        val centerYPx by animateFloatAsState(targetCenterYPx, spring(stiffness = 280f, dampingRatio = 0.85f), label = "centerY")

        // Outside tap dismiss
        if (stage != NotchStage.COLLAPSED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        cancelHold(); onHapticStage(); onStageChange(NotchStage.COLLAPSED)
                    }
            )
        }

        val enabledStages = remember(allowedFeatures, aiAvailable) {
            allowedFeatures.mapNotNull { f ->
                when (f) {
                    CapsuleFeature.MODE -> NotchStage.SOUND_MODE
                    CapsuleFeature.APPS -> NotchStage.APPS
                    CapsuleFeature.CTRL -> NotchStage.CONTROLS
                    CapsuleFeature.QUICK -> NotchStage.ACTIONS
                    CapsuleFeature.AI -> if (aiAvailable) NotchStage.AI else null
                }
            }.ifEmpty { listOf(NotchStage.SOUND_MODE) }
        }

        val labelText = when (stage) {
            NotchStage.SOUND_MODE -> RingerTarget.entries[selectedModeIdx.coerceIn(0, 2)].label
            NotchStage.APPS -> pinnedApps.getOrNull(selectedAppIdx)?.label?.uppercase() ?: "APPS"
            NotchStage.CONTROLS -> "CTRL"
            NotchStage.ACTIONS -> QuickActionType.entries[selectedActionIdx.coerceIn(0, 2)].label
            NotchStage.AI -> "BLEND AI"
            NotchStage.COLLAPSED -> ""
        }

        // PURE B&W BEZEL-MELTED EDGE-BLENDED CIRCLE DIAL
        if (stage != NotchStage.COLLAPSED && config.capsuleStyle == CapsuleStyle.CIRCLE) {
            EdgeBlendedCircleOverlay(
                config = config,
                side = config.edgeSide,
                centerYFraction = config.yOffsetFraction,
                isLightNotch = isLightNotch,
                pinnedApps = pinnedApps,
                allowedFeatures = allowedFeatures,
                selectedModeIdx = selectedModeIdx,
                volumeFraction = volumeFraction,
                brightnessFraction = brightnessFraction,
                torchOn = torchOn,
                autoRotateOn = autoRotateOn,
                aiAvailable = aiAvailable,
                onSelectModeAndApply = { idx ->
                    interactionNonce++
                    selectedModeIdx = idx
                    onApplyRinger(RingerTarget.entries[idx.coerceIn(0, 2)])
                },
                onLaunchApp = { pkg ->
                    interactionNonce++
                    onLaunchApp(pkg)
                },
                onQuickAction = { act ->
                    interactionNonce++
                    onQuickAction(act)
                },
                onLockScreen = {
                    interactionNonce++
                    onDoubleTapLock()
                },
                onVolumeChange = {
                    interactionNonce++
                    volumeFraction = it
                    onVolumeChange(it)
                },
                onBrightnessChange = {
                    interactionNonce++
                    brightnessFraction = it
                    onBrightnessChange(it)
                },
                onOpenAi = {
                    interactionNonce++
                    onOpenAi()
                },
                onAskScreen = {
                    interactionNonce++
                    onAskScreen()
                },
                onDismiss = {
                    onStageChange(NotchStage.COLLAPSED)
                },
                onHapticTick = onHapticTick,
                onHapticLimit = onHapticLimit,
                onHapticConfirm = onHapticConfirm
            )
        } else if (stage != NotchStage.COLLAPSED && depthPx > 0.8f) {
            // STANDARD CAPSULE MODES: ROUNDED / FLAT / PILL
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = NotchGeometry.buildCapsulePath(
                    size = size, side = config.edgeSide, style = config.capsuleStyle,
                    centerYPx = centerYPx, depthPx = depthPx, halfBodyPx = halfBodyPx,
                    filletPx = filletPx, radiusPx = radiusPx, pillInsetPx = pillInsetPx
                )
                if (config.edgeGlowEnabled) {
                    val glowTint = if (config.accentPreset == AccentPreset.PURE) ink else accent
                    drawPath(path, glowTint.copy(alpha = 0.14f), style = Stroke(with(density) { 7.dp.toPx() }))
                    drawPath(path, glowTint.copy(alpha = 0.30f), style = Stroke(with(density) { 2.6.dp.toPx() }))
                }
                drawPath(path, notchBg)
                if (isLightNotch || config.capsuleStyle == CapsuleStyle.PILL) {
                    drawPath(path, subtleBorder, style = Stroke(with(density) { 0.9.dp.toPx() }))
                }
            }

            if (config.showFloatingLabel && labelText.isNotEmpty() && animDepthDp > 24f) {
                Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = ((animDepthDp - 24f) / 18f).coerceIn(0f, 1f) }) {
                    AnimatedContent(
                        targetState = labelText,
                        transitionSpec = {
                            (fadeIn(tween(150)) + slideInVertically { it / 4 }) togetherWith
                                (fadeOut(tween(120)) + slideOutVertically { -it / 4 })
                        },
                        modifier = Modifier
                            .align(if (config.edgeSide == EdgeSide.RIGHT) Alignment.TopEnd else Alignment.TopStart)
                            .offset {
                                val edgePad = depthPx + pillInsetPx + 12.dp.toPx()
                                val x = if (config.edgeSide == EdgeSide.RIGHT) -edgePad.roundToInt() else edgePad.roundToInt()
                                IntOffset(x, (centerYPx - 8.dp.toPx()).roundToInt())
                            },
                        label = "floatingLabel"
                    ) { text ->
                        Text(
                            text = text,
                            style = TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.0.sp, shadow = labelShadow),
                            maxLines = 1
                        )
                    }
                }
            }

            val clipShape = NotchClipShape(
                side = config.edgeSide, style = config.capsuleStyle,
                centerYPx = centerYPx, depthPx = depthPx, halfBodyPx = halfBodyPx,
                filletPx = filletPx, radiusPx = radiusPx, pillInsetPx = pillInsetPx
            )

            Box(modifier = Modifier.fillMaxSize().clip(clipShape)) {
                val safePadYPx = min(halfBodyPx * 0.10f, with(density) { 5.dp.toPx() })
                val boxTopPx = centerYPx - halfBodyPx + safePadYPx
                val boxHPx = max(0f, (halfBodyPx - safePadYPx) * 2f)
                val boxLeftPx = if (config.edgeSide == EdgeSide.RIGHT) screenWPx - depthPx - pillInsetPx else pillInsetPx

                Box(
                    modifier = Modifier
                        .offset { IntOffset(boxLeftPx.roundToInt(), boxTopPx.roundToInt()) }
                        .width(with(density) { depthPx.toDp() })
                        .height(with(density) { boxHPx.toDp() })
                        .pointerInput(stage, config.edgeSide, capsuleTrigger, config.holdDurationMs, pinnedApps.size, enabledStages) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                interactionNonce++
                                val startStage = currentStage
                                if (startStage == NotchStage.COLLAPSED) return@awaitEachGesture

                                val itemCount = when (startStage) {
                                    NotchStage.SOUND_MODE, NotchStage.ACTIONS -> 3
                                    NotchStage.APPS -> currentApps.size
                                    else -> 0
                                }
                                val spacingPx = with(density) {
                                    (if (startStage == NotchStage.APPS) 36f else 32f).dp.toPx() * currentConfig.notchHeightScale
                                }
                                val startPos = when (startStage) {
                                    NotchStage.SOUND_MODE -> selectedModeIdx.toFloat()
                                    NotchStage.APPS -> selectedAppIdx.toFloat()
                                    NotchStage.ACTIONS -> selectedActionIdx.toFloat()
                                    else -> 0f
                                }
                                val allowHold = capsuleTrigger != CapsuleTrigger.PRESS
                                val allowSlideRel = capsuleTrigger != CapsuleTrigger.HOLD
                                var dragAxis: Char? = null
                                var accumX = 0f; var accumY = 0f; var movedV = false

                                if (allowHold && itemCount > 0) startHoldConfirm()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (dragAxis == 'v' && itemCount > 0) {
                                            val snap = when (startStage) {
                                                NotchStage.SOUND_MODE -> selectedModeIdx.toFloat()
                                                NotchStage.APPS -> selectedAppIdx.toFloat()
                                                else -> selectedActionIdx.toFloat()
                                            }
                                            scope.launch {
                                                val anim = when (startStage) {
                                                    NotchStage.SOUND_MODE -> modePos
                                                    NotchStage.APPS -> appPos
                                                    else -> actionPos
                                                }
                                                anim.animateTo(snap, spring(stiffness = 340f, dampingRatio = 0.78f))
                                            }
                                            if (allowSlideRel && movedV) executeConfirm(startStage)
                                        }
                                        rubberDepthDp = 0f; cancelHold(); break
                                    }
                                    val delta = change.positionChange()
                                    accumX += delta.x; accumY += delta.y
                                    if (dragAxis == null && hypot(accumX, accumY) > with(density) { 8.dp.toPx() }) {
                                        dragAxis = if (abs(accumX) > abs(accumY) * 1.15f) 'h' else 'v'
                                        cancelHold()
                                    }
                                    if (dragAxis == 'h') {
                                        val inwardPx = if (currentConfig.edgeSide == EdgeSide.RIGHT) -accumX else accumX
                                        rubberDepthDp = with(density) { inwardPx.toDp().value * 0.38f }.coerceIn(-18f, 22f)
                                        if (abs(inwardPx) > with(density) { 38.dp.toPx() }) {
                                            rubberDepthDp = 0f
                                            val curIdx = enabledStages.indexOf(startStage).coerceAtLeast(0)
                                            val next = if (inwardPx > 0) {
                                                enabledStages[(curIdx + 1).coerceAtMost(enabledStages.lastIndex)]
                                            } else {
                                                if (curIdx == 0) NotchStage.COLLAPSED else enabledStages[curIdx - 1]
                                            }
                                            if (next != startStage) { onHapticStage(); onStageChange(next) }
                                            change.consume(); break
                                        }
                                    } else if (dragAxis == 'v' && itemCount > 0) {
                                        movedV = true
                                        val raw = startPos - (accumY / spacingPx)
                                        val maxIdx = (itemCount - 1).toFloat()
                                        val elastic = when {
                                            raw < 0f -> raw * 0.28f
                                            raw > maxIdx -> maxIdx + (raw - maxIdx) * 0.28f
                                            else -> raw
                                        }
                                        val snapped = elastic.roundToInt().coerceIn(0, itemCount - 1)
                                        scope.launch {
                                            when (startStage) {
                                                NotchStage.SOUND_MODE -> {
                                                    modePos.snapTo(elastic)
                                                    if (snapped != selectedModeIdx) { selectedModeIdx = snapped; onHapticTick() }
                                                }
                                                NotchStage.APPS -> {
                                                    appPos.snapTo(elastic)
                                                    if (snapped != selectedAppIdx) { selectedAppIdx = snapped; onHapticTick() }
                                                }
                                                NotchStage.ACTIONS -> {
                                                    actionPos.snapTo(elastic)
                                                    if (snapped != selectedActionIdx) { selectedActionIdx = snapped; onHapticTick() }
                                                }
                                                else -> Unit
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                ) {
                    // Micro segmented stage indicator pips (filtered to enabled features)
                    if (animDepthDp > 24f && enabledStages.size > 1) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(if (config.edgeSide == EdgeSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart)
                                .padding(horizontal = 3.dp)
                        ) {
                            enabledStages.forEach { s ->
                                val active = s == stage
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(if (active) 10.dp else 3.dp)
                                        .clip(CircleShape)
                                        .background(if (active) accent else inkMuted)
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            cancelHold(); interactionNonce++; onHapticStage(); onStageChange(s)
                                        }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                end = if (config.edgeSide == EdgeSide.RIGHT) 6.dp else 0.dp,
                                start = if (config.edgeSide == EdgeSide.LEFT) 6.dp else 0.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when (stage) {
                            NotchStage.SOUND_MODE, NotchStage.APPS, NotchStage.ACTIONS -> {
                                val itemCount = when (stage) {
                                    NotchStage.APPS -> pinnedApps.size
                                    else -> 3
                                }
                                val activePos = when (stage) {
                                    NotchStage.SOUND_MODE -> modePos.value
                                    NotchStage.APPS -> appPos.value
                                    else -> actionPos.value
                                }
                                val spacingDp = (if (stage == NotchStage.APPS) 36f else 32f) * config.notchHeightScale
                                val ringAccent = if (stage == NotchStage.SOUND_MODE && config.semanticModeColors) {
                                    modeIconColor(RingerTarget.entries[selectedModeIdx.coerceIn(0, 2)], true)
                                } else accent

                                Canvas(modifier = Modifier.size(if (stage == NotchStage.APPS) 52.dp else 44.dp)) {
                                    val c = center
                                    drawCircle(
                                        brush = Brush.radialGradient(listOf(ringAccent.copy(alpha = if (isHolding) 0.25f else 0.14f), Color.Transparent), c, size.minDimension * 0.5f),
                                        center = c, radius = size.minDimension * 0.5f
                                    )
                                    val r = size.minDimension * 0.40f
                                    drawCircle(trackColor, r, c, style = Stroke(1.6.dp.toPx()))
                                    if (holdProgress.value > 0.01f) {
                                        drawArc(ringAccent, -90f, 360f * holdProgress.value, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                                    }
                                    if (confirmShock.value in 0.01f..0.99f) {
                                        drawCircle(ringAccent.copy(alpha = (1f - confirmShock.value) * 0.7f), r * (0.85f + confirmShock.value * 0.75f), c, style = Stroke(1.6.dp.toPx()))
                                    }
                                }

                                if (confirmCheckAlpha.value > 0.05f) {
                                    Icon(Icons.Rounded.Check, null, tint = ringAccent, modifier = Modifier.size(16.dp).graphicsLayer { alpha = confirmCheckAlpha.value })
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(
                                                Brush.verticalGradient(0f to Color.Transparent, 0.16f to Color.Black, 0.84f to Color.Black, 1f to Color.Transparent),
                                                blendMode = BlendMode.DstIn
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    for (idx in 0 until itemCount) {
                                        val dist = idx - activePos
                                        val absD = abs(dist)
                                        val sc = (when {
                                            absD < 1f -> 1.28f - absD * 0.56f
                                            absD < 2f -> 0.72f - (absD - 1f) * 0.16f
                                            else -> max(0.42f, 0.56f - (absD - 2f) * 0.14f)
                                        }) * (if (absD < 0.2f) pressScale else 1f)
                                        val al = when {
                                            absD < 1f -> 1f - absD * 0.44f
                                            absD < 2f -> 0.56f - (absD - 1f) * 0.28f
                                            else -> max(0f, 0.28f * (1f - (absD - 2f) / 0.85f))
                                        }
                                        val boxSz = if (stage == NotchStage.APPS) 28.dp else 22.dp
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(0, with(density) { (dist * spacingDp).dp.toPx() }.roundToInt()) }
                                                .size(boxSz)
                                                .graphicsLayer { scaleX = sc; scaleY = sc; alpha = al * (1f - confirmCheckAlpha.value * 0.85f) }
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                    interactionNonce++
                                                    when (stage) {
                                                        NotchStage.SOUND_MODE -> {
                                                            if (idx != selectedModeIdx) {
                                                                selectedModeIdx = idx; onHapticTick()
                                                                scope.launch { modePos.animateTo(idx.toFloat(), spring(340f, 0.78f)) }
                                                            }
                                                            if (capsuleTrigger != CapsuleTrigger.HOLD) executeConfirm(stage)
                                                        }
                                                        NotchStage.APPS -> {
                                                            if (idx != selectedAppIdx) {
                                                                selectedAppIdx = idx; onHapticTick()
                                                                scope.launch { appPos.animateTo(idx.toFloat(), spring(340f, 0.78f)) }
                                                            }
                                                            if (capsuleTrigger != CapsuleTrigger.HOLD) executeConfirm(stage)
                                                        }
                                                        NotchStage.ACTIONS -> {
                                                            if (idx != selectedActionIdx) {
                                                                selectedActionIdx = idx; onHapticTick()
                                                                scope.launch { actionPos.animateTo(idx.toFloat(), spring(340f, 0.78f)) }
                                                            }
                                                            if (capsuleTrigger != CapsuleTrigger.HOLD) executeConfirm(stage)
                                                        }
                                                        else -> Unit
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (stage) {
                                                NotchStage.SOUND_MODE -> {
                                                    val t = RingerTarget.entries[idx]
                                                    val vec = when (t) {
                                                        RingerTarget.NORMAL -> Icons.Rounded.NotificationsActive
                                                        RingerTarget.VIBRATE -> Icons.Rounded.Vibration
                                                        RingerTarget.SILENT -> Icons.Rounded.NotificationsOff
                                                    }
                                                    Icon(vec, t.label, tint = modeIconColor(t, idx == selectedModeIdx), modifier = Modifier.size(16.dp))
                                                }
                                                NotchStage.APPS -> {
                                                    val app = pinnedApps.getOrNull(idx)
                                                    if (app?.icon != null) Image(app.icon, app.label, modifier = Modifier.size(24.dp).clip(CircleShape))
                                                    else Icon(Icons.Rounded.Apps, app?.label, tint = ink, modifier = Modifier.size(20.dp))
                                                }
                                                NotchStage.ACTIONS -> {
                                                    val act = QuickActionType.entries[idx]
                                                    val vec = when (act) {
                                                        QuickActionType.FLASHLIGHT -> if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
                                                        QuickActionType.SCREENSHOT -> Icons.Rounded.Screenshot
                                                        QuickActionType.ROTATION -> Icons.Rounded.ScreenRotation
                                                    }
                                                    val t = if ((act == QuickActionType.FLASHLIGHT && torchOn) || (act == QuickActionType.ROTATION && autoRotateOn)) accent else ink
                                                    Icon(vec, act.label, tint = t, modifier = Modifier.size(16.dp))
                                                }
                                                else -> Unit
                                            }
                                        }
                                    }
                                }

                                // Tiny AI spark chip tucked at bottom of Actions stage on 'ai' flavor
                                if (stage == NotchStage.ACTIONS && aiAvailable) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.20f))
                                            .clickable { interactionNonce++; onHapticStage(); onOpenAi() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, "AI", tint = accent, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }

                            NotchStage.CONTROLS -> {
                                // ENLARGED 34x74dp stacked TOP (Volume) & BOTTOM (Brightness) pills inside 68x196dp capsule!
                                val pillScale = min(config.notchWidthScale, config.notchHeightScale).coerceIn(0.80f, 1.24f)
                                val fillColor = if (config.accentPreset == AccentPreset.PURE) ink else accent
                                val overFill = if (config.accentPreset == AccentPreset.PURE) (if (isLightNotch) Color.White else Color.Black) else onAccent

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.graphicsLayer { scaleX = pillScale; scaleY = pillScale }
                                ) {
                                    VerticalControlPill(
                                        fraction = volumeFraction, isLightNotch = isLightNotch,
                                        fillColor = fillColor, overFillInk = overFill, showPercent = config.showSliderPercent,
                                        icon = { tint ->
                                            val vec = when {
                                                volumeFraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                                                volumeFraction < 0.55f -> Icons.AutoMirrored.Rounded.VolumeDown
                                                else -> Icons.AutoMirrored.Rounded.VolumeUp
                                            }
                                            Icon(vec, "Volume", tint = tint, modifier = Modifier.size(13.dp))
                                        },
                                        onFractionChange = { next, hitLimit, bucketChanged ->
                                            interactionNonce++; volumeFraction = next; onVolumeChange(next)
                                            if (hitLimit) onHapticLimit() else if (bucketChanged) onHapticTick()
                                        }
                                    )

                                    Box(modifier = Modifier.width(16.dp).height(1.dp).clip(CircleShape).background(if (isLightNotch) Color(0x280E1014) else Color(0x33FFFFFF)))

                                    VerticalControlPill(
                                        fraction = brightnessFraction, isLightNotch = isLightNotch,
                                        fillColor = fillColor, overFillInk = overFill, showPercent = config.showSliderPercent,
                                        icon = { tint -> Icon(Icons.Rounded.WbSunny, "Brightness", tint = tint, modifier = Modifier.size(13.dp)) },
                                        onFractionChange = { next, hitLimit, bucketChanged ->
                                            interactionNonce++; brightnessFraction = next; onBrightnessChange(next)
                                            if (hitLimit) onHapticLimit() else if (bucketChanged) onHapticTick()
                                        }
                                    )
                                }
                            }

                            NotchStage.AI -> {
                                val invCol = config.accentPreset.onAccent(isLightNotch)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                            .clickable {
                                                onHapticConfirm()
                                                onOpenAi()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Rounded.AutoAwesome, "Ask AI", tint = invCol, modifier = Modifier.size(16.dp))
                                            Text("ASK", color = invCol, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(trackColor)
                                            .border(1.dp, subtleBorder, CircleShape)
                                            .clickable {
                                                onHapticConfirm()
                                                onAskScreen()
                                            }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Text("SCREEN", color = ink, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }

                            NotchStage.COLLAPSED -> Unit
                        }
                    }
                }
            }
        }

        // Stage 0: Idle Edge Handle Capsule
        if (stage == NotchStage.COLLAPSED) {
            val handleLengthDp = config.handleLengthDp.coerceIn(24f, 92f).dp
            val handleGapDp = config.handleEdgeGapDp.coerceIn(0f, 8f).dp
            val handleColor = if (config.accentPreset == AccentPreset.PURE) ink else accent
            val zoneHeightDp = max(72f, config.handleLengthDp + 28f).dp

            Box(
                modifier = Modifier
                    .align(if (config.edgeSide == EdgeSide.RIGHT) Alignment.TopEnd else Alignment.TopStart)
                    .offset { IntOffset(0, (centerYPx - with(density) { (zoneHeightDp / 2).toPx() }).roundToInt()) }
                    .width(30.dp)
                    .height(zoneHeightDp)
                    .pointerInput(config.edgeSide, config.doubleTapLockEnabled, config.openTriggerMode, config.holdDurationMs) {
                        detectTapGestures(
                            onDoubleTap = { if (currentConfig.doubleTapLockEnabled) onDoubleTapLock() },
                            onTap = {
                                if (currentConfig.openTriggerMode != OpenTriggerMode.LONG_PRESS) {
                                    onHapticStage(); onStageChange(NotchStage.SOUND_MODE)
                                }
                            }
                        )
                    }
                    .pointerInput(config.edgeSide, config.openTriggerMode, config.holdDurationMs) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val allowSlide = currentConfig.openTriggerMode != OpenTriggerMode.LONG_PRESS
                            val allowHold = currentConfig.openTriggerMode != OpenTriggerMode.SLIDE
                            var accumX = 0f; var accumY = 0f
                            if (allowHold) startHandleHoldOpen()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) { rubberDepthDp = 0f; cancelHandleHold(); break }
                                val d = change.positionChange()
                                accumX += d.x; accumY += d.y
                                val inward = if (currentConfig.edgeSide == EdgeSide.RIGHT) -accumX else accumX
                                if (hypot(accumX, accumY) > with(density) { 8.dp.toPx() }) cancelHandleHold()
                                if (allowSlide && inward > 4f) rubberDepthDp = with(density) { inward.toDp().value * 0.65f }.coerceAtMost(24f)
                                if (allowSlide && inward > with(density) { 18.dp.toPx() }) {
                                    rubberDepthDp = 0f; cancelHandleHold(); onHapticStage(); onStageChange(NotchStage.SOUND_MODE)
                                    change.consume(); break
                                }
                            }
                        }
                    },
                contentAlignment = if (config.edgeSide == EdgeSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(modifier = Modifier.padding(horizontal = handleGapDp).alpha(config.handleOpacity), contentAlignment = Alignment.Center) {
                    if (config.handleStyle == HandleStyle.GLOW) {
                        Box(
                            modifier = Modifier.width((config.handleWidthDp + 6f).dp).height((config.handleLengthDp + 8f).dp).clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, handleColor.copy(0.45f), Color.Transparent)))
                        )
                    }
                    val pillMod = Modifier.width(config.handleWidthDp.dp).height(handleLengthDp).clip(CircleShape)
                    if (config.handleStyle == HandleStyle.OUTLINE) Box(pillMod.border(1.2.dp, handleColor, CircleShape))
                    else Box(pillMod.background(handleColor))

                    if (handleHoldProgress.value > 0.02f) {
                        Box(Modifier.width((config.handleWidthDp + 2f).dp).height(handleLengthDp * handleHoldProgress.value).clip(CircleShape).background(accent))
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 52.dp)
                    .clip(CircleShape)
                    .background(if (isLightNotch) Color.White else Color.Black)
                    .border(0.8.dp, subtleBorder, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(statusMessage, color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
            }
        }
    }
}

@Composable
fun InlineCapsulePreview(
    config: EdgeConfig,
    modifier: Modifier = Modifier
) {
    val systemDark = isSystemInDarkTheme()
    val isLightNotch = when (config.notchTheme) {
        NotchThemeMode.OLED -> false
        NotchThemeMode.LIGHT -> true
        NotchThemeMode.AUTO -> !systemDark
    }
    val backdrop = if (isLightNotch) {
        Brush.linearGradient(listOf(Color(0xFFDADADA), Color(0xFFECECEC)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF141414), Color(0xFF242424)))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(backdrop),
        contentAlignment = Alignment.Center
    ) {
        if (config.capsuleStyle == CapsuleStyle.CIRCLE) {
            val fill = if (isLightNotch) Color.White else Color.Black
            val ink = config.accentPreset.resolve(isLightNotch)
            val track = if (isLightNotch) Color(0x28000000) else Color(0x32FFFFFF)
            val density = LocalDensity.current

            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = with(density) { 58.dp.toPx() }
                val cy = size.height * 0.5f
                val cx = if (config.edgeSide == EdgeSide.RIGHT) size.width - r * 0.12f else r * 0.12f
                drawCircle(color = fill, radius = r, center = Offset(cx, cy))
                drawCircle(color = track, radius = r, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))

                val rArc = r * 0.84f
                val tl = Offset(cx - rArc, cy - rArc)
                val sz = Size(rArc * 2f, rArc * 2f)
                val stroke = 5.dp.toPx()
                if (config.edgeSide == EdgeSide.RIGHT) {
                    drawArc(track, 185f, 65f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(ink, 185f, 47f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(track, 175f, -65f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(ink, 175f, -40f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                } else {
                    drawArc(track, 355f, -65f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(ink, 355f, -47f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(track, 5f, 65f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(ink, 5f, 40f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                val hubX = if (config.edgeSide == EdgeSide.RIGHT) cx - r * 0.30f else cx + r * 0.30f
                drawCircle(color = ink, radius = 9.dp.toPx(), center = Offset(hubX, cy))
            }
            if (config.showFloatingLabel) {
                Text(
                    text = "EDGE CIRCLE",
                    color = ink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp,
                    modifier = Modifier
                        .align(if (config.edgeSide == EdgeSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart)
                        .offset {
                            val gap = 74.dp.toPx().roundToInt()
                            IntOffset(if (config.edgeSide == EdgeSide.RIGHT) -gap else gap, 0)
                        }
                )
            }
        } else {
            val baseBg = if (isLightNotch) Color(0xFFFFFFFF) else Color(0xFF000000)
            val fill = baseBg.copy(alpha = config.capsuleOpacity.coerceIn(0.55f, 1.0f))
            val ink = if (isLightNotch) Color(0xFF000000) else Color.White
            val accent = config.accentPreset.resolve(isLightNotch)
            val density = LocalDensity.current

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val hPx = with(density) { maxHeight.toPx() }
                val metrics = NotchGeometry.targetMetrics(NotchStage.CONTROLS, config.capsuleStyle, config.notchWidthScale, config.notchHeightScale, config.notchRadiusDp, config.filletSweepDp)
                val sc = 0.56f
                val depthPx = with(density) { (metrics.depthDp * sc).dp.toPx() }
                val halfBodyPx = with(density) { (metrics.halfBodyDp * sc).dp.toPx() }.coerceAtMost(hPx * 0.42f)
                val filletPx = with(density) { (metrics.filletDp * sc).dp.toPx() }.coerceAtMost(hPx * 0.22f)
                val radiusPx = with(density) { (metrics.innerRadiusDp * sc).dp.toPx() }
                val insetPx = if (config.capsuleStyle == CapsuleStyle.PILL) with(density) { 8.dp.toPx() } else 0f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = NotchGeometry.buildCapsulePath(size, config.edgeSide, config.capsuleStyle, hPx * 0.5f, depthPx, halfBodyPx, filletPx, radiusPx, insetPx)
                    if (config.edgeGlowEnabled) {
                        drawPath(path, accent.copy(0.28f), style = Stroke(with(density) { 4.dp.toPx() }))
                    }
                    drawPath(path, fill)
                }

                if (config.showFloatingLabel) {
                    Text(
                        text = "CTRL",
                        color = ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.8.sp,
                        modifier = Modifier
                            .align(if (config.edgeSide == EdgeSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart)
                            .offset {
                                val gap = (depthPx + insetPx + 10.dp.toPx()).roundToInt()
                                IntOffset(if (config.edgeSide == EdgeSide.RIGHT) -gap else gap, 0)
                            }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "${config.capsuleStyle.label} · Open: ${config.openTriggerMode.label} · Pick: ${config.confirmMode.label}",
                color = Color.White,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun VerticalControlPill(
    fraction: Float,
    isLightNotch: Boolean,
    fillColor: Color,
    overFillInk: Color,
    showPercent: Boolean,
    icon: @Composable (Color) -> Unit,
    onFractionChange: (next: Float, hitLimit: Boolean, bucketChanged: Boolean) -> Unit
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val percent = (clamped * 100f).roundToInt()
    val troughColor = if (isLightNotch) Color(0xFFDFE3EA) else Color(0xFF19191E)
    val overTroughInk = if (isLightNotch) Color(0xFF0E1014) else Color.White
    val overTroughMuted = if (isLightNotch) Color(0xB30E1014) else Color(0xB8FFFFFF)
    val pctColor = if (percent >= 78) overFillInk else overTroughMuted
    val iconColor = if (percent > 22) overFillInk else overTroughInk

    var lastValue by remember { mutableFloatStateOf(clamped) }
    var hitBoundarySent by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(34.dp)
            .height(74.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(troughColor)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    fun update(yPx: Float) {
                        val next = (1f - (yPx / size.height.toFloat())).coerceIn(0f, 1f)
                        val prevBucket = (lastValue * 8f).toInt()
                        val nextBucket = (next * 8f).toInt()
                        val atLimit = next <= 0.005f || next >= 0.995f
                        val fireLimit = atLimit && !hitBoundarySent
                        hitBoundarySent = atLimit
                        lastValue = next
                        onFractionChange(next, fireLimit, prevBucket != nextBucket && !atLimit)
                    }
                    update(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position.y)
                        change.consume()
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height((74f * clamped).dp)
                .clip(RoundedCornerShape(999.dp))
                .background(fillColor)
        )
        if (showPercent) {
            Text(
                text = "$percent",
                color = pctColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
            )
        }
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)) {
            icon(iconColor)
        }
    }
}

private fun hypot(x: Float, y: Float): Float = sqrt(x * x + y * y)
