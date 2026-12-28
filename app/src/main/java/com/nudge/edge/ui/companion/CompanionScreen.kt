package com.nudge.edge.ui.companion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nudge.edge.R
import com.nudge.edge.ai.AiFlavorImpl
import com.nudge.edge.data.AccentPreset
import com.nudge.edge.data.AppThemeMode
import com.nudge.edge.data.CapsuleFeature
import com.nudge.edge.data.CapsuleHandleShape
import com.nudge.edge.data.CapsuleItem
import com.nudge.edge.data.CapsuleRole
import com.nudge.edge.data.CapsuleStyle
import com.nudge.edge.data.CapsuleTrigger
import com.nudge.edge.data.CapsuleUiMode
import com.nudge.edge.data.ConfirmMode
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.EdgeSide
import com.nudge.edge.data.HandleStyle
import com.nudge.edge.data.HapticStrength
import com.nudge.edge.data.NotchThemeMode
import com.nudge.edge.data.OpenTriggerMode
import com.nudge.edge.data.PreferencesRepository
import com.nudge.edge.system.InstalledAppInfo
import com.nudge.edge.system.PermissionSnapshot
import com.nudge.edge.ui.notch.InlineCapsulePreview
import com.nudge.edge.ui.theme.LocalNudgeColors
import kotlin.math.roundToInt

private enum class CompanionTab(val label: String, val icon: ImageVector) {
    CAPSULES("Capsules", Icons.Rounded.Circle),
    AI("AI", Icons.Rounded.AutoAwesome),
    APPS("Apps", Icons.Rounded.Apps),
    STYLE("Style", Icons.Rounded.Contrast),
    SETUP("Setup", Icons.Rounded.Settings)
}

