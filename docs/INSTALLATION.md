# Installation

## Build from source

1. Install Android Studio and its JDK 17, Android SDK Platform 36, Android NDK `27.2.12479018`, and CMake `3.22.1` components.
2. Open the repository in Android Studio and wait for Gradle sync. The first native build downloads the pinned whisper.cpp source, so allow build-time network access.
3. Build the debug APK from **Build > Build APK(s)**, or run `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` from the repository root in PowerShell.
4. Install `android/build/outputs/apk/debug/app-debug.apk` on an Android 8.0+ phone. The first install may require enabling installation from the app you use to open the APK.

GitHub Actions runs unit tests, lint, and a debug APK build on pushes and pull requests. Download the `highlight-debug-apk` artifact from a successful run.

## First launch

Import a local video with the system file picker. Download the tiny Whisper model in Settings over Wi-Fi if preferred (about 75 MB). The model stays in app-private storage. After it is present, transcription works without network access. A foreground notification indicates long-running processing. Long videos can use substantial CPU, memory, battery, and storage; keep the device cool and connected to power.

## YouTube links

YouTube links open on the device but are not downloaded by Highlight. Import a local file through the picker only when you have a permitted copy. The app does not defeat DRM, authentication, or platform restrictions.

