package com.nudge.edge.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.nudgeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nudge_edge_prefs"
)

enum class EdgeSide { LEFT, RIGHT }
enum class NotchThemeMode { OLED, LIGHT, AUTO }
enum class AppThemeMode { SYSTEM, DARK, LIGHT }
enum class HapticStrength(val amplitudeScale: Float) {
    CRISP(0.65f),
    STRONG(1.0f),
    MAX(1.35f)
}

enum class OpenTriggerMode(val label: String) {
    SLIDE("Slide"),
    LONG_PRESS("Hold"),
    BOTH("Both")
}

enum class ConfirmMode(val label: String) {
    SLIDE_ONLY("Slide"),
    LONG_PRESS("Hold"),
    BOTH("Both")
}

/** 4 capsule silhouettes: Edge-Blended S-Curve, Flat, Pill, Circle Dial. */
enum class CapsuleStyle(val label: String) {
    CIRCLE("Circle"),
    ROUNDED("Rounded"),
    FLAT("Flat"),
    PILL("Pill")
}

enum class HandleStyle(val label: String) {
    SOLID("Solid"),
    OUTLINE("Outline"),
    GLOW("Glow")
}

/** Strict monochrome Pure B&W default, with optional contrast presets. */
enum class AccentPreset(val label: String, val colorHex: Long) {
    PURE("B&W", 0xFFFFFFFFL),
    SILVER("Silver", 0xFFD0D0D0L),
    GRAPHITE("Slate", 0xFF8A8A8AL),
    GOLD("Gold", 0xFFD4A56AL),
    RED("Red", 0xFFFF3B30L);

    fun resolve(isLightNotch: Boolean): Color = when (this) {
        PURE -> if (isLightNotch) Color.Black else Color.White
        SILVER -> if (isLightNotch) Color(0xFF2B2B2B) else Color(0xFFD0D0D0)
        GRAPHITE -> if (isLightNotch) Color(0xFF4D4D4D) else Color(0xFF9A9A9A)
        else -> Color(colorHex)
    }

    fun onAccent(isLightNotch: Boolean): Color = when (this) {
        PURE -> if (isLightNotch) Color.White else Color.Black
        SILVER -> if (isLightNotch) Color.White else Color.Black
        GRAPHITE -> if (isLightNotch) Color.White else Color.Black
        RED -> Color.White
        else -> Color(0xFF0D0D0F)
    }
}

enum class CapsuleUiMode(val label: String) {
    CAPSULE("Blend Capsule"),
    CIRCLE("Circle Dial")
}

enum class CapsuleTrigger(val label: String) {
    PRESS("Press"),
    HOLD("Press & Hold"),
    BOTH("Both")
}

enum class CapsuleFeature(val short: String, val label: String) {
    MODE("MOD", "Mode"),
    APPS("APP", "Apps"),
    CTRL("VOL", "VOL/BRI"),
    QUICK("ACT", "Actions"),
    AI("AI", "AI")
}

enum class CapsuleRole(val label: String) {
    CIRCLE("Circle"),
    AI("AI"),
    CTRL("CTRL"),
    APPS("Apps"),
    MODE("Mode"),
    LOCK("Lock")
}

enum class CapsuleHandleShape(val label: String) {
    EDGE("Edge"),
    DOT("Dot"),
    PILL("Pill")
}

data class CapsuleItem(
    val id: String,
    val name: String,
    val uiMode: CapsuleUiMode = CapsuleUiMode.CAPSULE,
    val role: CapsuleRole = CapsuleRole.MODE,
    val shape: CapsuleHandleShape = CapsuleHandleShape.EDGE,
    val trigger: CapsuleTrigger = CapsuleTrigger.PRESS,
    val features: List<CapsuleFeature> = CapsuleFeature.entries.toList(),
    val xFraction: Float = 0.985f,
    val yFraction: Float = 0.50f,
    val enabled: Boolean = true
) {
    val edgeSide: EdgeSide
        get() = if (xFraction >= 0.5f) EdgeSide.RIGHT else EdgeSide.LEFT
}

