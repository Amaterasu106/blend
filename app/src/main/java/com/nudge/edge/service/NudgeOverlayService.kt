package com.nudge.edge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.DragEvent
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nudge.edge.MainActivity
import com.nudge.edge.R
import com.nudge.edge.ai.AiCommandResult
import com.nudge.edge.ai.AiFlavorImpl
import com.nudge.edge.data.CapsuleFeature
import com.nudge.edge.data.CapsuleHandleShape
import com.nudge.edge.data.CapsuleItem
import com.nudge.edge.data.CapsuleRole
import com.nudge.edge.data.CapsuleStyle
import com.nudge.edge.data.CapsuleTrigger
import com.nudge.edge.data.CapsuleUiMode
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.EdgeSide
import com.nudge.edge.data.NotchThemeMode
import com.nudge.edge.data.PreferencesRepository
import com.nudge.edge.system.HapticEngine
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.QuickActionType
import com.nudge.edge.system.QuickActionsController
import com.nudge.edge.system.RingerApplyResult
import com.nudge.edge.system.RingerTarget
import com.nudge.edge.system.SystemControllers
import com.nudge.edge.ui.notch.EdgeNotchOverlay
import com.nudge.edge.ui.notch.NotchStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Foreground Overlay Service managing:
 * - Unlimited simultaneous lightweight floating/edge CapsuleItem handle windows (tap to open, long-press drag to place anywhere)
 * - Fullscreen expanded overlay window for the Edge-Blended Circle Dial, S-Curve capsules, and Floating AI Bubble
 * - API 29+ system gesture exclusion rects on edge handles
 * - Live BroadcastReceiver sync for Volume & Ringer changes
 * - Drag-and-drop text onto any capsule -> opens AI Bubble pre-filled ('ai' flavor)
 */
class NudgeOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var repository: PreferencesRepository
    private lateinit var haptics: HapticEngine
    private lateinit var controllers: SystemControllers
    private lateinit var quickActions: QuickActionsController
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var expandedView: ComposeView? = null
    private val handleViews = LinkedHashMap<String, ComposeView>()
    private val handleParams = LinkedHashMap<String, WindowManager.LayoutParams>()

    private var currentConfig: EdgeConfig = EdgeConfig()
    private var pinnedApps by mutableStateOf<List<InstalledAppInfo>>(emptyList())
    private var allInstalledApps: List<InstalledAppInfo> = emptyList()
    private var currentStage by mutableStateOf(NotchStage.COLLAPSED)
    private var activeSide by mutableStateOf(EdgeSide.RIGHT)
    private var activeYFraction by mutableFloatStateOf(0.50f)
    private var activeForceStyle by mutableStateOf<CapsuleStyle?>(null)
    private var activeFeatures by mutableStateOf<List<CapsuleFeature>>(CapsuleFeature.entries)
    private var activeTrigger by mutableStateOf(CapsuleTrigger.PRESS)
    private var volumeFraction by mutableFloatStateOf(0.6f)
    private var brightnessFraction by mutableFloatStateOf(0.75f)
    private var torchOn by mutableStateOf(false)
    private var autoRotateOn by mutableStateOf(false)
    private var showAiBubble by mutableStateOf(false)
    private var showScreenAsk by mutableStateOf(false)
    private var capturedScreenBitmap by mutableStateOf<android.graphics.Bitmap?>(null)
    private var aiPrefilledText by mutableStateOf<String?>(null)
    private var aiAttachedImageB64 by mutableStateOf<String?>(null)
    private var aiAttachedImageLabel by mutableStateOf<String?>(null)
    private var statusMessage by mutableStateOf<String?>(null)
    private var toastJob: Job? = null
    private var systemReceiverRegistered = false

    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                AudioManager.RINGER_MODE_CHANGED_ACTION,
                VOLUME_CHANGED_ACTION -> {
                    volumeFraction = controllers.getVolumeFraction()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = PreferencesRepository(applicationContext)
        haptics = HapticEngine(applicationContext)
        controllers = SystemControllers(applicationContext)
        quickActions = QuickActionsController(applicationContext)

        ensureNotificationChannel()
        startForegroundSafe()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        lifecycleOwner = OverlayLifecycleOwner().also {
            it.onCreate()
            it.onResume()
        }

        syncSystemStates()
        registerSystemReceiver()

        serviceScope.launch {
            allInstalledApps = withContext(Dispatchers.IO) {
                controllers.loadInstalledApps(includeIcons = false, iconSizePx = 48)
            }
        }

        serviceScope.launch {
            repository.configFlow.collect { cfg ->
                val appsChanged = cfg.selectedApps != currentConfig.selectedApps || pinnedApps.isEmpty()
                currentConfig = cfg

                if (appsChanged) {
                    val loaded = withContext(Dispatchers.IO) {
                        if (cfg.selectedApps.isEmpty()) {
                            controllers.loadInstalledApps(includeIcons = true, iconSizePx = 96).take(5)
                        } else {
                            controllers.loadAppsByPackages(cfg.selectedApps, iconSizePx = 96)
                        }
                    }
                    pinnedApps = loaded
                }

                if (currentStage == NotchStage.COLLAPSED && !showAiBubble && !showScreenAsk) {
                    syncHandleWindows(cfg)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    repository.setServiceEnabled(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_PREVIEW -> {
                val targetOrdinal = intent.getIntExtra(EXTRA_STAGE, NotchStage.SOUND_MODE.index)
                val targetStage = NotchStage.entries.getOrElse(targetOrdinal) { NotchStage.SOUND_MODE }
                val primary = currentConfig.capsules.firstOrNull { it.enabled }

                val uiModeOrd = intent.getIntExtra(EXTRA_UI_MODE, -1)
                val uiMode = if (uiModeOrd in CapsuleUiMode.entries.indices) {
                    CapsuleUiMode.entries[uiModeOrd]
                } else {
                    primary?.uiMode ?: currentConfig.defaultUiMode
                }

                val trigOrd = intent.getIntExtra(EXTRA_TRIGGER, -1)
                activeTrigger = if (trigOrd in CapsuleTrigger.entries.indices) {
                    CapsuleTrigger.entries[trigOrd]
                } else {
                    primary?.trigger ?: currentConfig.defaultTrigger
                }

                val featureOrds = intent.getIntArrayExtra(EXTRA_FEATURES)
                val parsedFeatures = featureOrds
                    ?.toList()
                    ?.mapNotNull { CapsuleFeature.entries.getOrNull(it) }
                    ?.distinct()
                    ?.takeIf { it.isNotEmpty() }
                activeFeatures = parsedFeatures
                    ?: primary?.features?.takeIf { it.isNotEmpty() }
                    ?: CapsuleFeature.entries

                val sideOrd = intent.getIntExtra(EXTRA_SIDE, -1)
                activeSide = if (sideOrd in EdgeSide.entries.indices) {
                    EdgeSide.entries[sideOrd]
                } else {
                    primary?.edgeSide ?: currentConfig.edgeSide
                }

                val extraY = intent.getFloatExtra(EXTRA_Y_FRACTION, -1f)
                activeYFraction = if (extraY in 0.10f..0.90f) {
                    extraY
                } else {
                    primary?.yFraction ?: currentConfig.yOffsetFraction
                }

                activeForceStyle = when (uiMode) {
                    CapsuleUiMode.CIRCLE -> CapsuleStyle.CIRCLE
                    CapsuleUiMode.CAPSULE -> if (currentConfig.capsuleStyle == CapsuleStyle.CIRCLE) CapsuleStyle.ROUNDED else null
                }
                syncSystemStates()
                showAiBubble = false
                openExpanded(targetStage)
            }
            ACTION_OPEN_AI -> {
                if (AiFlavorImpl.isAvailable) {
                    val text = intent.getStringExtra(EXTRA_AI_TEXT)
                    openAiBubble(text)
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        toastJob?.cancel()
        unregisterSystemReceiver()
        removeAllHandles()
        detachExpandedView()
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun syncSystemStates() {
        volumeFraction = controllers.getVolumeFraction()
        brightnessFraction = controllers.getBrightnessFraction()
        torchOn = quickActions.isTorchOn()
        autoRotateOn = quickActions.isAutoRotateOn()
    }

    private fun registerSystemReceiver() {
        if (systemReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(VOLUME_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                systemStateReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            systemReceiverRegistered = true
        }
    }

    private fun unregisterSystemReceiver() {
        if (!systemReceiverRegistered) return
        runCatching { unregisterReceiver(systemStateReceiver) }
        systemReceiverRegistered = false
    }

    private fun startForegroundSafe() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    // --- MULTI-CAPSULE FLOATING HANDLE WINDOWS ---

    private fun syncHandleWindows(cfg: EdgeConfig) {
        val owner = lifecycleOwner ?: return
        val enabled = cfg.capsules.filter { it.enabled }
        val activeIds = enabled.map { it.id }.toSet()

        val toRemove = handleViews.keys.filter { it !in activeIds }
        toRemove.forEach { id ->
            handleViews.remove(id)?.let { v -> runCatching { windowManager.removeView(v) } }
            handleParams.remove(id)
        }

        enabled.forEach { item ->
            val params = buildHandleLayoutParams(item, cfg)
            val existing = handleViews[item.id]
            if (existing != null) {
                handleParams[item.id] = params
                if (existing.isAttachedToWindow) {
                    runCatching { windowManager.updateViewLayout(existing, params) }
                    existing.post { applyHandleGestureExclusion(existing, params, item) }
                }
            } else {
                val view = createHandleView(item, owner)
                handleViews[item.id] = view
                handleParams[item.id] = params
                runCatching { windowManager.addView(view, params) }
                view.post { applyHandleGestureExclusion(view, params, item) }
            }
        }
    }

    private fun removeAllHandles() {
        handleViews.values.forEach { v -> runCatching { windowManager.removeView(v) } }
        handleViews.clear()
        handleParams.clear()
    }

    private fun createHandleView(item: CapsuleItem, owner: OverlayLifecycleOwner): ComposeView {
        val id = item.id
        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setOnDragListener { _, event ->
                if (!AiFlavorImpl.isAvailable) return@setOnDragListener false
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DROP -> {
                        val dropped = event.clipData
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            ?.trim()
                        if (!dropped.isNullOrEmpty()) {
                            haptics.stageSnap(currentConfig.hapticStrength)
                            openAiBubble(dropped)
                            true
                        } else false
                    }
                    else -> true
                }
            }
            setContent {
                val cfg by repository.configFlow.collectAsState(initial = currentConfig)
                val liveItem = cfg.capsules.firstOrNull { it.id == id } ?: item
                val systemDark = isSystemInDarkTheme()
                val isLight = when (cfg.notchTheme) {
                    NotchThemeMode.OLED -> false
                    NotchThemeMode.LIGHT -> true
                    NotchThemeMode.AUTO -> !systemDark
                }
                val bg = if (isLight) Color.White else Color.Black
                val fg = if (isLight) Color.Black else Color.White
                val holdProgress = remember(liveItem.id) { Animatable(0f) }
                val handleScope = rememberCoroutineScope()
                val density = LocalDensity.current

                val gestureModifier = if (liveItem.trigger == CapsuleTrigger.PRESS) {
                    Modifier
                        .pointerInput(liveItem.id, liveItem.uiMode, liveItem.features, liveItem.trigger, liveItem.role) {
                            detectTapGestures(
                                onTap = {
                                    haptics.stageSnap(currentConfig.hapticStrength)
                                    triggerCapsule(liveItem)
                                },
                                onDoubleTap = {
                                    if (currentConfig.doubleTapLockEnabled || liveItem.role == CapsuleRole.LOCK) {
                                        haptics.lock(currentConfig.hapticStrength)
                                        EdgeLockAccessibilityService.lockScreenNow()
                                    }
                                }
                            )
                        }
                        .pointerInput(liveItem.id, liveItem.trigger) {
                            val dm = resources.displayMetrics
                            detectDragGesturesAfterLongPress(
                                onDragStart = { haptics.tick(currentConfig.hapticStrength) },
                                onDragEnd = {
                                    val lp = handleParams[id] ?: return@detectDragGesturesAfterLongPress
                                    val cur = currentConfig.capsules.firstOrNull { it.id == id } ?: return@detectDragGesturesAfterLongPress
                                    val newX = ((lp.x + lp.width * 0.5f) / dm.widthPixels.toFloat()).coerceIn(0.02f, 0.985f)
                                    val newY = ((lp.y + lp.height * 0.5f) / dm.heightPixels.toFloat()).coerceIn(0.10f, 0.90f)
                                    val updated = currentConfig.capsules.map {
                                        if (it.id == cur.id) it.copy(xFraction = newX, yFraction = newY) else it
                                    }
                                    serviceScope.launch { repository.setCapsules(updated) }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val lp = handleParams[id] ?: return@detectDragGesturesAfterLongPress
                                    lp.x = (lp.x + dragAmount.x.roundToInt()).coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
                                    lp.y = (lp.y + dragAmount.y.roundToInt()).coerceIn(0, (dm.heightPixels - lp.height).coerceAtLeast(0))
                                    runCatching { windowManager.updateViewLayout(this@apply, lp) }
                                }
                            )
                        }
                } else {
                    Modifier.pointerInput(liveItem.id, liveItem.uiMode, liveItem.features, liveItem.trigger, cfg.holdDurationMs) {
                        val dm = resources.displayMetrics
                        val slop = with(density) { 8.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var holdTriggered = false
                            var dragging = false
                            var moved = 0f
                            val holdMs = cfg.holdDurationMs.coerceIn(220, 1200)
                            val holdJob = handleScope.launch {
                                haptics.tick(currentConfig.hapticStrength)
                                holdProgress.snapTo(0f)
                                holdProgress.animateTo(1f, tween(holdMs, easing = LinearEasing))
                                holdTriggered = true
                                holdProgress.snapTo(0f)
                                haptics.stageSnap(currentConfig.hapticStrength)
                                triggerCapsule(liveItem)
                            }
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    holdJob.cancel()
                                    handleScope.launch { holdProgress.snapTo(0f) }
                                    if (dragging) {
                                        val lp = handleParams[id]
                                        val cur = currentConfig.capsules.firstOrNull { it.id == id }
                                        if (lp != null && cur != null) {
                                            val newX = ((lp.x + lp.width * 0.5f) / dm.widthPixels.toFloat()).coerceIn(0.02f, 0.985f)
                                            val newY = ((lp.y + lp.height * 0.5f) / dm.heightPixels.toFloat()).coerceIn(0.10f, 0.90f)
                                            val updated = currentConfig.capsules.map {
                                                if (it.id == cur.id) it.copy(xFraction = newX, yFraction = newY) else it
                                            }
                                            serviceScope.launch { repository.setCapsules(updated) }
                                        }
                                    } else if (!holdTriggered && liveItem.trigger == CapsuleTrigger.BOTH) {
                                        haptics.stageSnap(currentConfig.hapticStrength)
                                        triggerCapsule(liveItem)
                                    }
                                    break
                                }
                                val d = change.positionChange()
                                moved += hypot(d.x, d.y)
                                if (!holdTriggered && !dragging && moved > slop) {
                                    holdJob.cancel()
                                    handleScope.launch { holdProgress.snapTo(0f) }
                                    dragging = true
                                    haptics.tick(currentConfig.hapticStrength)
                                }
                                if (dragging) {
                                    change.consume()
                                    val lp = handleParams[id]
                                    if (lp != null) {
                                        lp.x = (lp.x + d.x.roundToInt()).coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
                                        lp.y = (lp.y + d.y.roundToInt()).coerceIn(0, (dm.heightPixels - lp.height).coerceAtLeast(0))
                                        runCatching { windowManager.updateViewLayout(this@apply, lp) }
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(gestureModifier),
                    contentAlignment = if (liveItem.shape == CapsuleHandleShape.EDGE) {
                        if (liveItem.edgeSide == EdgeSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
                    } else Alignment.Center
                ) {
                    when (liveItem.shape) {
                        CapsuleHandleShape.EDGE -> {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = cfg.handleEdgeGapDp.dp)
                                    .width(cfg.handleWidthDp.dp)
                                    .height(cfg.handleLengthDp.dp)
                                    .alpha(cfg.handleOpacity)
                                    .clip(CircleShape)
                                    .background(fg.copy(alpha = 0.35f + 0.65f * (1f - holdProgress.value * 0.4f))),
                                contentAlignment = Alignment.Center
                            ) {
                                if (holdProgress.value > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .width((cfg.handleWidthDp + 2f).dp)
                                            .height(cfg.handleLengthDp.dp * holdProgress.value)
                                            .clip(CircleShape)
                                            .background(fg)
                                    )
                                }
                            }
                        }
                        CapsuleHandleShape.DOT -> {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .alpha(cfg.handleOpacity.coerceAtLeast(0.75f))
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(1.4.dp, fg, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (holdProgress.value > 0.02f) {
                                    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                                        drawArc(
                                            color = fg,
                                            startAngle = -90f,
                                            sweepAngle = 360f * holdProgress.value,
                                            useCenter = false,
                                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                                val icon = when {
                                    liveItem.features.size == 1 && liveItem.features.first() == CapsuleFeature.AI -> Icons.Rounded.AutoAwesome
                                    liveItem.role == CapsuleRole.LOCK -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.Circle
                                }
                                Icon(icon, liveItem.name, tint = fg, modifier = Modifier.size(17.dp))
                            }
                        }
                        CapsuleHandleShape.PILL -> {
                            Box(
                                modifier = Modifier
                                    .alpha(cfg.handleOpacity.coerceAtLeast(0.75f))
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        width = if (holdProgress.value > 0.02f) 2.2.dp else 1.2.dp,
                                        color = fg,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val badge = (liveItem.features.firstOrNull()?.short ?: liveItem.role.label.uppercase()).take(4)
                                Text(
                                    text = badge,
                                    color = fg,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun buildHandleLayoutParams(item: CapsuleItem, cfg: EdgeConfig): WindowManager.LayoutParams {
        val dm = resources.displayMetrics
        val density = dm.density
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        val wDp = when (item.shape) {
            CapsuleHandleShape.EDGE -> 26f + cfg.handleEdgeGapDp
            CapsuleHandleShape.DOT -> 44f
            CapsuleHandleShape.PILL -> 64f
        }
        val hDp = when (item.shape) {
            CapsuleHandleShape.EDGE -> (cfg.handleLengthDp + 24f).coerceAtLeast(72f)
            CapsuleHandleShape.DOT -> 44f
            CapsuleHandleShape.PILL -> 34f
        }
        val wPx = (wDp * density).roundToInt()
        val hPx = (hDp * density).roundToInt()

        val posX = if (item.shape == CapsuleHandleShape.EDGE) {
            if (item.edgeSide == EdgeSide.RIGHT) dm.widthPixels - wPx else 0
        } else {
            ((dm.widthPixels * item.xFraction) - wPx * 0.5f).roundToInt()
                .coerceIn(0, (dm.widthPixels - wPx).coerceAtLeast(0))
        }
        val posY = ((dm.heightPixels * item.yFraction) - hPx * 0.5f).roundToInt()
            .coerceIn(0, (dm.heightPixels - hPx).coerceAtLeast(0))

        return WindowManager.LayoutParams(
            wPx,
            hPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = posX
            y = posY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun applyHandleGestureExclusion(view: ComposeView, params: WindowManager.LayoutParams, item: CapsuleItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rects = if (item.shape == CapsuleHandleShape.EDGE && params.width > 0 && params.height > 0) {
                listOf(Rect(0, 0, params.width, params.height))
            } else emptyList()
            ViewCompat.setSystemGestureExclusionRects(view, rects)
        }
    }

    private fun featureToNotchStage(feature: CapsuleFeature): NotchStage {
        return when (feature) {
            CapsuleFeature.MODE -> NotchStage.SOUND_MODE
            CapsuleFeature.APPS -> NotchStage.APPS
            CapsuleFeature.CTRL -> NotchStage.CONTROLS
            CapsuleFeature.QUICK -> NotchStage.ACTIONS
            CapsuleFeature.AI -> if (AiFlavorImpl.isAvailable) NotchStage.AI else NotchStage.SOUND_MODE
        }
    }

    private fun triggerCapsule(item: CapsuleItem) {
        activeSide = item.edgeSide
        activeYFraction = item.yFraction.coerceIn(0.24f, 0.76f)
        val features = item.features
            .filter { it != CapsuleFeature.AI || AiFlavorImpl.isAvailable }
            .ifEmpty { listOf(CapsuleFeature.MODE) }
        activeFeatures = features
        activeTrigger = item.trigger
        activeForceStyle = when (item.uiMode) {
            CapsuleUiMode.CIRCLE -> CapsuleStyle.CIRCLE
            CapsuleUiMode.CAPSULE -> if (currentConfig.capsuleStyle == CapsuleStyle.CIRCLE) CapsuleStyle.ROUNDED else currentConfig.capsuleStyle
        }
        syncSystemStates()
        openExpanded(featureToNotchStage(features.first()))
    }

    // --- EXPANDED OVERLAY WINDOW (Circle Dial, S-Curve, or AI Bubble) ---

    private fun openExpanded(stage: NotchStage) {
        showAiBubble = false
        showScreenAsk = false
        currentStage = stage
        removeAllHandles()
        ensureExpandedView(aiOpen = false)
    }

    private fun openAiBubble(
        prefill: String?,
        attachedB64: String? = null,
        attachedLabel: String? = null
    ) {
        aiPrefilledText = prefill
        aiAttachedImageB64 = attachedB64
        aiAttachedImageLabel = attachedLabel
        showScreenAsk = false
        showAiBubble = true
        currentStage = NotchStage.COLLAPSED
        removeAllHandles()
        ensureExpandedView(aiOpen = true)
    }

    private fun openScreenAsk() {
        if (!AiFlavorImpl.isAvailable) return
        // Detach overlays briefly so the live app underneath is captured cleanly in RAM
        showAiBubble = false
        showScreenAsk = false
        currentStage = NotchStage.COLLAPSED
        removeAllHandles()
        detachExpandedView()
        capturedScreenBitmap?.recycle()
        capturedScreenBitmap = null

        serviceScope.launch {
            delay(220)
            if (EdgeLockAccessibilityService.isConnected()) {
                EdgeLockAccessibilityService.captureScreenBitmap { bmp ->
                    serviceScope.launch {
                        capturedScreenBitmap = bmp
                        showScreenAsk = true
                        ensureExpandedView(aiOpen = true)
                    }
                }
            } else {
                showScreenAsk = true
                ensureExpandedView(aiOpen = true)
            }
        }
    }

    private fun closeAllOverlays() {
        showAiBubble = false
        showScreenAsk = false
        capturedScreenBitmap?.recycle()
        capturedScreenBitmap = null
        aiPrefilledText = null
        aiAttachedImageB64 = null
        aiAttachedImageLabel = null
        currentStage = NotchStage.COLLAPSED
        activeForceStyle = null
        detachExpandedView()
        syncHandleWindows(currentConfig)
    }

    @Suppress("DEPRECATION")
    private fun ensureExpandedView(aiOpen: Boolean) {
        val owner = lifecycleOwner ?: return
        val dmFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        val flags = if (aiOpen) dmFlags else (dmFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (aiOpen) softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val existing = expandedView
        if (existing != null) {
            runCatching { windowManager.updateViewLayout(existing, params) }
            return
        }

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val cfg by repository.configFlow.collectAsState(initial = currentConfig)
                val renderCfg = cfg.copy(
                    edgeSide = activeSide,
                    yOffsetFraction = activeYFraction,
                    capsuleStyle = activeForceStyle ?: cfg.capsuleStyle
                )

                if (currentStage != NotchStage.COLLAPSED && !showAiBubble && !showScreenAsk) {
                    EdgeNotchOverlay(
                        config = renderCfg,
                        stage = currentStage,
                        pinnedApps = pinnedApps,
                        initialVolume = volumeFraction,
                        initialBrightness = brightnessFraction,
                        torchOn = torchOn,
                        autoRotateOn = autoRotateOn,
                        aiAvailable = AiFlavorImpl.isAvailable,
                        allowedFeatures = activeFeatures,
                        capsuleTrigger = activeTrigger,
                        statusMessage = statusMessage,
                        onStageChange = { next ->
                            if (next == NotchStage.COLLAPSED) closeAllOverlays()
                            else currentStage = next
                        },
                        onApplyRinger = { target ->
                            when (controllers.applyRinger(target)) {
                                RingerApplyResult.Applied -> showToast("Ringer · ${target.label}")
                                RingerApplyResult.NeedsDndPermission -> showToast("Grant DND access in Setup")
                            }
                        },
                        onLaunchApp = { pkg ->
                            if (!controllers.launchApp(pkg)) showToast("Unable to launch app")
                        },
                        onQuickAction = { action -> handleQuickAction(action) },
                        onVolumeChange = { fraction ->
                            volumeFraction = fraction
                            controllers.setVolumeFraction(fraction)
                        },
                        onBrightnessChange = { fraction ->
                            brightnessFraction = fraction
                            if (!controllers.setBrightnessFraction(fraction)) {
                                showToast("Grant Modify settings in Setup")
                            }
                        },
                        onOpenAi = { openAiBubble(null) },
                        onAskScreen = { openScreenAsk() },
                        onDoubleTapLock = {
                            haptics.lock(currentConfig.hapticStrength)
                            if (!EdgeLockAccessibilityService.lockScreenNow()) {
                                showToast("Enable Accessibility for lock")
                            } else {
                                closeAllOverlays()
                            }
                        },
                        onHapticTick = { haptics.tick(currentConfig.hapticStrength) },
                        onHapticLimit = { haptics.limit(currentConfig.hapticStrength) },
                        onHapticStage = { haptics.stageSnap(currentConfig.hapticStrength) },
                        onHapticCharge = { step -> haptics.chargePulse(currentConfig.hapticStrength, step) },
                        onHapticConfirm = { haptics.confirm(currentConfig.hapticStrength) }
                    )
                }

                if (showAiBubble && AiFlavorImpl.isAvailable) {
                    AiFlavorImpl.FloatingBubbleOverlay(
                        context = applicationContext,
                        config = renderCfg,
                        prefilledText = aiPrefilledText,
                        attachedImageBase64 = aiAttachedImageB64,
                        attachedImageLabel = aiAttachedImageLabel,
                        onClearAttachment = {
                            aiAttachedImageB64 = null
                            aiAttachedImageLabel = null
                        },
                        onRequestScreenAsk = { openScreenAsk() },
                        onDismiss = { closeAllOverlays() },
                        onExecuteAction = { result -> executeAiAction(result) },
                        onHapticTick = { haptics.tick(currentConfig.hapticStrength) },
                        onHapticConfirm = { haptics.confirm(currentConfig.hapticStrength) }
                    )
                }

                if (showScreenAsk && AiFlavorImpl.isAvailable) {
                    AiFlavorImpl.ScreenAskOverlay(
                        context = applicationContext,
                        config = renderCfg,
                        capturedBitmap = capturedScreenBitmap,
                        accessibilityConnected = EdgeLockAccessibilityService.isConnected(),
                        onOpenAccessibilitySettings = {
                            closeAllOverlays()
                            runCatching {
                                startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        onSubmitScreenQuery = { query, imgB64, scopeLbl ->
                            capturedScreenBitmap?.recycle()
                            capturedScreenBitmap = null
                            openAiBubble(prefill = query, attachedB64 = imgB64, attachedLabel = scopeLbl)
                        },
                        onDismiss = { closeAllOverlays() },
                        onHapticTick = { haptics.tick(currentConfig.hapticStrength) },
                        onHapticConfirm = { haptics.confirm(currentConfig.hapticStrength) }
                    )
                }
            }
        }
        expandedView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachExpandedView() {
        expandedView?.let { v -> runCatching { windowManager.removeView(v) } }
        expandedView = null
    }

    private fun handleQuickAction(action: QuickActionType) {
        when (action) {
            QuickActionType.FLASHLIGHT -> {
                if (quickActions.toggleTorch()) {
                    torchOn = quickActions.isTorchOn()
                    showToast(if (torchOn) "Flashlight ON" else "Flashlight OFF")
                } else showToast("Flashlight unavailable")
            }
            QuickActionType.SCREENSHOT -> {
                closeAllOverlays()
                serviceScope.launch {
                    delay(260)
                    if (!quickActions.takeScreenshot()) {
                        showToast("Enable Accessibility for screenshot")
                    }
                }
            }
            QuickActionType.ROTATION -> {
                val next = quickActions.toggleAutoRotate()
                if (next != null) {
                    autoRotateOn = next
                    showToast(if (next) "Auto-Rotate ON" else "Rotation Locked")
                } else showToast("Grant Modify settings in app")
            }
        }
    }

    private fun executeAiAction(result: AiCommandResult) {
        when (result) {
            is AiCommandResult.SetRinger -> {
                val target = runCatching { RingerTarget.valueOf(result.mode.uppercase()) }
                    .getOrDefault(RingerTarget.NORMAL)
                when (controllers.applyRinger(target)) {
                    RingerApplyResult.Applied -> showToast(result.message)
                    RingerApplyResult.NeedsDndPermission -> showToast("Grant DND access in Setup")
                }
            }
            is AiCommandResult.SetVolume -> {
                val f = (result.percent / 100f).coerceIn(0f, 1f)
                volumeFraction = f
                controllers.setVolumeFraction(f)
                showToast(result.message)
            }
            is AiCommandResult.SetBrightness -> {
                val f = (result.percent / 100f).coerceIn(0f, 1f)
                brightnessFraction = f
                if (controllers.setBrightnessFraction(f)) showToast(result.message)
                else showToast("Grant Modify settings in Setup")
            }
            is AiCommandResult.SetTorch -> {
                if (quickActions.setTorch(result.enabled)) {
                    torchOn = result.enabled
                    showToast(result.message)
                } else showToast("Flashlight unavailable")
            }
            is AiCommandResult.TakeScreenshot -> handleQuickAction(QuickActionType.SCREENSHOT)
            is AiCommandResult.ToggleRotation -> handleQuickAction(QuickActionType.ROTATION)
            is AiCommandResult.LaunchApp -> {
                val q = result.query.lowercase()
                val match = pinnedApps.firstOrNull { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                    ?: allInstalledApps.firstOrNull { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                if (match != null && controllers.launchApp(match.packageName)) {
                    showToast("Opening ${match.label}")
                    closeAllOverlays()
                } else showToast("App not found: ${result.query}")
            }
            else -> Unit
        }
    }

    private fun showToast(message: String) {
        statusMessage = message
        toastJob?.cancel()
        toastJob = serviceScope.launch {
            delay(1800)
            statusMessage = null
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NudgeOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notch)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notification_action_settings), openIntent)
            .addAction(0, getString(R.string.notification_action_pause), pauseIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "nudge_edge_overlay"
        private const val NOTIFICATION_ID = 4108
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val ACTION_STOP = "com.nudge.edge.action.STOP"
        const val ACTION_PREVIEW = "com.nudge.edge.action.PREVIEW"
        const val ACTION_OPEN_AI = "com.nudge.edge.action.OPEN_AI"
        const val EXTRA_STAGE = "extra_stage"
        const val EXTRA_UI_MODE = "extra_ui_mode"
        const val EXTRA_TRIGGER = "extra_trigger"
        const val EXTRA_FEATURES = "extra_features"
        const val EXTRA_SIDE = "extra_side"
        const val EXTRA_Y_FRACTION = "extra_y_fraction"
        const val EXTRA_AI_TEXT = "extra_ai_text"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            context.startForegroundService(Intent(context, NudgeOverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, NudgeOverlayService::class.java))
        }

        fun previewStage(context: Context, stage: NotchStage = NotchStage.SOUND_MODE) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, NudgeOverlayService::class.java)
                .setAction(ACTION_PREVIEW)
                .putExtra(EXTRA_STAGE, stage.index)
            context.startForegroundService(intent)
        }

        fun previewCapsule(context: Context, item: CapsuleItem) {
            if (!Settings.canDrawOverlays(context)) return
            val firstFeat = item.features.firstOrNull() ?: CapsuleFeature.MODE
            val stage = when (firstFeat) {
                CapsuleFeature.MODE -> NotchStage.SOUND_MODE
                CapsuleFeature.APPS -> NotchStage.APPS
                CapsuleFeature.CTRL -> NotchStage.CONTROLS
                CapsuleFeature.QUICK -> NotchStage.ACTIONS
                CapsuleFeature.AI -> if (AiFlavorImpl.isAvailable) NotchStage.AI else NotchStage.SOUND_MODE
            }
            val intent = Intent(context, NudgeOverlayService::class.java)
                .setAction(ACTION_PREVIEW)
                .putExtra(EXTRA_STAGE, stage.index)
                .putExtra(EXTRA_UI_MODE, item.uiMode.ordinal)
                .putExtra(EXTRA_TRIGGER, item.trigger.ordinal)
                .putExtra(EXTRA_FEATURES, item.features.map { it.ordinal }.toIntArray())
                .putExtra(EXTRA_SIDE, item.edgeSide.ordinal)
                .putExtra(EXTRA_Y_FRACTION, item.yFraction)
            context.startForegroundService(intent)
        }

        fun openAiWithText(context: Context, text: String?) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, NudgeOverlayService::class.java)
                .setAction(ACTION_OPEN_AI)
                .apply {
                    if (!text.isNullOrBlank()) putExtra(EXTRA_AI_TEXT, text)
                }
            context.startForegroundService(intent)
        }
    }
}
