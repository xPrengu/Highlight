# Architecture

Highlight is a native Android application. The device is the only processing host and the source of truth for project data.

```text
Android system picker
        │ content URI (persisted permission)
        ▼
Media3 preview ── MediaExtractor/MediaCodec ── 16 kHz mono float audio
                                                   │
                                                   ▼
                                     whisper.cpp CPU inference (JNI)
                                                   │
                         Room: project + timestamped transcript segments
                                                   │
                 local transcript ranker ─────────┴── manual selection
                                                   │
                             TXT / SRT / CSV / JSON via Android save picker
```

## Runtime boundaries

- The picker grants access to a user-selected video; Highlight stores its content URI and metadata, not a second copy of the video.
- Audio is decoded on-device with Android `MediaExtractor` and `MediaCodec`, resampled to 16 kHz mono, and held temporarily in the app cache. Temporary PCM is deleted after transcription or when a job is cancelled.
- `whisper.cpp` v1.9.6 is fetched by CMake at build time and compiled for Android ABIs. Model weights are downloaded separately on demand; they are not bundled into the APK.
- WorkManager runs one unique, foreground transcription job at a time. Room stores durable status, transcript segments, and highlights. The app displays the current stage and progress and supports cancellation/retry.
- The ranker examines transcript windows only. It gives a relevance score from visible wording, hook, vocabulary variety, and duration signals. It does not predict virality or call an online AI service.
- Android's Storage Access Framework owns export destinations. Highlight requests no broad storage permission.

## Deliberate limits

The initial import flow handles local videos exposed by Android's picker or the share sheet. It does not download YouTube streams or bypass access controls. Users can open a YouTube URL in its official app and import a locally available file they are authorized to use. Codec support depends on the Android device. Speaker labels, word-level alignment, Gemini, and video rendering are outside this first mobile-only implementation.