@Composable
fun CompanionScreen(
    config: EdgeConfig,
    permissions: PermissionSnapshot,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    onToggleService: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenDndPermission: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSetAppTheme: (AppThemeMode) -> Unit,
    onSetNotchTheme: (NotchThemeMode) -> Unit,
    onSetCapsuleStyle: (CapsuleStyle) -> Unit,
    onSetDefaultUiMode: (CapsuleUiMode) -> Unit,
    onSetDefaultTrigger: (CapsuleTrigger) -> Unit,
    onSetAccentPreset: (AccentPreset) -> Unit,
    onSetCapsuleOpacity: (Float) -> Unit,
    onSetEdgeGlow: (Boolean) -> Unit,
    onSetSemanticModeColors: (Boolean) -> Unit,
    onSetShowFloatingLabel: (Boolean) -> Unit,
    onSetShowSliderPercent: (Boolean) -> Unit,
    onSetAutoDismissSeconds: (Int) -> Unit,
    onSetOpenTriggerMode: (OpenTriggerMode) -> Unit,
    onSetConfirmMode: (ConfirmMode) -> Unit,
    onSetHoldDurationMs: (Int) -> Unit,
    onSetHapticStrength: (HapticStrength) -> Unit,
    onTestHaptic: () -> Unit,
    onSetEdgeSide: (EdgeSide) -> Unit,
    onSetWidthScale: (Float) -> Unit,
    onSetHeightScale: (Float) -> Unit,
    onSetRadiusDp: (Float) -> Unit,
    onSetFilletSweepDp: (Float) -> Unit,
    onSetYOffset: (Float) -> Unit,
    onSetHandleWidth: (Float) -> Unit,
    onSetHandleLength: (Float) -> Unit,
    onSetHandleOpacity: (Float) -> Unit,
    onSetHandleGap: (Float) -> Unit,
    onSetHandleStyle: (HandleStyle) -> Unit,
    onResetGeometry: () -> Unit,
    onSetDoubleTapLock: (Boolean) -> Unit,
    onUpdateSelectedApps: (List<String>) -> Unit,
    onUpdateCapsules: (List<CapsuleItem>) -> Unit,
    onPreviewNotch: () -> Unit,
    onPreviewCapsule: (CapsuleItem) -> Unit,
    onOpenAiBubble: () -> Unit,
    onOpenScreenAsk: () -> Unit = {},
    onReplayIntro: () -> Unit = {},
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    var activeTab by remember { mutableStateOf(CompanionTab.CAPSULES) }
    var showCreator by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Header (strict pure black & white)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Image(
                    painter = painterResource(R.drawable.blend_wordmark),
                    contentDescription = "BLEND",
                    colorFilter = ColorFilter.tint(c.text),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(22.dp)
                )
                val subtitle = when {
                    !permissions.overlayGranted -> "Overlay permission needed"
                    config.serviceEnabled && AiFlavorImpl.isAvailable -> "v1.5 · AI Active"
                    config.serviceEnabled -> "v1.5 · Offline Active"
                    else -> "Paused"
                }
                Text(text = subtitle, color = c.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (showCreator) c.accent else c.card)
                        .border(1.dp, if (showCreator) c.accent else c.border, CircleShape)
                        .clickable {
                            onTickHaptic()
                            showCreator = !showCreator
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Coffee,
                        contentDescription = "Creator Studio",
                        tint = if (showCreator) c.accentFg else c.text,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .border(1.dp, c.border, CircleShape)
                        .clickable {
                            onTickHaptic()
                            onSetAppTheme(if (c.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle theme",
                        tint = c.text,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable {
                            onTickHaptic()
                            onPreviewNotch()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Preview",
                        color = c.accentFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Main Screen Content
        if (showCreator) {
            Box(modifier = Modifier.weight(1f)) {
                CreatorScreen(
                    onBack = { showCreator = false },
                    onTickHaptic = onTickHaptic
                )
            }
        } else {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "companionTabContent"
            ) { tab ->
                when (tab) {
                    CompanionTab.CAPSULES -> CapsulesManagerTab(
                        config = config,
                        onUpdateCapsules = onUpdateCapsules,
                        onPreviewCapsule = onPreviewCapsule,
                        onTickHaptic = onTickHaptic
                    )
                    CompanionTab.AI -> AiDedicatedTab(
                        config = config,
                        onOpenAiBubble = onOpenAiBubble,
                        onOpenScreenAsk = onOpenScreenAsk,
                        onPinAiCapsule = {
                            val nextNum = config.capsules.size + 1
                            val newCap = CapsuleItem(
                                id = "cap_${System.currentTimeMillis()}",
                                name = "AI Dot $nextNum",
                                uiMode = config.defaultUiMode,
                                role = CapsuleRole.AI,
                                shape = CapsuleHandleShape.DOT,
                                trigger = config.defaultTrigger,
                                features = listOf(CapsuleFeature.AI),
                                xFraction = 0.12f,
                                yFraction = 0.72f,
                                enabled = true
                            )
                            onUpdateCapsules(config.capsules + newCap)
                            activeTab = CompanionTab.CAPSULES
                        },
                        onTickHaptic = onTickHaptic
                    )
                    CompanionTab.APPS -> AppsTab(
                        selectedPackages = config.selectedApps,
                        installedApps = installedApps,
                        isLoading = isLoadingApps,
                        onUpdateSelected = onUpdateSelectedApps,
                        onTickHaptic = onTickHaptic
                    )
                    CompanionTab.STYLE -> StyleStudioTab(
                        config = config,
                        accessibilityEnabled = permissions.accessibilityGranted,
                        onSetNotchTheme = onSetNotchTheme,
                        onSetCapsuleStyle = onSetCapsuleStyle,
                        onSetDefaultUiMode = onSetDefaultUiMode,
                        onSetDefaultTrigger = onSetDefaultTrigger,
                        onSetAccentPreset = onSetAccentPreset,
                        onSetCapsuleOpacity = onSetCapsuleOpacity,
                        onSetEdgeGlow = onSetEdgeGlow,
                        onSetSemanticModeColors = onSetSemanticModeColors,
                        onSetShowFloatingLabel = onSetShowFloatingLabel,
                        onSetShowSliderPercent = onSetShowSliderPercent,
                        onSetAutoDismissSeconds = onSetAutoDismissSeconds,
                        onSetOpenTriggerMode = onSetOpenTriggerMode,
                        onSetConfirmMode = onSetConfirmMode,
                        onSetHoldDurationMs = onSetHoldDurationMs,
                        onSetHapticStrength = onSetHapticStrength,
                        onTestHaptic = onTestHaptic,
                        onSetEdgeSide = onSetEdgeSide,
                        onSetWidthScale = onSetWidthScale,
                        onSetHeightScale = onSetHeightScale,
                        onSetRadiusDp = onSetRadiusDp,
                        onSetFilletSweepDp = onSetFilletSweepDp,
                        onSetYOffset = onSetYOffset,
                        onSetHandleWidth = onSetHandleWidth,
                        onSetHandleLength = onSetHandleLength,
                        onSetHandleOpacity = onSetHandleOpacity,
                        onSetHandleGap = onSetHandleGap,
                        onSetHandleStyle = onSetHandleStyle,
                        onResetGeometry = onResetGeometry,
                        onSetDoubleTapLock = onSetDoubleTapLock,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onTickHaptic = onTickHaptic
                    )
                    CompanionTab.SETUP -> SetupTab(
                        config = config,
                        permissions = permissions,
                        onToggleService = onToggleService,
                        onOpenOverlayPermission = onOpenOverlayPermission,
                        onOpenDndPermission = onOpenDndPermission,
                        onOpenWriteSettings = onOpenWriteSettings,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onReplayIntro = onReplayIntro,
                        onOpenCreator = { showCreator = true },
                        onTickHaptic = onTickHaptic
                    )
                }
            }
        }

        // Curved-Notch Floating Bottom Navigation Bar (Pure B&W)
        Spacer(Modifier.height(4.dp))
        CurvedNotchBottomBar(
            items = remember { CompanionTab.entries.map { NotchNavItem(it.label, it.icon) } },
            selectedIndex = if (showCreator) CompanionTab.SETUP.ordinal else activeTab.ordinal,
            onSelect = { idx ->
                onTickHaptic()
                showCreator = false
                activeTab = CompanionTab.entries[idx]
            }
        )
        Spacer(Modifier.height(6.dp))
    }
}

// --- TAB 1: MULTI-CAPSULE MANAGER (Unlimited + Live Drag Map) ---

@Composable
private fun CapsulesManagerTab(
    config: EdgeConfig,
    onUpdateCapsules: (List<CapsuleItem>) -> Unit,
    onPreviewCapsule: (CapsuleItem) -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    val density = LocalDensity.current
    val capsules = config.capsules
    var selectedId by remember { mutableStateOf(capsules.firstOrNull()?.id.orEmpty()) }
    val selected = capsules.firstOrNull { it.id == selectedId } ?: capsules.firstOrNull()
    val availableFeatures = remember(AiFlavorImpl.isAvailable) {
        CapsuleFeature.entries.filter { it != CapsuleFeature.AI || AiFlavorImpl.isAvailable }
    }

    fun addNewCapsule(uiMode: CapsuleUiMode = config.defaultUiMode) {
        onTickHaptic()
        val idx = capsules.size + 1
        val isCircle = uiMode == CapsuleUiMode.CIRCLE
        val nc = CapsuleItem(
            id = "cap_${System.currentTimeMillis()}",
            name = if (isCircle) "Circle Dial $idx" else "Blend Capsule $idx",
            uiMode = uiMode,
            role = if (isCircle) CapsuleRole.CIRCLE else CapsuleRole.MODE,
            shape = if (isCircle) CapsuleHandleShape.DOT else CapsuleHandleShape.EDGE,
            trigger = config.defaultTrigger,
            features = availableFeatures,
            xFraction = if (idx % 2 == 1) 0.985f else 0.02f,
            yFraction = (0.34f + ((idx * 13) % 36) / 100f).coerceIn(0.18f, 0.82f),
            enabled = true
        )
        onUpdateCapsules(capsules + nc)
        selectedId = nc.id
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Edge Capsules", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (capsules.isEmpty()) "No default capsules · Create your own"
                    else "${capsules.count { it.enabled }} active · Drag on map or hold handle",
                    color = c.muted,
                    fontSize = 11.sp
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.accent)
                    .clickable { addNewCapsule() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Add, null, tint = c.accentFg, modifier = Modifier.size(14.dp))
                Text("Add", color = c.accentFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Live Placement Map (Drag any capsule anywhere!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (capsules.isEmpty()) 128.dp else 176.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    if (c.isDark) Brush.verticalGradient(listOf(Color(0xFF0A0A0A), Color(0xFF1A1A1A), Color(0xFF0A0A0A)))
                    else Brush.verticalGradient(listOf(Color(0xFFEBEBEB), Color(0xFFDCDCDC), Color(0xFFEBEBEB)))
                )
                .border(1.dp, c.border, RoundedCornerShape(24.dp))
        ) {
            val mapWPx = with(density) { maxWidth.toPx() }
            val mapHPx = with(density) { maxHeight.toPx() }

            Text(
                text = if (capsules.isEmpty()) "LIVE SCREEN MAP · EMPTY" else "LIVE SCREEN MAP · DRAG ANY HANDLE",
                color = c.muted,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
            )

            if (capsules.isEmpty()) {
                Text(
                    text = "No overlays pinned",
                    color = c.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            capsules.filter { it.enabled }.forEach { item ->
                val isSel = item.id == selected?.id
                val wDp = when (item.shape) {
                    CapsuleHandleShape.EDGE -> 8.dp
                    CapsuleHandleShape.DOT -> 28.dp
                    CapsuleHandleShape.PILL -> 44.dp
                }
                val hDp = when (item.shape) {
                    CapsuleHandleShape.EDGE -> 38.dp
                    CapsuleHandleShape.DOT -> 28.dp
                    CapsuleHandleShape.PILL -> 22.dp
                }
                val halfWPx = with(density) { (wDp / 2).toPx() }
                val halfHPx = with(density) { (hDp / 2).toPx() }
                val drawX = if (item.shape == CapsuleHandleShape.EDGE) {
                    if (item.edgeSide == EdgeSide.RIGHT) mapWPx - halfWPx - with(density) { 4.dp.toPx() }
                    else halfWPx + with(density) { 4.dp.toPx() }
                } else {
                    mapWPx * item.xFraction
                }
                val drawY = mapHPx * item.yFraction

                Box(
                    modifier = Modifier
                        .offset { IntOffset((drawX - halfWPx).roundToInt(), (drawY - halfHPx).roundToInt()) }
                        .width(wDp)
                        .height(hDp)
                        .clip(CircleShape)
                        .background(if (item.shape == CapsuleHandleShape.EDGE) c.accent else c.bg)
                        .border(if (isSel) 2.dp else 1.dp, c.accent, CircleShape)
                        .pointerInput(item.id, capsules.size) {
                            detectDragGestures(
                                onDragStart = { selectedId = item.id; onTickHaptic() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val updated = capsules.map { existing ->
                                        if (existing.id == item.id) {
                                            existing.copy(
                                                xFraction = (existing.xFraction + dragAmount.x / mapWPx).coerceIn(0.02f, 0.985f),
                                                yFraction = (existing.yFraction + dragAmount.y / mapHPx).coerceIn(0.10f, 0.90f)
                                            )
                                        } else existing
                                    }
                                    onUpdateCapsules(updated)
                                }
                            )
                        }
                        .clickable { selectedId = item.id; onTickHaptic() },
                    contentAlignment = Alignment.Center
                ) {
                    when (item.shape) {
                        CapsuleHandleShape.DOT -> {
                            val ic = when {
                                item.features.size == 1 && item.features.first() == CapsuleFeature.AI -> Icons.Rounded.AutoAwesome
                                item.uiMode == CapsuleUiMode.CIRCLE -> Icons.Rounded.Circle
                                else -> Icons.Rounded.Contrast
                            }
                            Icon(ic, item.name, tint = c.text, modifier = Modifier.size(13.dp))
                        }
                        CapsuleHandleShape.PILL -> {
                            Text(
                                (item.features.firstOrNull()?.short ?: "CAPS").take(4),
                                color = c.text,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        CapsuleHandleShape.EDGE -> Unit
                    }
                }
            }
        }

        if (capsules.isEmpty()) {
            SurfaceCard {
                Text("No Edge Capsules Yet", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Default capsules are removed. Create a Blend Capsule (S-curve) or Circle Dial and pick exact features & Press/Hold behavior.",
                    color = c.muted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(c.accent)
                            .clickable { addNewCapsule(CapsuleUiMode.CAPSULE) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = c.accentFg, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Blend Capsule", color = c.accentFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(c.pill)
                            .border(1.dp, c.border, CircleShape)
                            .clickable { addNewCapsule(CapsuleUiMode.CIRCLE) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Circle, null, tint = c.text, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Circle Dial", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Capsule selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                capsules.forEach { item ->
                    val isSel = item.id == selected?.id
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSel) c.accent else c.card)
                            .border(1.dp, if (isSel) c.accent else c.border, CircleShape)
                            .clickable { selectedId = item.id; onTickHaptic() }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = item.name,
                            color = if (isSel) c.accentFg else c.text,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Selected Capsule Editor
            if (selected != null) {
                SurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = selected.name,
                                onValueChange = { newName ->
                                    val clean = newName.take(26)
                                    onUpdateCapsules(capsules.map { if (it.id == selected.id) it.copy(name = clean) else it })
                                },
                                singleLine = true,
                                cursorBrush = SolidColor(c.text),
                                textStyle = TextStyle(color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                decorationBox = { inner ->
                                    Box {
                                        if (selected.name.isEmpty()) Text("Capsule Name", color = c.muted, fontSize = 14.sp)
                                        inner()
                                    }
                                }
                            )
                            Text(
                                "${selected.uiMode.label} · ${selected.trigger.label} · ${selected.features.size} features",
                                color = c.muted,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.pill)
                                    .clickable {
                                        onTickHaptic()
                                        onPreviewCapsule(selected)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text("Test", color = c.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(c.pill)
                                    .clickable {
                                        onTickHaptic()
                                        val next = capsules.filter { it.id != selected.id }
                                        onUpdateCapsules(next)
                                        selectedId = next.firstOrNull()?.id.orEmpty()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Delete", tint = c.text, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("UI Appearance", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(5.dp))
                    SegmentedPill(
                        options = CapsuleUiMode.entries.map { it.label },
                        selectedIndex = selected.uiMode.ordinal,
                        onSelect = { idx ->
                            onTickHaptic()
                            val mode = CapsuleUiMode.entries[idx]
                            val updated = capsules.map {
                                if (it.id == selected.id) {
                                    it.copy(
                                        uiMode = mode,
                                        role = if (mode == CapsuleUiMode.CIRCLE) CapsuleRole.CIRCLE else CapsuleRole.MODE
                                    )
                                } else it
                            }
                            onUpdateCapsules(updated)
                        }
                    )

                    Spacer(Modifier.height(10.dp))
                    Text("Features Shown", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(5.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        availableFeatures.forEach { feat ->
                            val enabledFeat = selected.features.contains(feat)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (enabledFeat) c.accent else c.pill)
                                    .clickable {
                                        onTickHaptic()
                                        val nextFeats = if (enabledFeat) {
                                            if (selected.features.size > 1) selected.features.filter { it != feat }
                                            else selected.features
                                        } else {
                                            availableFeatures.filter { it == feat || selected.features.contains(it) }
                                        }
                                        val updated = capsules.map {
                                            if (it.id == selected.id) it.copy(features = nextFeats) else it
                                        }
                                        onUpdateCapsules(updated)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = feat.label,
                                    color = if (enabledFeat) c.accentFg else c.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Toggle Gesture", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(5.dp))
                    SegmentedPill(
                        options = CapsuleTrigger.entries.map { it.label },
                        selectedIndex = selected.trigger.ordinal,
                        onSelect = { idx ->
                            onTickHaptic()
                            val trig = CapsuleTrigger.entries[idx]
                            val updated = capsules.map {
                                if (it.id == selected.id) it.copy(trigger = trig) else it
                            }
                            onUpdateCapsules(updated)
                        }
                    )

                    Spacer(Modifier.height(10.dp))
                    Text("Handle Shape", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(5.dp))
                    SegmentedPill(
                        options = CapsuleHandleShape.entries.map { it.label },
                        selectedIndex = selected.shape.ordinal,
                        onSelect = { idx ->
                            onTickHaptic()
                            val updated = capsules.map {
                                if (it.id == selected.id) it.copy(shape = CapsuleHandleShape.entries[idx]) else it
                            }
                            onUpdateCapsules(updated)
                        }
                    )

                    Spacer(Modifier.height(10.dp))
                    LabeledSlider(
                        label = "Horizontal (X)",
                        valueText = "${(selected.xFraction * 100).roundToInt()}%",
                        value = selected.xFraction,
                        range = 0.02f..0.985f,
                        onValueChange = { v ->
                            onUpdateCapsules(capsules.map { if (it.id == selected.id) it.copy(xFraction = v) else it })
                        }
                    )
                    LabeledSlider(
                        label = "Vertical (Y)",
                        valueText = "${(selected.yFraction * 100).roundToInt()}%",
                        value = selected.yFraction,
                        range = 0.10f..0.90f,
                        onValueChange = { v ->
                            onUpdateCapsules(capsules.map { if (it.id == selected.id) it.copy(yFraction = v) else it })
                        }
                    )
                    CompactToggleRow(
                        title = "Show on Screen",
                        subtitle = "Toggle this capsule active over apps",
                        checked = selected.enabled
                    ) { on ->
                        onTickHaptic()
                        onUpdateCapsules(capsules.map { if (it.id == selected.id) it.copy(enabled = on) else it })
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// --- TAB 2: DEDICATED TOP-LEVEL AI & API KEY TAB ---

@Composable
private fun AiDedicatedTab(
    config: EdgeConfig,
    onOpenAiBubble: () -> Unit,
    onOpenScreenAsk: () -> Unit,
    onPinAiCapsule: () -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("BLEND AI", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (AiFlavorImpl.isAvailable) "BYO key · Encrypted via Android Keystore" else "Zero-network Offline Edition",
                    color = c.muted,
                    fontSize = 11.sp
                )
            }
            if (AiFlavorImpl.isAvailable) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.card)
                            .border(1.dp, c.border, CircleShape)
                            .clickable { onTickHaptic(); onOpenScreenAsk() }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text("Screen", color = c.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.accent)
                            .clickable { onTickHaptic(); onOpenAiBubble() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("Open AI", color = c.accentFg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AiFlavorImpl.SettingsCard(config = config, onTick = onTickHaptic)

        if (AiFlavorImpl.isAvailable) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(c.card)
                    .border(1.dp, c.border, CircleShape)
                    .clickable { onTickHaptic(); onPinAiCapsule() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+ Pin Dedicated Floating AI Capsule", color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// --- TAB 3: 5 PINNED APPS ---

@Composable
private fun AppsTab(
    selectedPackages: List<String>,
    installedApps: List<InstalledAppInfo>,
    isLoading: Boolean,
    onUpdateSelected: (List<String>) -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    val density = LocalDensity.current
    var query by remember { mutableStateOf("") }

    val byPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val pinned = remember(selectedPackages, byPackage) { selectedPackages.mapNotNull { byPackage[it] } }
    val filtered = remember(installedApps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(density) { 52.dp.toPx() }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Circle Orbit Apps (drag to sort)", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.accent)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${pinned.size}/${PreferencesRepository.MAX_PINNED_APPS}",
                        color = c.accentFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (pinned.isEmpty()) {
                Text("Tap up to 5 installed apps below.", color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pinned.forEachIndexed { idx, app ->
                        val isDragging = draggingIndex == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .zIndex(if (isDragging) 1f else 0f)
                                .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                                .graphicsLayer {
                                    val s = if (isDragging) 1.03f else 1f
                                    scaleX = s; scaleY = s
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.pill)
                                .pointerInput(pinned.size, idx) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { draggingIndex = idx; dragOffsetY = 0f; onTickHaptic() },
                                        onDragCancel = { draggingIndex = -1; dragOffsetY = 0f },
                                        onDragEnd = { draggingIndex = -1; dragOffsetY = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val moveBy = (dragOffsetY / rowHeightPx).roundToInt()
                                            val cur = draggingIndex
                                            if (cur >= 0 && moveBy != 0) {
                                                val target = (cur + moveBy).coerceIn(0, pinned.lastIndex)
                                                if (target != cur) {
                                                    val m = pinned.map { it.packageName }.toMutableList()
                                                    val item = m.removeAt(cur)
                                                    m.add(target, item)
                                                    onUpdateSelected(m)
                                                    draggingIndex = target
                                                    dragOffsetY -= (target - cur) * rowHeightPx
                                                    onTickHaptic()
                                                }
                                            }
                                        }
                                    )
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DragIndicator, "Reorder", tint = c.muted, modifier = Modifier.size(16.dp))
                                AppIconThumb(app)
                                Text(app.label, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (idx > 0) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowUp, "Move up", tint = c.muted,
                                        modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                                            val m = pinned.map { it.packageName }.toMutableList()
                                            val item = m.removeAt(idx); m.add(idx - 1, item)
                                            onUpdateSelected(m); onTickHaptic()
                                        }.padding(2.dp)
                                    )
                                }
                                if (idx < pinned.lastIndex) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown, "Move down", tint = c.muted,
                                        modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                                            val m = pinned.map { it.packageName }.toMutableList()
                                            val item = m.removeAt(idx); m.add(idx + 1, item)
                                            onUpdateSelected(m); onTickHaptic()
                                        }.padding(2.dp)
                                    )
                                }
                                Icon(
                                    Icons.Rounded.Close, "Remove", tint = c.muted,
                                    modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                                        onUpdateSelected(pinned.map { it.packageName }.filter { it != app.packageName })
                                        onTickHaptic()
                                    }.padding(3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(c.card)
                .border(1.dp, c.border, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.muted, modifier = Modifier.size(16.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                cursorBrush = SolidColor(c.text),
                textStyle = TextStyle(color = c.text, fontSize = 13.sp),
                decorationBox = { inner ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search installed apps…", color = c.muted, fontSize = 13.sp)
                        inner()
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (isLoading) {
            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                Text("Loading installed apps…", color = c.muted, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val isPinned = selectedPackages.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.card)
                            .border(1.dp, if (isPinned) c.accent else c.border, RoundedCornerShape(16.dp))
                            .clickable {
                                val cur = selectedPackages.toMutableList()
                                if (isPinned) {
                                    cur.remove(app.packageName)
                                    onUpdateSelected(cur); onTickHaptic()
                                } else if (cur.size < PreferencesRepository.MAX_PINNED_APPS) {
                                    cur.add(app.packageName)
                                    onUpdateSelected(cur); onTickHaptic()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AppIconThumb(app)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = c.muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isPinned) c.accent else c.pill)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (isPinned) "Added" else "Add", color = if (isPinned) c.accentFg else c.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// --- TAB 4: STYLE & GEOMETRY ---

@Composable
private fun StyleStudioTab(
    config: EdgeConfig,
    accessibilityEnabled: Boolean,
    onSetNotchTheme: (NotchThemeMode) -> Unit,
    onSetCapsuleStyle: (CapsuleStyle) -> Unit,
    onSetDefaultUiMode: (CapsuleUiMode) -> Unit,
    onSetDefaultTrigger: (CapsuleTrigger) -> Unit,
    onSetAccentPreset: (AccentPreset) -> Unit,
    onSetCapsuleOpacity: (Float) -> Unit,
    onSetEdgeGlow: (Boolean) -> Unit,
    onSetSemanticModeColors: (Boolean) -> Unit,
    onSetShowFloatingLabel: (Boolean) -> Unit,
    onSetShowSliderPercent: (Boolean) -> Unit,
    onSetAutoDismissSeconds: (Int) -> Unit,
    onSetOpenTriggerMode: (OpenTriggerMode) -> Unit,
    onSetConfirmMode: (ConfirmMode) -> Unit,
    onSetHoldDurationMs: (Int) -> Unit,
    onSetHapticStrength: (HapticStrength) -> Unit,
    onTestHaptic: () -> Unit,
    onSetEdgeSide: (EdgeSide) -> Unit,
    onSetWidthScale: (Float) -> Unit,
    onSetHeightScale: (Float) -> Unit,
    onSetRadiusDp: (Float) -> Unit,
    onSetFilletSweepDp: (Float) -> Unit,
    onSetYOffset: (Float) -> Unit,
    onSetHandleWidth: (Float) -> Unit,
    onSetHandleLength: (Float) -> Unit,
    onSetHandleOpacity: (Float) -> Unit,
    onSetHandleGap: (Float) -> Unit,
    onSetHandleStyle: (HandleStyle) -> Unit,
    onResetGeometry: () -> Unit,
    onSetDoubleTapLock: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    val dismissOptions = listOf(0, 5, 8, 12)
    val usesHold = config.openTriggerMode != OpenTriggerMode.SLIDE || config.confirmMode != ConfirmMode.SLIDE_ONLY

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        InlineCapsulePreview(config = config)

        SurfaceCard {
            CardHeaderRow("Default UI Appearance", config.defaultUiMode.label)
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = CapsuleUiMode.entries.map { it.label },
                selectedIndex = config.defaultUiMode.ordinal,
                onSelect = { idx ->
                    onTickHaptic()
                    val mode = CapsuleUiMode.entries[idx]
                    onSetDefaultUiMode(mode)
                    onSetCapsuleStyle(if (mode == CapsuleUiMode.CIRCLE) CapsuleStyle.CIRCLE else CapsuleStyle.ROUNDED)
                }
            )
            Spacer(Modifier.height(12.dp))
            CardHeaderRow("Default Toggle Gesture", config.defaultTrigger.label)
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = CapsuleTrigger.entries.map { it.label },
                selectedIndex = config.defaultTrigger.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetDefaultTrigger(CapsuleTrigger.entries[idx]) }
            )
            Spacer(Modifier.height(12.dp))
            CardHeaderRow("Notch Contour Shape", config.capsuleStyle.label)
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = CapsuleStyle.entries.map { it.label },
                selectedIndex = config.capsuleStyle.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetCapsuleStyle(CapsuleStyle.entries[idx]) }
            )
            Spacer(Modifier.height(12.dp))
            CardHeaderRow("Surface Theme", config.notchTheme.name)
            Spacer(Modifier.height(6.dp))
            SegmentedPill(
                options = listOf("OLED", "White", "Auto"),
                selectedIndex = config.notchTheme.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetNotchTheme(NotchThemeMode.entries[idx]) }
            )
            Spacer(Modifier.height(12.dp))
            CardHeaderRow("Monochrome / Contrast", config.accentPreset.label)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentPreset.entries.forEach { preset ->
                    val active = preset == config.accentPreset
                    val swatch = when (preset) {
                        AccentPreset.PURE -> c.accent
                        else -> Color(preset.colorHex)
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(if (active) 2.5.dp else 1.dp, if (active) c.text else c.border, CircleShape)
                            .clickable { onTickHaptic(); onSetAccentPreset(preset) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) {
                            Icon(
                                Icons.Rounded.Check,
                                preset.label,
                                tint = if (preset == AccentPreset.PURE) c.accentFg else Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LabeledSlider("Opacity", "${(config.capsuleOpacity * 100).roundToInt()}%", config.capsuleOpacity, 0.55f..1.0f, onSetCapsuleOpacity)
            CompactToggleRow("Hairline Rim", "Subtle outline along bezel contour", config.edgeGlowEnabled) { onTickHaptic(); onSetEdgeGlow(it) }
            CompactToggleRow("Floating Label", "Uppercase label beside circle/notch", config.showFloatingLabel) { onTickHaptic(); onSetShowFloatingLabel(it) }
            CompactToggleRow("Arc % Numbers", "Show numeric VOL / BRI readouts", config.showSliderPercent) { onTickHaptic(); onSetShowSliderPercent(it) }
        }

        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Geometry & Edge", color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier.clip(CircleShape).background(c.pill)
                        .clickable { onTickHaptic(); onResetGeometry() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("Reset", color = c.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = listOf("Left Edge", "Right Edge"),
                selectedIndex = config.edgeSide.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetEdgeSide(EdgeSide.entries[idx]) }
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Width", "${(config.notchWidthScale * 100).roundToInt()}%", config.notchWidthScale, 0.78f..1.50f, onSetWidthScale)
            LabeledSlider("Height", "${(config.notchHeightScale * 100).roundToInt()}%", config.notchHeightScale, 0.78f..1.40f, onSetHeightScale)
            LabeledSlider("Corner Radius", "${config.notchRadiusDp.roundToInt()}dp", config.notchRadiusDp, 6f..42f, onSetRadiusDp)
            LabeledSlider("Fillet Sweep", "${config.filletSweepDp.roundToInt()}dp", config.filletSweepDp, 14f..62f, onSetFilletSweepDp)
            LabeledSlider("Handle Length", "${config.handleLengthDp.roundToInt()}dp", config.handleLengthDp, 24f..92f, onSetHandleLength)
            LabeledSlider("Handle Thickness", "${"%.1f".format(config.handleWidthDp)}dp", config.handleWidthDp, 2f..8f, onSetHandleWidth)
            LabeledSlider("Handle Opacity", "${(config.handleOpacity * 100).roundToInt()}%", config.handleOpacity, 0.10f..1.0f, onSetHandleOpacity)
        }

        SurfaceCard {
            CardHeaderRow("Trigger & Haptics", config.hapticStrength.name)
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = OpenTriggerMode.entries.map { it.label },
                selectedIndex = config.openTriggerMode.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetOpenTriggerMode(OpenTriggerMode.entries[idx]) }
            )
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = ConfirmMode.entries.map { it.label },
                selectedIndex = config.confirmMode.ordinal,
                onSelect = { idx -> onTickHaptic(); onSetConfirmMode(ConfirmMode.entries[idx]) }
            )
            AnimatedVisibility(visible = usesHold) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    LabeledSlider("Hold Duration", "${config.holdDurationMs}ms", config.holdDurationMs.toFloat(), 300f..900f) {
                        onSetHoldDurationMs((it / 25f).roundToInt() * 25)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SegmentedPill(
                options = listOf("Off", "5s", "8s", "12s"),
                selectedIndex = dismissOptions.indexOf(config.autoDismissSeconds).coerceAtLeast(0),
                onSelect = { idx -> onTickHaptic(); onSetAutoDismissSeconds(dismissOptions[idx]) }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Haptic Strength", color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier.clip(CircleShape).background(c.pill).clickable { onTestHaptic() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("Test Pulse", color = c.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(6.dp))
            SegmentedPill(
                options = listOf("Crisp", "Strong", "Max"),
                selectedIndex = config.hapticStrength.ordinal,
                onSelect = { idx -> onSetHapticStrength(HapticStrength.entries[idx]) }
            )
            Spacer(Modifier.height(6.dp))
            CompactToggleRow(
                title = "Double-Tap to Lock",
                subtitle = if (accessibilityEnabled) "Double-tap any handle to lock screen" else "Requires optional Accessibility Service",
                checked = config.doubleTapLockEnabled
            ) { en ->
                onTickHaptic()
                if (en && !accessibilityEnabled) onOpenAccessibilitySettings()
                else onSetDoubleTapLock(en)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// --- TAB 5: SETUP & BACKUP ---

@Composable
private fun SetupTab(
    config: EdgeConfig,
    permissions: PermissionSnapshot,
    onToggleService: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenDndPermission: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReplayIntro: () -> Unit,
    onOpenCreator: () -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    val progress by animateFloatAsState(
        targetValue = permissions.grantedCount / 4f,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "permProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (config.serviceEnabled && permissions.overlayGranted) c.accent else c.muted)
                        )
                        Text("Edge Overlay Service", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${permissions.grantedCount}/4 permissions configured", color = c.muted, fontSize = 12.sp)
                }
                Switch(
                    checked = config.serviceEnabled,
                    onCheckedChange = { wantOn ->
                        if (wantOn && !permissions.overlayGranted) onOpenOverlayPermission()
                        else onToggleService(wantOn)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.accentFg,
                        checkedTrackColor = c.accent,
                        uncheckedThumbColor = c.muted,
                        uncheckedTrackColor = c.pill,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(c.pill)) {
                Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(c.accent))
            }
        }

        PermissionRowCard("Display over other apps", "SYSTEM_ALERT_WINDOW · Required", permissions.overlayGranted, onOpenOverlayPermission)
        PermissionRowCard("Do Not Disturb access", "Required for Silent ringer mode", permissions.dndGranted, onOpenDndPermission)
        PermissionRowCard("Modify system settings", "WRITE_SETTINGS · Brightness & Rotate", permissions.writeSettingsGranted, onOpenWriteSettings)
        PermissionRowCard("Accessibility Service", "Optional · Lock & Screenshot", permissions.accessibilityGranted, onOpenAccessibilitySettings)

        if (!permissions.accessibilityGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Android 13–15 tip: If Accessibility is greyed out after sideloading, open App Info → ⋮ → Allow restricted settings.",
                    color = c.muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Creator & Buy Me a Coffee", color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Text("@amaterasu_106 · Builder & support", color = c.muted, fontSize = 11.sp)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable { onTickHaptic(); onOpenCreator() }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Coffee, null, tint = c.accentFg, modifier = Modifier.size(14.dp))
                    Text("Open", color = c.accentFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("BLEND Intro Video", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Replay the first-run animation", color = c.muted, fontSize = 11.sp)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.pill)
                        .clickable { onTickHaptic(); onReplayIntro() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = c.text, modifier = Modifier.size(15.dp))
                    Text("Play", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        SurfaceCard {
            CardHeaderRow("Backup & Restore", "Local JSON")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.weight(1f).clip(CircleShape).background(c.pill)
                        .clickable { onTickHaptic(); onExportBackup() }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FileUpload, null, tint = c.text, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export JSON", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.weight(1f).clip(CircleShape).background(c.pill)
                        .clickable { onTickHaptic(); onImportBackup() }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FileDownload, null, tint = c.text, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import JSON", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Shield, null, tint = c.text, modifier = Modifier.size(18.dp))
            Text(
                text = if (AiFlavorImpl.isAvailable) {
                    "AI Edition: zero ads, zero analytics. API keys are Keystore-encrypted and sent only to your endpoint."
                } else {
                    "Zero bloat: no INTERNET permission, no ads, no analytics. Stored locally with DataStore."
                },
                color = c.muted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

// --- Shared Monochrome Components ---

@Composable
private fun CompactToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalNudgeColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = c.muted, fontSize = 10.5.sp, lineHeight = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.accentFg,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.muted,
                uncheckedTrackColor = c.pill,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun AppIconThumb(app: InstalledAppInfo) {
    val c = LocalNudgeColors.current
    if (app.icon != null) {
        Image(app.icon, app.label, modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)))
    } else {
        Box(modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(c.pill), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Apps, app.label, tint = c.muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun SurfaceCard(content: @Composable () -> Unit) {
    val c = LocalNudgeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) { content() }
}

@Composable
internal fun CardHeaderRow(title: String, trailing: String) {
    val c = LocalNudgeColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Text(trailing, color = c.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun PermissionRowCard(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    val c = LocalNudgeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = c.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (granted) c.accent else c.pill)
                .padding(horizontal = 11.dp, vertical = 5.dp)
        ) {
            Text(if (granted) "OK" else "Grant", color = if (granted) c.accentFg else c.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val c = LocalNudgeColors.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = c.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.pill
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun SegmentedPill(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val c = LocalNudgeColors.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(CircleShape)
            .background(c.pill)
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(stiffness = 380f, dampingRatio = 0.80f),
            label = "segThumb"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .height(28.dp)
                .clip(CircleShape)
                .background(c.accent)
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) c.accentFg else c.muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
