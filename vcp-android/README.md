# VCP — Video Cutter Premium 0.5.8

This repository preserves the earlier native Android iterations and adds a clean Android project under `vcp-android/`.

## Build 0.5.8

The GitHub Actions workflow **Build VCP 0.5.8 Android APK** builds the Compose application and uploads a debug APK artifact.

1. Open the Actions tab.
2. Select **Build VCP 0.5.8 Android APK**.
3. Choose **Run workflow**.
4. Download `VCP-0.5.8-debug-APK` from the completed run.

The debug APK is unsigned for Play Store distribution.

## Current implementation status

- Native Kotlin + Jetpack Compose application shell.
- Arabic RTL and English LTR runtime layout direction switch.
- Six in-app color palettes.
- Video and image tool catalog based on the supplied reference screens.
- Android system document picker entry point.
- No advertising SDK, ad badges, trial banner, or paid lock UI in this project.

**Important:** this is the 0.5.8 UI and project foundation, not yet a completed media editor. The tool screens currently select media and provide the editor entry point; they do not claim to export edits. Each media operation still needs its native processing implementation and device tests. The earlier repository implementation and its documented FFmpeg codec limits are preserved separately.

## Technical baseline

- Package: `com.vcp.videocutter`
- Kotlin / Jetpack Compose / Material 3
- minSdk 24, targetSdk 35, compileSdk 36
- Java 17
- versionCode 58 / versionName 0.5.8
