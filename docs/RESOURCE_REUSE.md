# Resource reuse report

## Mobile processing foundation

- **Feature:** private, on-device timestamped transcription.
- **Investigated:** the maintained `ggml-org/whisper.cpp` repository and its Android sample.
- **Selected:** whisper.cpp v1.9.6, pinned as a CMake FetchContent tag; Android MediaExtractor/MediaCodec for audio decoding; WorkManager for persistent jobs; Room/SQLite for durable projects and transcript rows; Media3 ExoPlayer for preview.
- **Why:** these are established Android-native components; whisper.cpp includes a maintained Android JNI example and supports CPU inference without a GPU. Media extraction avoids a bundled FFmpeg binary and its ABI/licensing burden.
- **Licensing:** whisper.cpp is MIT; AndroidX components are Apache-2.0. The Whisper tiny model is downloaded from the upstream whisper.cpp model endpoint and is not redistributed in this repository. See [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).
- **Alternatives considered:** remote FastAPI/Windows processing and cloud AI were removed at the user's direction; FFmpeg/ffmpeg-kit was not selected because device MediaCodec covers the supported local flow without a separate media binary.
- **Expected benefit:** no video upload, no server costs, private transcript data, and one cached local transcription reused for highlight re-analysis.
- **Modifications:** Highlight wraps the native inference API, decodes/resamples audio locally, persists progress and timestamps, and ranks transcript windows locally.

## UI and exports

- **Feature:** playback and shareable timestamp/transcript files.
- **Selected:** Android Media3 for playback and Android's Storage Access Framework for user-chosen exports. TXT, SRT, CSV, and JSON output use small project-owned formatters.
- **Reason:** this avoids custom file-system permissions and a heavy export dependency. Export formats are unit tested.

