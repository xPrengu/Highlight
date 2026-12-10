package com.highlight.app.processing

internal object WhisperNative {
    init { System.loadLibrary("highlight_whisper") }

    external fun nativeCreate(modelPath: String, threadCount: Int): Long
    external fun nativeTranscribe(contextHandle: Long, samples: FloatArray, language: String): String
    external fun nativeRelease(contextHandle: Long)
}