data class EdgeConfig(
    val serviceEnabled: Boolean = true,
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    val yOffsetFraction: Float = 0.50f,

    val handleWidthDp: Float = 3.5f,
    val handleLengthDp: Float = 54f,
    val handleOpacity: Float = 0.85f,
    val handleEdgeGapDp: Float = 2.0f,
    val handleStyle: HandleStyle = HandleStyle.SOLID,

    val capsuleStyle: CapsuleStyle = CapsuleStyle.ROUNDED,
    val defaultUiMode: CapsuleUiMode = CapsuleUiMode.CAPSULE,
    val defaultTrigger: CapsuleTrigger = CapsuleTrigger.PRESS,
    val notchWidthScale: Float = 1.0f,
    val notchHeightScale: Float = 1.0f,
    val notchRadiusDp: Float = 28f,
    val filletSweepDp: Float = 44f,
    val capsuleOpacity: Float = 1.0f,
    val edgeGlowEnabled: Boolean = false,
    val accentPreset: AccentPreset = AccentPreset.PURE,
    val semanticModeColors: Boolean = false,
    val showFloatingLabel: Boolean = true,
    val showSliderPercent: Boolean = true,
    val autoDismissSeconds: Int = 8,

    val openTriggerMode: OpenTriggerMode = OpenTriggerMode.BOTH,
    val confirmMode: ConfirmMode = ConfirmMode.BOTH,
    val holdDurationMs: Int = 550,

    val notchTheme: NotchThemeMode = NotchThemeMode.OLED,
    val appTheme: AppThemeMode = AppThemeMode.DARK,
    val hapticStrength: HapticStrength = HapticStrength.STRONG,
    val doubleTapLockEnabled: Boolean = false,
    val onboardingSeen: Boolean = false,
    val selectedApps: List<String> = emptyList(),
    val capsules: List<CapsuleItem> = emptyList()
)

/** Zero default capsules — user creates and places only what they want. */
fun defaultCapsules(): List<CapsuleItem> = emptyList()

