# VCP — Video Cutter Premium (Android Native) 0.2.0

VCP is now an Android-native application project. It does not open a Jotform portal or depend on a hosted web page. The Android UI is written in Java with AppCompat, and media commands run through the FFmpegKit-maintained native FFmpeg library.

## Current native MVP

The current build exposes operations that can work without a video encoder by copying existing encoded streams:

- Trim a video (`-c copy`).
- Split a video into two files (`-c copy`).
- Merge multiple compatible clips using the FFmpeg concat demuxer (`-c copy`). Inputs must have compatible streams/codecs/time bases; otherwise FFmpeg reports an error.
- Mute a video by removing its audio stream (`-an`, video stream copy).
- Extract an AAC audio stream to M4A (`-c:a copy`). This only succeeds when the source audio codec is compatible with the M4A container, normally AAC.

The app uses Android's Storage Access Framework to read files and MediaStore to save outputs under Movies/VCP or Music/VCP. The application does not upload media. FFmpegKit's native binaries are bundled in the APK, so these operations do not require a network connection after installation.

## Important codec / feature limits

This MVP intentionally uses the LGPL FFmpegKit `full` artifact and stream-copy operations. It does not bundle GPL-only encoders such as x264. Therefore compression/transcoding, crop/rotate/reverse/speed effects, watermark rendering, MP3 re-encoding, snapshots and GIF generation are not exposed as working tools in this build. Those features need a separately selected encoder strategy (Android Media3/MediaCodec, or a GPL-compliant FFmpeg build). Do not enable them in the UI until the relevant codecs are bundled and tested.

The FFmpegKit-maintained project's artifact matrix, version and license information should be reviewed before redistributing builds. The dependency is pinned to `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7` (LGPL-3.0). See https://github.com/ffmpegkit-maintained/ffmpeg and its license documents. This project does not include x264 or other GPL-only components.

## Build a debug APK in GitHub Actions

1. Create a GitHub repository and upload the contents of this folder.
2. Open the repository's **Actions** tab.
3. Run **Build VCP native Android APK**.
4. When the workflow completes, open the run and download the `VCP-native-debug-APK` artifact.
5. Extract the artifact ZIP and install `app-debug.apk` on an ARM64 Android device. Android may ask you to allow installation from that source.

The workflow produces a debug APK for testing. It is not a signed production release. A release APK needs a signing key that you create and keep private. Never share that key or its passwords in chat.

## Local build

Requirements: JDK 21, Android SDK Platform 36, Build Tools 36.0.0, Android Gradle Plugin 8.13.0, Gradle wrapper 8.14.3.

```bash
cd android
./gradlew assembleDebug
```

APK output: `android/app/build/outputs/apk/debug/app-debug.apk`.

## Package details

- App name: VCP — Video Cutter Premium
- Application ID: `com.vcp.videocutterpremium`
- Version: 0.2.0 (versionCode 2)
- Minimum Android: API 24 (Android 7.0)
- Target SDK: 35
- Native ABI packaged: arm64-v8a
- UI: Arabic RTL, charcoal background and gold accents

## Roadmap

1. Add Media3 Transformer / Android MediaCodec for H.264 video export and effects without GPL encoders.
2. Add real compression, crop, rotate, aspect ratio, speed, and overlay exports.
3. Add robust multi-clip timeline and audio mixing.
4. Add thumbnail preview, duration probing, progress reporting, cancellation, and background processing.
5. Run device tests on several Android versions and large-file scenarios.
6. Produce a signed release APK after the owner creates a signing key.
