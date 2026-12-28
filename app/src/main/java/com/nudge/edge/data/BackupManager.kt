package com.nudge.edge.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure local JSON serializer/deserializer for Nudge Edge settings backup & restore
 * via Android Storage Access Framework (no INTERNET permission required).
 */
object BackupManager {

    private const val FORMAT_VERSION = 1

    fun exportToJson(config: EdgeConfig): String {
        val root = JSONObject().apply {
            put("app", "BLEND")
            put("formatVersion", FORMAT_VERSION)
            put("edgeSide", config.edgeSide.name)
            put("yOffsetFraction", config.yOffsetFraction.toDouble())
            put("handleWidthDp", config.handleWidthDp.toDouble())
            put("handleLengthDp", config.handleLengthDp.toDouble())
            put("handleOpacity", config.handleOpacity.toDouble())
            put("handleEdgeGapDp", config.handleEdgeGapDp.toDouble())
            put("handleStyle", config.handleStyle.name)
            put("capsuleStyle", config.capsuleStyle.name)
            put("defaultUiMode", config.defaultUiMode.name)
            put("defaultTrigger", config.defaultTrigger.name)
            put("notchWidthScale", config.notchWidthScale.toDouble())
            put("notchHeightScale", config.notchHeightScale.toDouble())
            put("notchRadiusDp", config.notchRadiusDp.toDouble())
            put("filletSweepDp", config.filletSweepDp.toDouble())
            put("capsuleOpacity", config.capsuleOpacity.toDouble())
            put("edgeGlowEnabled", config.edgeGlowEnabled)
            put("accentPreset", config.accentPreset.name)
            put("semanticModeColors", config.semanticModeColors)
            put("showFloatingLabel", config.showFloatingLabel)
            put("showSliderPercent", config.showSliderPercent)
            put("autoDismissSeconds", config.autoDismissSeconds)
            put("openTriggerMode", config.openTriggerMode.name)
            put("confirmMode", config.confirmMode.name)
            put("holdDurationMs", config.holdDurationMs)
            put("notchTheme", config.notchTheme.name)
            put("appTheme", config.appTheme.name)
            put("hapticStrength", config.hapticStrength.name)
            put("doubleTapLockEnabled", config.doubleTapLockEnabled)
            put("selectedApps", JSONArray(config.selectedApps))
            put("capsules", JSONArray(CapsuleCodec.encode(config.capsules)))
        }
        return root.toString(2)
    }

    fun importFromJson(json: String, current: EdgeConfig): Result<EdgeConfig> = runCatching {
        val o = JSONObject(json)
        val appsArray = o.optJSONArray("selectedApps")
        val apps = if (appsArray != null) {
            (0 until appsArray.length()).mapNotNull { idx ->
                appsArray.optString(idx).takeIf { it.isNotBlank() }
            }.distinct().take(PreferencesRepository.MAX_PINNED_APPS)
        } else current.selectedApps

        val capsulesArray = o.optJSONArray("capsules")
        val capsules = if (capsulesArray != null) {
            CapsuleCodec.decode(capsulesArray.toString())
        } else current.capsules

        current.copy(
            edgeSide = safeEnum(o.optString("edgeSide"), current.edgeSide),
            yOffsetFraction = o.optDouble("yOffsetFraction", current.yOffsetFraction.toDouble()).toFloat(),
            handleWidthDp = o.optDouble("handleWidthDp", current.handleWidthDp.toDouble()).toFloat(),
            handleLengthDp = o.optDouble("handleLengthDp", current.handleLengthDp.toDouble()).toFloat(),
            handleOpacity = o.optDouble("handleOpacity", current.handleOpacity.toDouble()).toFloat(),
            handleEdgeGapDp = o.optDouble("handleEdgeGapDp", current.handleEdgeGapDp.toDouble()).toFloat(),
            handleStyle = safeEnum(o.optString("handleStyle"), current.handleStyle),
            capsuleStyle = safeEnum(o.optString("capsuleStyle"), current.capsuleStyle),
            defaultUiMode = safeEnum(o.optString("defaultUiMode"), current.defaultUiMode),
            defaultTrigger = safeEnum(o.optString("defaultTrigger"), current.defaultTrigger),
            notchWidthScale = o.optDouble("notchWidthScale", current.notchWidthScale.toDouble()).toFloat(),
            notchHeightScale = o.optDouble("notchHeightScale", current.notchHeightScale.toDouble()).toFloat(),
            notchRadiusDp = o.optDouble("notchRadiusDp", current.notchRadiusDp.toDouble()).toFloat(),
            filletSweepDp = o.optDouble("filletSweepDp", current.filletSweepDp.toDouble()).toFloat(),
            capsuleOpacity = o.optDouble("capsuleOpacity", current.capsuleOpacity.toDouble()).toFloat(),
            edgeGlowEnabled = o.optBoolean("edgeGlowEnabled", current.edgeGlowEnabled),
            accentPreset = safeEnum(o.optString("accentPreset"), current.accentPreset),
            semanticModeColors = o.optBoolean("semanticModeColors", current.semanticModeColors),
            showFloatingLabel = o.optBoolean("showFloatingLabel", current.showFloatingLabel),
            showSliderPercent = o.optBoolean("showSliderPercent", current.showSliderPercent),
            autoDismissSeconds = o.optInt("autoDismissSeconds", current.autoDismissSeconds),
            openTriggerMode = safeEnum(o.optString("openTriggerMode"), current.openTriggerMode),
            confirmMode = safeEnum(o.optString("confirmMode"), current.confirmMode),
            holdDurationMs = o.optInt("holdDurationMs", current.holdDurationMs),
            notchTheme = safeEnum(o.optString("notchTheme"), current.notchTheme),
            appTheme = safeEnum(o.optString("appTheme"), current.appTheme),
            hapticStrength = safeEnum(o.optString("hapticStrength"), current.hapticStrength),
            doubleTapLockEnabled = o.optBoolean("doubleTapLockEnabled", current.doubleTapLockEnabled),
            selectedApps = apps,
            capsules = capsules
        )
    }

    private inline fun <reified T : Enum<T>> safeEnum(raw: String, fallback: T): T =
        if (raw.isBlank()) fallback else runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
