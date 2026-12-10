# Troubleshooting

- **Model download fails:** retry on an unrestricted connection and make sure at least 100 MB of app storage is free. Highlight removes a partial download when it fails.
- **No speech found:** verify that the selected video has an audio stream. Try a different video or language selection. Results depend on the phone's CPU and audio quality.
- **Video cannot play or decode:** Android codec support varies by device and format. Try a locally available MP4 with AAC audio.
- **Processing stops:** reopen the project to see the saved job state. Retry a failed job; the transcript is stored only after inference completes. Keep the app's notification permission enabled for clear background progress.
- **Build fails in CMake:** confirm NDK `27.2.12479018`, CMake `3.22.1`, and build-time network access. Gradle sync and CMake both need dependency access on a clean machine.
- **YouTube link:** Highlight opens links on the phone, but does not download or extract streams from YouTube.

Report a reproducible issue with the Android version, phone model, video container/audio codec, and job stage. Avoid attaching private videos or transcript text.

