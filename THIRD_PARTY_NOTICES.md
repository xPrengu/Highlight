# Third-party notices

This application uses the following open-source components. Their source and license terms remain with their respective authors.

| Component | Version | License | Use |
|---|---:|---|---|
| whisper.cpp (`ggml-org/whisper.cpp`) | 1.9.6 | MIT | On-device CPU speech recognition, fetched at build time |
| AndroidX Compose, Core, Activity, Lifecycle | pinned in `android/build.gradle.kts` | Apache-2.0 | Android UI and lifecycle |
| AndroidX Room | 2.8.5 | Apache-2.0 | Local SQLite persistence |
| AndroidX WorkManager | 2.12.0 | Apache-2.0 | Durable foreground transcription jobs |
| AndroidX Media3 | 1.11.1 | Apache-2.0 | Local video preview |
| Gradle Wrapper | 8.14.2 | Apache-2.0 | Reproducible project builds |
| JUnit | 4.13.2 | EPL-1.0 | Unit tests only |

Whisper model weights are **not** included in the APK or repository. The app downloads the upstream `ggml-tiny.bin` model only after the user requests it, checks it against whisper.cpp's published SHA-1, and keeps it in app-private storage. OpenAI states Whisper's code and model weights are MIT licensed. See [OpenAI Whisper](https://github.com/openai/whisper) and whisper.cpp's `models/README.md` for the converted model list. Users remain responsible for complying with applicable media rights when using content.

## MIT License — whisper.cpp

Copyright (c) 2023-2026 The ggml authors

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

## MIT License — OpenAI Whisper model weights

Copyright (c) 2022 OpenAI

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

