# Highlight

**Find the moment. Make the clip.**

Highlight is an Android-first tool for finding moments in long videos. Import a video from your phone, transcribe it on-device, review locally ranked moments or create your own, then export timestamps and transcript text for editing in CapCut or another editor.

## Mobile-only processing

Video metadata, audio decoding, transcription, highlight ranking, project data, and exports stay on the Android device. There is no Windows processing host, companion server, upload queue, Tailscale connection, or cloud AI dependency. The app downloads the open Whisper `tiny` model once when you choose to enable transcription; after that, transcription runs offline on the phone. The download is about 75 MB and requires internet access and device storage.

The first implementation accepts local videos through Android's system file picker. It does not download or extract media from YouTube URLs. You can open a YouTube link in the YouTube app, then import a video file you are authorized to use. Highlight does not bypass platform access controls.

## Requirements

- Android 8.0 (API 26) or later, with a 64-bit ARM processor recommended.
- Android Studio with JDK 17 or later and Android SDK Platform 36.
- Android NDK 27.2.12479018 and CMake 3.22.1 (Android Studio can install these).
- Network access for the first-time Whisper model download and the first native dependency fetch during a build.

## Build

Open this repository in Android Studio and let Gradle sync. The first build fetches the pinned `whisper.cpp` v1.9.6 source through CMake FetchContent. Then select **Build > Build APK(s)**. Or use:

```powershell
./gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `android/build/outputs/apk/debug/app-debug.apk`. GitHub Actions builds and publishes it as a workflow artifact.

## Use

1. Install and open Highlight.
2. Choose a local video. Grant access using Android's file picker.
3. Download the tiny Whisper model from Settings (once, approximately 75 MB).
4. Start transcription. Processing continues as a visible Android background job; keep the device charged for long videos.
5. Browse ranked suggestions, search and tap transcript segments to seek, or select segments to create a manual highlight.
6. Copy timestamps or export TXT, SRT, CSV, or JSON files through Android's save dialog.
7. Use the original video and exported timestamps in your editor. Highlight does not render or edit video.

## Privacy and limits

The model download is the only network service used by the app. Video and transcript content are not sent to a server. The local ranker reports transcript signals, not a prediction of virality. On-device Whisper performance, temperature, battery use, and available memory vary by phone; no processing-time guarantee is made. Supported video decoders depend on Android's MediaCodec support. Model and source licenses are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/INSTALLATION.md](docs/INSTALLATION.md), [docs/RESOURCE_REUSE.md](docs/RESOURCE_REUSE.md), and [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md).

