package com.highlight.app.processing

import com.highlight.app.domain.TimedText
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WhisperTranscriber {
    suspend fun transcribe(
        model: File,
        audioFile: File,
        language: String = "auto",
        onProgress: suspend (Float) -> Unit
    ): List<TimedText> = withContext(Dispatchers.IO) {
        require(model.isFile && model.length() > 10L * 1024 * 1024) { "Download the Whisper tiny model first." }
        require(audioFile.isFile && audioFile.length() >= 4) { "No audio samples were extracted from this video." }
        val samplesPerSecond = 16_000
        val chunkSamples = 30 * samplesPerSecond
        val overlapSamples = 2 * samplesPerSecond
        val totalSamples = audioFile.length() / 4
        val threads = Runtime.getRuntime().availableProcessors().minus(1).coerceIn(1, 4)
        val native = WhisperNative.nativeCreate(model.absolutePath, threads)
        check(native != 0L) { "Whisper could not open the local model." }
        val result = mutableListOf<TimedText>()
        try {
            RandomAccessFile(audioFile, "r").use { input ->
                var startSample = 0L
                while (startSample < totalSamples) {
                    currentCoroutineContext().ensureActive()
                    val sampleCount = minOf(chunkSamples.toLong(), totalSamples - startSample).toInt()
                    val byteCount = sampleCount * 4
                    val bytes = ByteArray(byteCount)
                    input.seek(startSample * 4)
                    input.readFully(bytes)
                    val floats = FloatArray(sampleCount)
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(floats)
                    val chunkJson = WhisperNative.nativeTranscribe(native, floats, language)
                    val segments = JSONArray(chunkJson)
                    val offsetMs = startSample * 1_000 / samplesPerSecond
                    for (index in 0 until segments.length()) {
                        val row = segments.getJSONObject(index)
                        val localStart = row.optLong("startMs").coerceAtLeast(0)
                        val localEnd = row.optLong("endMs").coerceAtLeast(localStart + 1)
                        if (startSample > 0 && localStart < overlapSamples * 1_000L / samplesPerSecond) continue
                        val text = row.optString("text").trim()
                        if (text.isNotBlank()) result += TimedText(offsetMs + localStart, offsetMs + localEnd, text)
                    }
                    val endSample = startSample + sampleCount
                    onProgress(endSample.toFloat() / totalSamples.coerceAtLeast(1))
                    if (endSample >= totalSamples) break
                    startSample = endSample - overlapSamples
                }
            }
        } finally {
            WhisperNative.nativeRelease(native)
        }
        result.sortedBy { it.startMs }
    }
}

