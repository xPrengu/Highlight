package com.highlight.app.processing

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class WhisperModelManager(context: Context) {
    private val modelDirectory = File(context.applicationContext.filesDir, "models")
    val tinyModel: File get() = File(modelDirectory, "ggml-tiny.bin")
    val tinyModelReady: Boolean get() = tinyModel.isFile && tinyModel.length() > MIN_MODEL_BYTES

    suspend fun downloadTiny(onProgress: suspend (Float) -> Unit) = withContext(Dispatchers.IO) {
        if (tinyModelReady) return@withContext
        modelDirectory.mkdirs()
        val partial = File(modelDirectory, "ggml-tiny.bin.part")
        partial.delete()
        val connection = (URL(TINY_MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Highlight-Android/1.0")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "Model download returned HTTP ${connection.responseCode}." }
            val expected = connection.contentLengthLong
            connection.inputStream.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var received = 0L
                    var lastProgress = -1
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        if (expected > 0) {
                            val value = ((received * 100 / expected).toInt()).coerceIn(0, 100)
                            if (value != lastProgress) {
                                onProgress(value / 100f)
                                lastProgress = value
                            }
                        }
                    }
                }
            }
            check(partial.length() > MIN_MODEL_BYTES) { "The model download was incomplete. Check your connection and try again." }
            check(sha1(partial) == TINY_MODEL_SHA1) { "The downloaded model failed its integrity check. Please try again." }
            if (tinyModel.exists()) tinyModel.delete()
            check(partial.renameTo(tinyModel)) { "Could not save the model to app storage." }
            onProgress(1f)
        } catch (error: Throwable) {
            partial.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TINY_MODEL_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin"
        private const val TINY_MODEL_SHA1 = "bd577a113a864445d4c299885e0cb97d4ba92b5f"
        private const val MIN_MODEL_BYTES = 10L * 1024 * 1024
    }

    private fun sha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        FileInputStream(file).buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

