package com.highlight.app.processing

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object PcmAudioPreparer {
    private const val OUTPUT_RATE = 16_000
    private const val TIMEOUT_US = 10_000L

    suspend fun extractToFloatFile(
        context: Context,
        uri: Uri,
        destination: File,
        durationMs: Long,
        onProgress: suspend (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        destination.parentFile?.mkdirs()
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var sink: FloatFileSink? = null
        try {
            extractor.setDataSource(context, uri, null)
            val audioTrack = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("This video has no audio stream to transcribe.")
            val inputFormat = extractor.getTrackFormat(audioTrack)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: error("The audio format is unknown.")
            val inputRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            require(inputRate > 0) { "The video's audio sample rate is invalid." }
            extractor.selectTrack(audioTrack)
            decoder = MediaCodec.createDecoderByType(mime).also {
                it.configure(inputFormat, null, null, 0)
                it.start()
            }
            sink = FloatFileSink(destination, inputRate)
            var inputEnded = false
            var outputEnded = false
            var outputFormat = inputFormat
            var lastProgress = -1
            val info = MediaCodec.BufferInfo()
            while (!outputEnded) {
                currentCoroutineContext().ensureActive()
                if (!inputEnded) {
                    val inputIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex) ?: error("Decoder returned no input buffer.")
                        inputBuffer.clear()
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEnded = true
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime.coerceAtLeast(0), 0)
                            extractor.advance()
                        }
                    }
                }
                when (val outputIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = decoder.outputFormat
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    else -> if (outputIndex >= 0) {
                        if (info.size > 0) {
                            val outputBuffer = decoder.getOutputBuffer(outputIndex) ?: error("Decoder returned no output buffer.")
                            outputBuffer.position(info.offset)
                            outputBuffer.limit(info.offset + info.size)
                            sink.consume(outputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN), outputFormat)
                            if (durationMs > 0) {
                                val progress = ((info.presentationTimeUs / 1_000f / durationMs).coerceIn(0f, 1f) * 100).toInt()
                                if (progress != lastProgress) {
                                    onProgress(progress / 100f)
                                    lastProgress = progress
                                }
                            }
                        }
                        outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        decoder.releaseOutputBuffer(outputIndex, false)
                    }
                }
            }
            sink.finish()
            check(destination.length() >= 4) { "Android could not decode audio from this video." }
            onProgress(1f)
        } catch (error: Throwable) {
            destination.delete()
            throw error
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            extractor.release()
            sink?.close()
        }
    }

    private class FloatFileSink(file: File, inputRate: Int) {
        private val stream = FileOutputStream(file)
        private val buffer = ByteBuffer.allocate(64 * 1024).order(ByteOrder.LITTLE_ENDIAN)
        private val resampler = LinearResampler(inputRate) { write(it) }

        fun consume(bytes: ByteBuffer, format: MediaFormat) {
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else AudioFormat.ENCODING_PCM_16BIT
            when (encoding) {
                AudioFormat.ENCODING_PCM_16BIT -> {
                    val samples = bytes.remaining() / 2
                    var channel = 0
                    var sum = 0f
                    repeat(samples) {
                        sum += bytes.short / 32768f
                        channel++
                        if (channel == channels) {
                            resampler.accept(sum / channels)
                            sum = 0f
                            channel = 0
                        }
                    }
                }
                AudioFormat.ENCODING_PCM_FLOAT -> {
                    val samples = bytes.remaining() / 4
                    var channel = 0
                    var sum = 0f
                    repeat(samples) {
                        sum += bytes.float
                        channel++
                        if (channel == channels) {
                            resampler.accept((sum / channels).coerceIn(-1f, 1f))
                            sum = 0f
                            channel = 0
                        }
                    }
                }
                else -> error("This Android audio decoder returned an unsupported PCM format.")
            }
        }

        private fun write(sample: Float) {
            if (buffer.remaining() < 4) flush()
            buffer.putFloat(sample)
        }

        fun finish() { flush(); stream.fd.sync() }
        fun close() { runCatching { flush() }; stream.close() }

        private fun flush() {
            buffer.flip()
            while (buffer.hasRemaining()) stream.channel.write(buffer)
            buffer.clear()
        }
    }

    private class LinearResampler(inputRate: Int, private val output: (Float) -> Unit) {
        private val step = inputRate.toDouble() / OUTPUT_RATE
        private var inputIndex = -1L
        private var nextOutputIndex = 0.0
        private var previous = 0f

        fun accept(sample: Float) {
            if (inputIndex < 0) {
                inputIndex = 0
                previous = sample
                output(sample.coerceIn(-1f, 1f))
                nextOutputIndex = step
                return
            }
            inputIndex++
            val leftIndex = inputIndex - 1
            while (nextOutputIndex <= inputIndex) {
                val fraction = (nextOutputIndex - leftIndex).toFloat().coerceIn(0f, 1f)
                output((previous + (sample - previous) * fraction).coerceIn(-1f, 1f))
                nextOutputIndex += step
            }
            previous = sample
        }
    }
}

