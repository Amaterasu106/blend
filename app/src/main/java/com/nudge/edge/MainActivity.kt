package com.nudge.edge

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nudge.edge.ai.AiCommandResult
import com.nudge.edge.ai.AiFlavorImpl
import com.nudge.edge.data.BackupManager
import com.nudge.edge.data.CapsuleFeature
import com.nudge.edge.data.CapsuleItem
import com.nudge.edge.data.CapsuleStyle
import com.nudge.edge.data.CapsuleTrigger
import com.nudge.edge.data.CapsuleUiMode
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.PreferencesRepository
import com.nudge.edge.service.EdgeLockAccessibilityService
import com.nudge.edge.service.NudgeOverlayService
import com.nudge.edge.system.HapticEngine
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.PermissionHelper
import com.nudge.edge.system.QuickActionType
import com.nudge.edge.system.QuickActionsController
import com.nudge.edge.system.RingerApplyResult
import com.nudge.edge.system.RingerTarget
import com.nudge.edge.system.SystemControllers
import com.nudge.edge.ui.companion.CompanionScreen
import com.nudge.edge.ui.notch.EdgeNotchOverlay
import com.nudge.edge.ui.notch.NotchStage
import com.nudge.edge.ui.onboarding.IntroVideoOnboarding
import com.nudge.edge.ui.theme.NudgeEdgeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Service runs silently even if declined */ }

    private var pendingSharedText by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_SHARED_TEXT)?.takeIf { it.isNotBlank() }?.let {
            pendingSharedText = it
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        intent?.getStringExtra(EXTRA_SHARED_TEXT)?.takeIf { it.isNotBlank() }?.let {
            pendingSharedText = it
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val repository = PreferencesRepository(applicationContext)
        val haptics = HapticEngine(applicationContext)
        val controllers = SystemControllers(applicationContext)
        val quickActions = QuickActionsController(applicationContext)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val configState by repository.configFlow.collectAsState(initial = null)
            val config = configState ?: EdgeConfig()
            val configLoaded = configState != null
            var replayingIntro by remember { mutableStateOf(false) }
            var permissions by remember { mutableStateOf(PermissionHelper.snapshot(context)) }
            var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
            var isLoadingApps by remember { mutableStateOf(true) }

            var inAppPreviewStage by remember { mutableStateOf(NotchStage.COLLAPSED) }
            var inAppPreviewFeatures by remember { mutableStateOf<List<CapsuleFeature>>(CapsuleFeature.entries) }
            var inAppPreviewTrigger by remember { mutableStateOf(CapsuleTrigger.PRESS) }
            var inAppPreviewConfigOverride by remember { mutableStateOf<EdgeConfig?>(null) }
            var inAppToast by remember { mutableStateOf<String?>(null) }
            var previewVol by remember { mutableFloatStateOf(controllers.getVolumeFraction()) }
            var previewBri by remember { mutableFloatStateOf(controllers.getBrightnessFraction()) }
            var torchOn by remember { mutableStateOf(quickActions.isTorchOn()) }
            var autoRotateOn by remember { mutableStateOf(quickActions.isAutoRotateOn()) }
            var showAiBubble by remember { mutableStateOf(false) }
            var showScreenAsk by remember { mutableStateOf(false) }
            var capturedScreenBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
            var aiPrefilledText by remember { mutableStateOf<String?>(null) }
            var aiAttachedImageB64 by remember { mutableStateOf<String?>(null) }
            var aiAttachedImageLabel by remember { mutableStateOf<String?>(null) }

            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri != null) {
                    scope.launch {
                        val json = BackupManager.exportToJson(config)
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openOutputStream(uri)?.use { os ->
                                    os.write(json.toByteArray(StandardCharsets.UTF_8))
                                }
                                true
                            }.getOrDefault(false)
                        }
                        Toast.makeText(
                            context,
                            if (ok) "Backup exported" else "Failed to export backup",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    scope.launch {
                        val json = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                            }.getOrNull()
                        }
                        if (json.isNullOrBlank()) {
                            Toast.makeText(context, "Could not read backup file", Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        BackupManager.importFromJson(json, config).fold(
                            onSuccess = { restored ->
                                repository.applyFullConfig(restored)
                                Toast.makeText(context, "Settings restored", Toast.LENGTH_SHORT).show()
                            },
                            onFailure = {
                                Toast.makeText(context, "Invalid backup JSON", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            LaunchedEffect(pendingSharedText) {
                val txt = pendingSharedText
                if (!txt.isNullOrBlank() && AiFlavorImpl.isAvailable) {
                    aiPrefilledText = txt
                    showAiBubble = true
                    pendingSharedText = null
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        permissions = PermissionHelper.snapshot(context)
                        autoRotateOn = quickActions.isAutoRotateOn()
                        if (permissions.overlayGranted && config.serviceEnabled) {
                            NudgeOverlayService.start(context)
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            LaunchedEffect(Unit) {
                val loaded = withContext(Dispatchers.IO) {
                    controllers.loadInstalledApps(includeIcons = true, iconSizePx = 96)
                }
                installedApps = loaded
                isLoadingApps = false

                if (config.selectedApps.isEmpty() && loaded.isNotEmpty()) {
                    repository.setSelectedApps(loaded.take(PreferencesRepository.MAX_PINNED_APPS).map { it.packageName })
                }
            }

            LaunchedEffect(inAppToast) {
                if (inAppToast != null) {
                    delay(1700)
                    inAppToast = null
                }
            }

            val pinnedInApp = remember(config.selectedApps, installedApps) {
                val map = installedApps.associateBy { it.packageName }
                config.selectedApps.mapNotNull { map[it] }
            }

            fun handleQuickAction(action: QuickActionType) {
                when (action) {
                    QuickActionType.FLASHLIGHT -> {
                        if (quickActions.toggleTorch()) {
                            torchOn = quickActions.isTorchOn()
                            inAppToast = if (torchOn) "Flashlight ON" else "Flashlight OFF"
                        } else inAppToast = "Flashlight unavailable"
                    }
                    QuickActionType.SCREENSHOT -> {
                        if (!quickActions.takeScreenshot()) {
                            inAppToast = "Enable Accessibility for screenshot"
                        }
                    }
                    QuickActionType.ROTATION -> {
                        val next = quickActions.toggleAutoRotate()
                        if (next != null) {
                            autoRotateOn = next
                            inAppToast = if (next) "Auto-Rotate ON" else "Rotation Locked"
                        } else inAppToast = "Grant Modify settings in Setup"
                    }
                }
            }

            fun executeAiAction(result: AiCommandResult) {
                when (result) {
                    is AiCommandResult.SetRinger -> {
                        val target = runCatching { RingerTarget.valueOf(result.mode.uppercase()) }
                            .getOrDefault(RingerTarget.NORMAL)
                        inAppToast = when (controllers.applyRinger(target)) {
                            RingerApplyResult.Applied -> result.message
                            RingerApplyResult.NeedsDndPermission -> "Grant DND access in Setup"
                        }
                    }
                    is AiCommandResult.SetVolume -> {
                        val f = (result.percent / 100f).coerceIn(0f, 1f)
                        previewVol = f
                        controllers.setVolumeFraction(f)
                        inAppToast = result.message
                    }
                    is AiCommandResult.SetBrightness -> {
                        val f = (result.percent / 100f).coerceIn(0f, 1f)
                        previewBri = f
                        inAppToast = if (controllers.setBrightnessFraction(f)) result.message
                        else "Grant Modify settings in Setup"
                    }
                    is AiCommandResult.SetTorch -> {
                        if (quickActions.setTorch(result.enabled)) {
                            torchOn = result.enabled
                            inAppToast = result.message
                        } else inAppToast = "Flashlight unavailable"
                    }
                    is AiCommandResult.TakeScreenshot -> handleQuickAction(QuickActionType.SCREENSHOT)
                    is AiCommandResult.ToggleRotation -> handleQuickAction(QuickActionType.ROTATION)
                    is AiCommandResult.LaunchApp -> {
                        val q = result.query.lowercase()
                        val match = installedApps.firstOrNull {
                            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                        }
                        if (match != null && controllers.launchApp(match.packageName)) {
                            inAppToast = "Opening ${match.label}"
                            showAiBubble = false
                        } else inAppToast = "App not found: ${result.query}"
                    }
                    else -> Unit
                }
            }

            fun openScreenAskInApp() {
                if (!AiFlavorImpl.isAvailable) return
                inAppPreviewStage = NotchStage.COLLAPSED
                showAiBubble = false
                capturedScreenBitmap?.recycle()
                capturedScreenBitmap = null
                if (EdgeLockAccessibilityService.isConnected()) {
                    scope.launch {
                        delay(180)
                        EdgeLockAccessibilityService.captureScreenBitmap { bmp ->
                            capturedScreenBitmap = bmp
                            showScreenAsk = true
                        }
                    }
                } else {
                    showScreenAsk = true
                }
            }

            NudgeEdgeTheme(appThemeMode = config.appTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CompanionScreen(
                        config = config,
                        permissions = permissions,
                        installedApps = installedApps,
                        isLoadingApps = isLoadingApps,
                        onToggleService = { enabled ->
                            scope.launch {
                                repository.setServiceEnabled(enabled)
                                if (enabled && permissions.overlayGranted) {
                                    NudgeOverlayService.start(context)
                                } else {
                                    NudgeOverlayService.stop(context)
                                }
                            }
                        },
                        onOpenOverlayPermission = { runCatching { startActivity(PermissionHelper.overlaySettingsIntent(context)) } },
                        onOpenDndPermission = { runCatching { startActivity(PermissionHelper.dndSettingsIntent()) } },
                        onOpenWriteSettings = { runCatching { startActivity(PermissionHelper.writeSettingsIntent(context)) } },
                        onOpenAccessibilitySettings = { runCatching { startActivity(PermissionHelper.accessibilitySettingsIntent()) } },
                        onExportBackup = { exportLauncher.launch("blend-backup.json") },
                        onImportBackup = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        onSetAppTheme = { mode -> scope.launch { repository.setAppTheme(mode) } },
                        onSetNotchTheme = { mode -> scope.launch { repository.setNotchTheme(mode) } },
                        onSetCapsuleStyle = { style -> scope.launch { repository.setCapsuleStyle(style) } },
                        onSetDefaultUiMode = { mode -> scope.launch { repository.setDefaultUiMode(mode) } },
                        onSetDefaultTrigger = { trig -> scope.launch { repository.setDefaultTrigger(trig) } },
                        onSetAccentPreset = { preset -> scope.launch { repository.setAccentPreset(preset) } },
                        onSetCapsuleOpacity = { v -> scope.launch { repository.setCapsuleOpacity(v) } },
                        onSetEdgeGlow = { v -> scope.launch { repository.setEdgeGlowEnabled(v) } },
                        onSetSemanticModeColors = { v -> scope.launch { repository.setSemanticModeColors(v) } },
                        onSetShowFloatingLabel = { v -> scope.launch { repository.setShowFloatingLabel(v) } },
                        onSetShowSliderPercent = { v -> scope.launch { repository.setShowSliderPercent(v) } },
                        onSetAutoDismissSeconds = { v -> scope.launch { repository.setAutoDismissSeconds(v) } },
                        onSetOpenTriggerMode = { v -> scope.launch { repository.setOpenTriggerMode(v) } },
                        onSetConfirmMode = { v -> scope.launch { repository.setConfirmMode(v) } },
                        onSetHoldDurationMs = { v -> scope.launch { repository.setHoldDurationMs(v) } },
                        onSetHapticStrength = { strength ->
                            haptics.confirm(strength)
                            scope.launch { repository.setHapticStrength(strength) }
                        },
                        onTestHaptic = { haptics.confirm(config.hapticStrength) },
                        onSetEdgeSide = { side -> scope.launch { repository.setEdgeSide(side) } },
                        onSetWidthScale = { v -> scope.launch { repository.setNotchWidthScale(v) } },
                        onSetHeightScale = { v -> scope.launch { repository.setNotchHeightScale(v) } },
                        onSetRadiusDp = { v -> scope.launch { repository.setNotchRadiusDp(v) } },
                        onSetFilletSweepDp = { v -> scope.launch { repository.setFilletSweepDp(v) } },
                        onSetYOffset = { v -> scope.launch { repository.setYOffsetFraction(v) } },
                        onSetHandleWidth = { v -> scope.launch { repository.setHandleWidthDp(v) } },
                        onSetHandleLength = { v -> scope.launch { repository.setHandleLengthDp(v) } },
                        onSetHandleOpacity = { v -> scope.launch { repository.setHandleOpacity(v) } },
                        onSetHandleGap = { v -> scope.launch { repository.setHandleEdgeGapDp(v) } },
                        onSetHandleStyle = { v -> scope.launch { repository.setHandleStyle(v) } },
                        onResetGeometry = { scope.launch { repository.resetGeometry() } },
                        onSetDoubleTapLock = { v -> scope.launch { repository.setDoubleTapLockEnabled(v) } },
                        onUpdateSelectedApps = { list -> scope.launch { repository.setSelectedApps(list) } },
                        onUpdateCapsules = { items -> scope.launch { repository.setCapsules(items) } },
                        onPreviewNotch = {
                            if (permissions.overlayGranted && config.serviceEnabled) {
                                NudgeOverlayService.previewStage(context, NotchStage.SOUND_MODE)
                            } else {
                                previewVol = controllers.getVolumeFraction()
                                previewBri = controllers.getBrightnessFraction()
                                torchOn = quickActions.isTorchOn()
                                autoRotateOn = quickActions.isAutoRotateOn()
                                val primary = config.capsules.firstOrNull { it.enabled }
                                val uiMode = primary?.uiMode ?: config.defaultUiMode
                                inAppPreviewFeatures = primary?.features?.takeIf { it.isNotEmpty() } ?: CapsuleFeature.entries
                                inAppPreviewTrigger = primary?.trigger ?: config.defaultTrigger
                                inAppPreviewConfigOverride = config.copy(
                                    edgeSide = primary?.edgeSide ?: config.edgeSide,
                                    yOffsetFraction = primary?.yFraction ?: config.yOffsetFraction,
                                    capsuleStyle = if (uiMode == CapsuleUiMode.CIRCLE) CapsuleStyle.CIRCLE else CapsuleStyle.ROUNDED
                                )
                                inAppPreviewStage = NotchStage.SOUND_MODE
                            }
                        },
                        onPreviewCapsule = { cap ->
                            if (permissions.overlayGranted && config.serviceEnabled) {
                                NudgeOverlayService.previewCapsule(context, cap)
                            } else {
                                previewVol = controllers.getVolumeFraction()
                                previewBri = controllers.getBrightnessFraction()
                                torchOn = quickActions.isTorchOn()
                                autoRotateOn = quickActions.isAutoRotateOn()
                                inAppPreviewFeatures = cap.features.ifEmpty { listOf(CapsuleFeature.MODE) }
                                inAppPreviewTrigger = cap.trigger
                                inAppPreviewConfigOverride = config.copy(
                                    edgeSide = cap.edgeSide,
                                    yOffsetFraction = cap.yFraction.coerceIn(0.24f, 0.76f),
                                    capsuleStyle = if (cap.uiMode == CapsuleUiMode.CIRCLE) CapsuleStyle.CIRCLE else CapsuleStyle.ROUNDED
                                )
                                val firstFeat = inAppPreviewFeatures.first()
                                inAppPreviewStage = when (firstFeat) {
                                    CapsuleFeature.MODE -> NotchStage.SOUND_MODE
                                    CapsuleFeature.APPS -> NotchStage.APPS
                                    CapsuleFeature.CTRL -> NotchStage.CONTROLS
                                    CapsuleFeature.QUICK -> NotchStage.ACTIONS
                                    CapsuleFeature.AI -> if (AiFlavorImpl.isAvailable) NotchStage.AI else NotchStage.SOUND_MODE
                                }
                            }
                        },
                        onOpenAiBubble = {
                            if (AiFlavorImpl.isAvailable) {
                                aiPrefilledText = null
                                aiAttachedImageB64 = null
                                aiAttachedImageLabel = null
                                showAiBubble = true
                            }
                        },
                        onOpenScreenAsk = { openScreenAskInApp() },
                        onReplayIntro = { replayingIntro = true },
                        onTickHaptic = { haptics.tick(config.hapticStrength) }
                    )

                    if (inAppPreviewStage != NotchStage.COLLAPSED) {
                        EdgeNotchOverlay(
                            config = inAppPreviewConfigOverride ?: config,
                            stage = inAppPreviewStage,
                            pinnedApps = pinnedInApp,
                            initialVolume = previewVol,
                            initialBrightness = previewBri,
                            torchOn = torchOn,
                            autoRotateOn = autoRotateOn,
                            aiAvailable = AiFlavorImpl.isAvailable,
                            allowedFeatures = inAppPreviewFeatures,
                            capsuleTrigger = inAppPreviewTrigger,
                            statusMessage = inAppToast,
                            onStageChange = {
                                inAppPreviewStage = it
                                if (it == NotchStage.COLLAPSED) inAppPreviewConfigOverride = null
                            },
                            onApplyRinger = { target ->
                                inAppToast = when (controllers.applyRinger(target)) {
                                    RingerApplyResult.Applied -> "Ringer · ${target.label}"
                                    RingerApplyResult.NeedsDndPermission -> "Grant DND access in Setup"
                                }
                            },
                            onLaunchApp = { pkg -> controllers.launchApp(pkg) },
                            onQuickAction = { action -> handleQuickAction(action) },
                            onVolumeChange = { f ->
                                previewVol = f
                                controllers.setVolumeFraction(f)
                            },
                            onBrightnessChange = { f ->
                                previewBri = f
                                if (!controllers.setBrightnessFraction(f)) {
                                    inAppToast = "Grant Modify settings in Setup"
                                }
                            },
                            onOpenAi = {
                                if (AiFlavorImpl.isAvailable) {
                                    inAppPreviewStage = NotchStage.COLLAPSED
                                    aiPrefilledText = null
                                    showAiBubble = true
                                }
                            },
                            onAskScreen = { openScreenAskInApp() },
                            onDoubleTapLock = {
                                haptics.lock(config.hapticStrength)
                                if (!EdgeLockAccessibilityService.lockScreenNow()) {
                                    inAppToast = "Enable Accessibility in Setup"
                                }
                            },
                            onHapticTick = { haptics.tick(config.hapticStrength) },
                            onHapticLimit = { haptics.limit(config.hapticStrength) },
                            onHapticStage = { haptics.stageSnap(config.hapticStrength) },
                            onHapticCharge = { step -> haptics.chargePulse(config.hapticStrength, step) },
                            onHapticConfirm = { haptics.confirm(config.hapticStrength) }
                        )
                    }

                    if (showAiBubble && AiFlavorImpl.isAvailable) {
                        AiFlavorImpl.FloatingBubbleOverlay(
                            context = applicationContext,
                            config = config,
                            prefilledText = aiPrefilledText,
                            attachedImageBase64 = aiAttachedImageB64,
                            attachedImageLabel = aiAttachedImageLabel,
                            onClearAttachment = {
                                aiAttachedImageB64 = null
                                aiAttachedImageLabel = null
                            },
                            onRequestScreenAsk = { openScreenAskInApp() },
                            onDismiss = {
                                showAiBubble = false
                                aiPrefilledText = null
                                aiAttachedImageB64 = null
                                aiAttachedImageLabel = null
                            },
                            onExecuteAction = { res -> executeAiAction(res) },
                            onHapticTick = { haptics.tick(config.hapticStrength) },
                            onHapticConfirm = { haptics.confirm(config.hapticStrength) }
                        )
                    }

                    if (showScreenAsk && AiFlavorImpl.isAvailable) {
                        AiFlavorImpl.ScreenAskOverlay(
                            context = applicationContext,
                            config = config,
                            capturedBitmap = capturedScreenBitmap,
                            accessibilityConnected = EdgeLockAccessibilityService.isConnected(),
                            onOpenAccessibilitySettings = {
                                showScreenAsk = false
                                runCatching { startActivity(PermissionHelper.accessibilitySettingsIntent()) }
                            },
                            onSubmitScreenQuery = { query, imgB64, scopeLbl ->
                                showScreenAsk = false
                                capturedScreenBitmap?.recycle()
                                capturedScreenBitmap = null
                                aiPrefilledText = query
                                aiAttachedImageB64 = imgB64
                                aiAttachedImageLabel = scopeLbl
                                showAiBubble = true
                            },
                            onDismiss = {
                                showScreenAsk = false
                                capturedScreenBitmap?.recycle()
                                capturedScreenBitmap = null
                            },
                            onHapticTick = { haptics.tick(config.hapticStrength) },
                            onHapticConfirm = { haptics.confirm(config.hapticStrength) }
                        )
                    }

                    if ((configLoaded && !config.onboardingSeen) || replayingIntro) {
                        IntroVideoOnboarding(
                            isReplay = replayingIntro,
                            onFinish = {
                                replayingIntro = false
                                if (!config.onboardingSeen) {
                                    scope.launch { repository.setOnboardingSeen(true) }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_SHARED_TEXT = "extra_shared_text"
    }
}
