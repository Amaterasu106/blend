<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/blend-logo-dark.png" />
    <source media="(prefers-color-scheme: light)" srcset="assets/blend-logo.png" />
    <img src="assets/blend-logo.png" width="160" alt="BLEND Logo" />
  </picture>
</p>

# BLEND

Zero-bloat, pure OLED (`#000000` / `#FFFFFF`) Android edge-overlay switcher and quick-control launcher written in **Kotlin + Jetpack Compose** (minSdk 26, targetSdk 35).

## Screenshots

| Sound Mode Wheel | App Drawer Wheel | AI Stage (`ASK` & `SCREEN`) |
| :---: | :---: | :---: |
| <img src="screenshots/sound-mode.png" width="240" alt="Sound Mode Wheel" /> | <img src="screenshots/app-drawer.png" width="240" alt="App Drawer Wheel" /> | <img src="screenshots/ai-stage.png" width="240" alt="AI Stage" /> |

## Features
- **Edge-Blended Notch & Circle Dial UI**: Organic S-curve edge capsule and Hakuspace-inspired segmented Circle Dial overlay.
- **Customizable Per-Capsule Workflows**: Start with zero default capsules and create unlimited capsules with selectable **UI Appearance** (`Blend Capsule` or `Circle Dial`), **Features Shown** (`Mode`, `Apps`, `VOL/BRI`, `Actions`, and `AI` in `BLEND AI`), and **Toggle Gesture** (`Press`, `Press & Hold`, or `Both`).
- **System Controls**:
  - **Sound Mode Wheel**: Normal, Vibrate, and Silent (`AudioManager` + DND policy permission support).
  - **Pinned Apps Drawer**: Launch up to 5 user-selected apps with drag-to-reorder.
  - **VOL / BRI & Quick Actions**: Dual rounded volume/brightness sliders, flashlight, auto-rotate, screenshot, and double-tap screen lock (`AccessibilityService`).
- **Two Flavors**:
  - `offline` (`com.blend.app`): Zero `INTERNET` permission, zero ads, zero telemetry.
  - `ai` (`com.blend.app.ai`): Bring-Your-Own-Key floating AI bubble and Ask Screen overlay.
- **OLED Companion App**: Pure black/white adaptive light & dark themes, live screen placement map, backup/restore JSON, and Creator Studio (`@amaterasu_106`).

## Downloads (v1.5.0)
Signed release APKs are included in [`releases/v1.5.0/`](releases/v1.5.0):
- [BLEND-v1.5.0-offline-release.apk](releases/v1.5.0/BLEND-v1.5.0-offline-release.apk) (`com.blend.app` — zero `INTERNET` permission)
- [BLEND-v1.5.0-ai-release.apk](releases/v1.5.0/BLEND-v1.5.0-ai-release.apk) (`com.blend.app.ai` — BYO-Key AI + Screen Ask)

## Build
```bash
# Offline release APK
gradle assembleOfflineRelease

# AI release APK
gradle assembleAiRelease
```

For release signing without committing secrets, configure `BLEND_STORE_PASS`, `BLEND_KEY_ALIAS`, and `BLEND_KEY_PASS` environment variables (or `keystore/signing.properties`, ignored by git) alongside `keystore/blend-release.jks`.