object CapsuleCodec {
    fun encode(items: List<CapsuleItem>): String {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("uiMode", c.uiMode.name)
                    put("role", c.role.name)
                    put("shape", c.shape.name)
                    put("trigger", c.trigger.name)
                    put("features", JSONArray(c.features.map { it.name }))
                    put("x", c.xFraction.toDouble())
                    put("y", c.yFraction.toDouble())
                    put("enabled", c.enabled)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<CapsuleItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val role = safeEnum(o.optString("role"), CapsuleRole.MODE)
                    val uiMode = if (o.has("uiMode")) {
                        safeEnum(o.optString("uiMode"), CapsuleUiMode.CAPSULE)
                    } else if (role == CapsuleRole.CIRCLE) {
                        CapsuleUiMode.CIRCLE
                    } else {
                        CapsuleUiMode.CAPSULE
                    }
                    val featsArr = o.optJSONArray("features")
                    val features = if (featsArr != null) {
                        (0 until featsArr.length()).mapNotNull { fi ->
                            runCatching { CapsuleFeature.valueOf(featsArr.optString(fi)) }.getOrNull()
                        }.distinct().ifEmpty { CapsuleFeature.entries.toList() }
                    } else {
                        CapsuleFeature.entries.toList()
                    }
                    add(
                        CapsuleItem(
                            id = o.optString("id", "cap_$i").ifBlank { "cap_$i" },
                            name = o.optString("name", "Capsule ${i + 1}").ifBlank { "Capsule ${i + 1}" },
                            uiMode = uiMode,
                            role = role,
                            shape = safeEnum(o.optString("shape"), CapsuleHandleShape.EDGE),
                            trigger = safeEnum(o.optString("trigger"), CapsuleTrigger.PRESS),
                            features = features,
                            xFraction = o.optDouble("x", 0.985).toFloat().coerceIn(0.02f, 0.985f),
                            yFraction = o.optDouble("y", 0.50).toFloat().coerceIn(0.10f, 0.90f),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private inline fun <reified T : Enum<T>> safeEnum(name: String, fallback: T): T =
        if (name.isBlank()) fallback else runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val EDGE_SIDE = stringPreferencesKey("edge_side")
        val Y_OFFSET = floatPreferencesKey("y_offset_fraction")

        val HANDLE_WIDTH = floatPreferencesKey("handle_width_dp")
        val HANDLE_LENGTH = floatPreferencesKey("handle_length_dp")
        val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
        val HANDLE_GAP = floatPreferencesKey("handle_edge_gap_dp")
        val HANDLE_STYLE = stringPreferencesKey("handle_style")

        val CAPSULE_STYLE = stringPreferencesKey("capsule_style")
        val DEFAULT_UI_MODE = stringPreferencesKey("default_ui_mode_v15")
        val DEFAULT_TRIGGER = stringPreferencesKey("default_trigger_v15")
        val WIDTH_SCALE = floatPreferencesKey("notch_width_scale")
        val HEIGHT_SCALE = floatPreferencesKey("notch_height_scale")
        val NOTCH_RADIUS = floatPreferencesKey("notch_radius_dp")
        val FILLET_SWEEP = floatPreferencesKey("fillet_sweep_dp")
        val CAPSULE_OPACITY = floatPreferencesKey("capsule_opacity")
        val EDGE_GLOW = booleanPreferencesKey("edge_glow_enabled")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val SEMANTIC_MODE_COLORS = booleanPreferencesKey("semantic_mode_colors")
        val SHOW_FLOATING_LABEL = booleanPreferencesKey("show_floating_label")
        val SHOW_SLIDER_PERCENT = booleanPreferencesKey("show_slider_percent")
        val AUTO_DISMISS_SEC = intPreferencesKey("auto_dismiss_seconds")

        val OPEN_TRIGGER_MODE = stringPreferencesKey("open_trigger_mode")
        val CONFIRM_MODE = stringPreferencesKey("confirm_mode")
        val HOLD_DURATION_MS = intPreferencesKey("hold_duration_ms")

        val NOTCH_THEME = stringPreferencesKey("notch_theme")
        val APP_THEME = stringPreferencesKey("app_theme")
        val HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen_v14")
        val SELECTED_APPS = stringPreferencesKey("selected_apps")
        val CAPSULES_JSON = stringPreferencesKey("capsules_json_v15")
    }

    val configFlow: Flow<EdgeConfig> = context.nudgeDataStore.data.map { p ->
        val rawApps = p[Keys.SELECTED_APPS].orEmpty()
        val parsedApps = rawApps
            .split(APPS_DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_PINNED_APPS)

        val capsules = CapsuleCodec.decode(p[Keys.CAPSULES_JSON])

        EdgeConfig(
            serviceEnabled = p[Keys.SERVICE_ENABLED] ?: true,
            edgeSide = p[Keys.EDGE_SIDE]?.let { safeEnum(it, EdgeSide.RIGHT) } ?: EdgeSide.RIGHT,
            yOffsetFraction = (p[Keys.Y_OFFSET] ?: 0.50f).coerceIn(0.18f, 0.82f),

            handleWidthDp = (p[Keys.HANDLE_WIDTH] ?: 3.5f).coerceIn(2f, 8f),
            handleLengthDp = (p[Keys.HANDLE_LENGTH] ?: 54f).coerceIn(24f, 92f),
            handleOpacity = (p[Keys.HANDLE_OPACITY] ?: 0.85f).coerceIn(0.10f, 1.0f),
            handleEdgeGapDp = (p[Keys.HANDLE_GAP] ?: 2.0f).coerceIn(0f, 8f),
            handleStyle = p[Keys.HANDLE_STYLE]?.let { safeEnum(it, HandleStyle.SOLID) } ?: HandleStyle.SOLID,

            capsuleStyle = p[Keys.CAPSULE_STYLE]?.let { safeEnum(it, CapsuleStyle.ROUNDED) } ?: CapsuleStyle.ROUNDED,
            defaultUiMode = p[Keys.DEFAULT_UI_MODE]?.let { safeEnum(it, CapsuleUiMode.CAPSULE) } ?: CapsuleUiMode.CAPSULE,
            defaultTrigger = p[Keys.DEFAULT_TRIGGER]?.let { safeEnum(it, CapsuleTrigger.PRESS) } ?: CapsuleTrigger.PRESS,
            notchWidthScale = (p[Keys.WIDTH_SCALE] ?: 1.0f).coerceIn(0.78f, 1.50f),
            notchHeightScale = (p[Keys.HEIGHT_SCALE] ?: 1.0f).coerceIn(0.78f, 1.40f),
            notchRadiusDp = (p[Keys.NOTCH_RADIUS] ?: 28f).coerceIn(6f, 42f),
            filletSweepDp = (p[Keys.FILLET_SWEEP] ?: 44f).coerceIn(14f, 62f),
            capsuleOpacity = (p[Keys.CAPSULE_OPACITY] ?: 1.0f).coerceIn(0.55f, 1.0f),
            edgeGlowEnabled = p[Keys.EDGE_GLOW] ?: false,
            accentPreset = p[Keys.ACCENT_PRESET]?.let { safeEnum(it, AccentPreset.PURE) } ?: AccentPreset.PURE,
            semanticModeColors = p[Keys.SEMANTIC_MODE_COLORS] ?: false,
            showFloatingLabel = p[Keys.SHOW_FLOATING_LABEL] ?: true,
            showSliderPercent = p[Keys.SHOW_SLIDER_PERCENT] ?: true,
            autoDismissSeconds = (p[Keys.AUTO_DISMISS_SEC] ?: 8).coerceIn(0, 15),

            openTriggerMode = p[Keys.OPEN_TRIGGER_MODE]?.let { safeEnum(it, OpenTriggerMode.BOTH) } ?: OpenTriggerMode.BOTH,
            confirmMode = p[Keys.CONFIRM_MODE]?.let { safeEnum(it, ConfirmMode.BOTH) } ?: ConfirmMode.BOTH,
            holdDurationMs = (p[Keys.HOLD_DURATION_MS] ?: 550).coerceIn(300, 900),

            notchTheme = p[Keys.NOTCH_THEME]?.let { safeEnum(it, NotchThemeMode.OLED) } ?: NotchThemeMode.OLED,
            appTheme = p[Keys.APP_THEME]?.let { safeEnum(it, AppThemeMode.DARK) } ?: AppThemeMode.DARK,
            hapticStrength = p[Keys.HAPTIC_STRENGTH]?.let { safeEnum(it, HapticStrength.STRONG) } ?: HapticStrength.STRONG,
            doubleTapLockEnabled = p[Keys.DOUBLE_TAP_LOCK] ?: false,
            onboardingSeen = p[Keys.ONBOARDING_SEEN] ?: false,
            selectedApps = parsedApps,
            capsules = capsules
        )
    }

    suspend fun applyFullConfig(config: EdgeConfig) {
        context.nudgeDataStore.edit { p ->
            p[Keys.SERVICE_ENABLED] = config.serviceEnabled
            p[Keys.EDGE_SIDE] = config.edgeSide.name
            p[Keys.Y_OFFSET] = config.yOffsetFraction.coerceIn(0.18f, 0.82f)
            p[Keys.HANDLE_WIDTH] = config.handleWidthDp.coerceIn(2f, 8f)
            p[Keys.HANDLE_LENGTH] = config.handleLengthDp.coerceIn(24f, 92f)
            p[Keys.HANDLE_OPACITY] = config.handleOpacity.coerceIn(0.10f, 1.0f)
            p[Keys.HANDLE_GAP] = config.handleEdgeGapDp.coerceIn(0f, 8f)
            p[Keys.HANDLE_STYLE] = config.handleStyle.name
            p[Keys.CAPSULE_STYLE] = config.capsuleStyle.name
            p[Keys.DEFAULT_UI_MODE] = config.defaultUiMode.name
            p[Keys.DEFAULT_TRIGGER] = config.defaultTrigger.name
            p[Keys.WIDTH_SCALE] = config.notchWidthScale.coerceIn(0.78f, 1.50f)
            p[Keys.HEIGHT_SCALE] = config.notchHeightScale.coerceIn(0.78f, 1.40f)
            p[Keys.NOTCH_RADIUS] = config.notchRadiusDp.coerceIn(6f, 42f)
            p[Keys.FILLET_SWEEP] = config.filletSweepDp.coerceIn(14f, 62f)
            p[Keys.CAPSULE_OPACITY] = config.capsuleOpacity.coerceIn(0.55f, 1.0f)
            p[Keys.EDGE_GLOW] = config.edgeGlowEnabled
            p[Keys.ACCENT_PRESET] = config.accentPreset.name
            p[Keys.SEMANTIC_MODE_COLORS] = config.semanticModeColors
            p[Keys.SHOW_FLOATING_LABEL] = config.showFloatingLabel
            p[Keys.SHOW_SLIDER_PERCENT] = config.showSliderPercent
            p[Keys.AUTO_DISMISS_SEC] = config.autoDismissSeconds.coerceIn(0, 15)
            p[Keys.OPEN_TRIGGER_MODE] = config.openTriggerMode.name
            p[Keys.CONFIRM_MODE] = config.confirmMode.name
            p[Keys.HOLD_DURATION_MS] = config.holdDurationMs.coerceIn(300, 900)
            p[Keys.NOTCH_THEME] = config.notchTheme.name
            p[Keys.APP_THEME] = config.appTheme.name
            p[Keys.HAPTIC_STRENGTH] = config.hapticStrength.name
            p[Keys.DOUBLE_TAP_LOCK] = config.doubleTapLockEnabled
            p[Keys.SELECTED_APPS] = config.selectedApps.distinct().take(MAX_PINNED_APPS).joinToString(APPS_DELIMITER)
            p[Keys.CAPSULES_JSON] = CapsuleCodec.encode(config.capsules)
        }
    }

    suspend fun setServiceEnabled(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.SERVICE_ENABLED] = enabled } }
    suspend fun setEdgeSide(side: EdgeSide) { context.nudgeDataStore.edit { it[Keys.EDGE_SIDE] = side.name } }
    suspend fun setYOffsetFraction(value: Float) { context.nudgeDataStore.edit { it[Keys.Y_OFFSET] = value.coerceIn(0.18f, 0.82f) } }
    suspend fun setHandleWidthDp(value: Float) { context.nudgeDataStore.edit { it[Keys.HANDLE_WIDTH] = value.coerceIn(2f, 8f) } }
    suspend fun setHandleLengthDp(value: Float) { context.nudgeDataStore.edit { it[Keys.HANDLE_LENGTH] = value.coerceIn(24f, 92f) } }
    suspend fun setHandleOpacity(value: Float) { context.nudgeDataStore.edit { it[Keys.HANDLE_OPACITY] = value.coerceIn(0.10f, 1.0f) } }
    suspend fun setHandleEdgeGapDp(value: Float) { context.nudgeDataStore.edit { it[Keys.HANDLE_GAP] = value.coerceIn(0f, 8f) } }
    suspend fun setHandleStyle(style: HandleStyle) { context.nudgeDataStore.edit { it[Keys.HANDLE_STYLE] = style.name } }
    suspend fun setCapsuleStyle(style: CapsuleStyle) { context.nudgeDataStore.edit { it[Keys.CAPSULE_STYLE] = style.name } }
    suspend fun setDefaultUiMode(mode: CapsuleUiMode) {
        context.nudgeDataStore.edit {
            it[Keys.DEFAULT_UI_MODE] = mode.name
            it[Keys.CAPSULE_STYLE] = if (mode == CapsuleUiMode.CIRCLE) CapsuleStyle.CIRCLE.name else CapsuleStyle.ROUNDED.name
        }
    }
    suspend fun setDefaultTrigger(trigger: CapsuleTrigger) { context.nudgeDataStore.edit { it[Keys.DEFAULT_TRIGGER] = trigger.name } }
    suspend fun setNotchWidthScale(value: Float) { context.nudgeDataStore.edit { it[Keys.WIDTH_SCALE] = value.coerceIn(0.78f, 1.50f) } }
    suspend fun setNotchHeightScale(value: Float) { context.nudgeDataStore.edit { it[Keys.HEIGHT_SCALE] = value.coerceIn(0.78f, 1.40f) } }
    suspend fun setNotchRadiusDp(value: Float) { context.nudgeDataStore.edit { it[Keys.NOTCH_RADIUS] = value.coerceIn(6f, 42f) } }
    suspend fun setFilletSweepDp(value: Float) { context.nudgeDataStore.edit { it[Keys.FILLET_SWEEP] = value.coerceIn(14f, 62f) } }
    suspend fun setCapsuleOpacity(value: Float) { context.nudgeDataStore.edit { it[Keys.CAPSULE_OPACITY] = value.coerceIn(0.55f, 1.0f) } }
    suspend fun setEdgeGlowEnabled(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.EDGE_GLOW] = enabled } }
    suspend fun setAccentPreset(preset: AccentPreset) { context.nudgeDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name } }
    suspend fun setSemanticModeColors(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.SEMANTIC_MODE_COLORS] = enabled } }
    suspend fun setShowFloatingLabel(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.SHOW_FLOATING_LABEL] = enabled } }
    suspend fun setShowSliderPercent(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.SHOW_SLIDER_PERCENT] = enabled } }
    suspend fun setAutoDismissSeconds(seconds: Int) { context.nudgeDataStore.edit { it[Keys.AUTO_DISMISS_SEC] = seconds.coerceIn(0, 15) } }
    suspend fun setOpenTriggerMode(mode: OpenTriggerMode) { context.nudgeDataStore.edit { it[Keys.OPEN_TRIGGER_MODE] = mode.name } }
    suspend fun setConfirmMode(mode: ConfirmMode) { context.nudgeDataStore.edit { it[Keys.CONFIRM_MODE] = mode.name } }
    suspend fun setHoldDurationMs(ms: Int) { context.nudgeDataStore.edit { it[Keys.HOLD_DURATION_MS] = ms.coerceIn(300, 900) } }
    suspend fun setNotchTheme(mode: NotchThemeMode) { context.nudgeDataStore.edit { it[Keys.NOTCH_THEME] = mode.name } }
    suspend fun setAppTheme(mode: AppThemeMode) { context.nudgeDataStore.edit { it[Keys.APP_THEME] = mode.name } }
    suspend fun setHapticStrength(strength: HapticStrength) { context.nudgeDataStore.edit { it[Keys.HAPTIC_STRENGTH] = strength.name } }
    suspend fun setDoubleTapLockEnabled(enabled: Boolean) { context.nudgeDataStore.edit { it[Keys.DOUBLE_TAP_LOCK] = enabled } }
    suspend fun setOnboardingSeen(seen: Boolean) { context.nudgeDataStore.edit { it[Keys.ONBOARDING_SEEN] = seen } }
    suspend fun setCapsules(items: List<CapsuleItem>) {
        context.nudgeDataStore.edit {
            it[Keys.CAPSULES_JSON] = CapsuleCodec.encode(items)
        }
    }

    suspend fun resetGeometry() {
        context.nudgeDataStore.edit {
            it[Keys.CAPSULE_STYLE] = CapsuleStyle.ROUNDED.name
            it[Keys.DEFAULT_UI_MODE] = CapsuleUiMode.CAPSULE.name
            it[Keys.DEFAULT_TRIGGER] = CapsuleTrigger.PRESS.name
            it[Keys.WIDTH_SCALE] = 1.0f
            it[Keys.HEIGHT_SCALE] = 1.0f
            it[Keys.NOTCH_RADIUS] = 28f
            it[Keys.FILLET_SWEEP] = 44f
            it[Keys.CAPSULE_OPACITY] = 1.0f
            it[Keys.EDGE_GLOW] = false
            it[Keys.ACCENT_PRESET] = AccentPreset.PURE.name
            it[Keys.Y_OFFSET] = 0.50f
            it[Keys.HANDLE_WIDTH] = 3.5f
            it[Keys.HANDLE_LENGTH] = 54f
            it[Keys.HANDLE_OPACITY] = 0.85f
            it[Keys.HANDLE_GAP] = 2.0f
            it[Keys.HANDLE_STYLE] = HandleStyle.SOLID.name
        }
    }

    suspend fun setSelectedApps(packages: List<String>) {
        val cleaned = packages.distinct().take(MAX_PINNED_APPS).joinToString(APPS_DELIMITER)
        context.nudgeDataStore.edit { it[Keys.SELECTED_APPS] = cleaned }
    }

    private inline fun <reified T : Enum<T>> safeEnum(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    companion object {
        const val MAX_PINNED_APPS = 5
        private const val APPS_DELIMITER = "|"
    }
}
