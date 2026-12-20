package com.edxelite.aivoicemotionstudio

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile

data class BatchAudioPart(
    val uri: Uri?,
    val file: File?,
    val name: String
)

object WavMerger {
    private const val HEADER_SIZE = 44L
    private const val SILENCE_BETWEEN_SEGMENTS_MS = 250L
    private const val FRAMES_PER_CHUNK = 8192

    private data class WavInfo(
        val dataOffset: Long,
        val dataSize: Long,
        val audioFormat: Int,
        val channels: Int,
        val sampleRate: Long,
        val blockAlign: Int,
        val bitsPerSample: Int
    )

    fun merge(context: Context, parts: List<BatchAudioPart>, output: File) {
        require(parts.size >= 2) { "Merge ke liye kam se kam 2 audio files chahiye." }
        val sources: List<() -> InputStream> = parts.map { part ->
            {
                when {
                    part.file != null -> FileInputStream(part.file)
                    part.uri != null -> context.contentResolver.openInputStream(part.uri)
                        ?: throw IllegalStateException("${part.name} open nahi ho payi.")
                    else -> throw IllegalStateException("${part.name} ka saved path nahi mila.")
                }
            }
        }
        mergeStreams(sources, parts.map { it.name }, output)
    }

    /**
     * File/stream-only merge entry point so WAV conversion can be regression-tested
     * on the JVM without constructing Android Context or ContentResolver objects.
     */
    internal fun mergeStreams(
        sources: List<() -> InputStream>,
        names: List<String>,
        output: File
    ) {
        require(sources.size >= 2) { "Merge ke liye kam se kam 2 audio files chahiye." }
        require(names.size == sources.size) { "Audio segment names ka count match nahi karta." }
        val infos = sources.mapIndexed { index, open -> inspect(open, names[index]) }
        val targetSampleRate = infos.first().sampleRate
        require(targetSampleRate in 8000L..192000L) { "Audio ka sample rate supported nahi hai." }
        infos.forEachIndexed { index, info ->
            require(info.audioFormat == 1 && info.bitsPerSample == 16 &&
                info.channels in 1..2 &&
                info.blockAlign == info.channels * 2 &&
                info.sampleRate in 8000L..192000L
            ) {
                "Audio segment ${index + 1} ka WAV PCM 16-bit format supported nahi hai."
            }
            require(info.dataSize % info.blockAlign == 0L) {
                "Audio segment ${index + 1} ka WAV data incomplete hai."
            }
        }

        output.parentFile?.mkdirs()
        RandomAccessFile(output, "rw").use { target ->
            target.setLength(0L)
            target.write(ByteArray(HEADER_SIZE.toInt()))
            var totalDataSize = 0L
            val rawSilenceBytes = targetSampleRate * 2L * SILENCE_BETWEEN_SEGMENTS_MS / 1000L
            val silenceBytes = rawSilenceBytes - (rawSilenceBytes % 2L)
            infos.forEachIndexed { index, info ->
                val convertedBytes = convertToMono(
                    sources[index], info, targetSampleRate, target
                )
                totalDataSize += convertedBytes
                if (index < infos.lastIndex) {
                    writeSilence(target, silenceBytes)
                    totalDataSize += silenceBytes
                }
                require(totalDataSize <= 0xFFFFFFFFL - HEADER_SIZE) {
                    "Merged story file bahut badi hai."
                }
            }
            target.seek(0L)
            target.write(createHeader(targetSampleRate, totalDataSize))
            target.fd.sync()
        }
        require(output.exists() && output.length() >= HEADER_SIZE) {
            "Merged story file verify nahi ho payi."
        }
    }

    private fun convertToMono(
        open: () -> InputStream,
        info: WavInfo,
        targetSampleRate: Long,
        target: RandomAccessFile
    ): Long {
        val input = DataInputStream(BufferedInputStream(open()))
        input.use { stream ->
            skipFully(stream, info.dataOffset)
            val frameCount = info.dataSize / info.blockAlign
            val framesPerChunk = maxOf(1, FRAMES_PER_CHUNK / info.blockAlign)
            val bytes = ByteArray(framesPerChunk * info.blockAlign)
            val writer = PcmWriter(target)
            val ratio = info.sampleRate.toDouble() / targetSampleRate.toDouble()
            var frameIndex = 0L
            var previousSample = 0
            var nextOutputPosition = 0.0

            while (frameIndex < frameCount) {
                val frames = minOf(framesPerChunk.toLong(), frameCount - frameIndex).toInt()
                val byteCount = frames * info.blockAlign
                stream.readFully(bytes, 0, byteCount)
                for (frame in 0 until frames) {
                    val offset = frame * info.blockAlign
                    val left = signed16(bytes, offset)
                    val mono = if (info.channels == 2) {
                        (left + signed16(bytes, offset + 2)) / 2
                    } else {
                        left
                    }
                    if (frameIndex == 0L) {
                        writer.write(mono)
                        nextOutputPosition = ratio
                    } else {
                        while (nextOutputPosition <= frameIndex.toDouble()) {
                            val fraction = (nextOutputPosition - (frameIndex - 1).toDouble()).coerceIn(0.0, 1.0)
                            val interpolated = (previousSample + (mono - previousSample) * fraction).toInt()
                            writer.write(interpolated)
                            nextOutputPosition += ratio
                        }
                    }
                    previousSample = mono
                    frameIndex++
                }
            }
            writer.flush()
            return writer.bytesWritten
        }
    }

    private class PcmWriter(private val output: RandomAccessFile) {
        private val buffer = ByteArray(16 * 1024)
        private var used = 0
        var bytesWritten = 0L
            private set

        fun write(sample: Int) {
            val value = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer[used++] = value.toByte()
            buffer[used++] = (value shr 8).toByte()
            bytesWritten += 2
            if (used >= buffer.size - 2) flush()
        }

        fun flush() {
            if (used > 0) {
                output.write(buffer, 0, used)
                used = 0
            }
        }
    }

    private fun inspect(open: () -> InputStream, name: String): WavInfo {
        BufferedInputStream(open()).use { input ->
            val riff = readExact(input, 12)
            require(riff.copyOfRange(0, 4).decodeToString() == "RIFF" &&
                riff.copyOfRange(8, 12).decodeToString() == "WAVE") {
                "$name valid WAV file nahi hai."
            }
            var consumed = 12L
            var format: WavInfo? = null
            var dataOffset: Long? = null
            var dataSize: Long? = null
            while (format == null || dataOffset == null) {
                val chunk = readExact(input, 8)
                consumed += 8
                val chunkName = chunk.copyOfRange(0, 4).decodeToString()
                val chunkSize = uint32(chunk, 4)
                when (chunkName) {
                    "fmt " -> {
                        require(chunkSize >= 16L) { "$name ka WAV format header invalid hai." }
                        val fmt = readExact(input, 16)
                        consumed += 16
                        val parsedFormat = uint16(fmt, 0)
                        val channels = uint16(fmt, 2)
                        val sampleRate = uint32(fmt, 4)
                        val blockAlign = uint16(fmt, 12)
                        val bits = uint16(fmt, 14)
                        skipFully(input, chunkSize - 16L)
                        consumed += chunkSize - 16L
                        if (chunkSize % 2L == 1L) {
                            skipFully(input, 1L)
                            consumed++
                        }
                        format = WavInfo(0L, 0L, parsedFormat, channels, sampleRate, blockAlign, bits)
                    }
                    "data" -> {
                        dataOffset = consumed
                        dataSize = chunkSize
                        if (format == null) {
                            skipFully(input, chunkSize + (chunkSize % 2L))
                            consumed += chunkSize + (chunkSize % 2L)
                        }
                    }
                    else -> {
                        skipFully(input, chunkSize + (chunkSize % 2L))
                        consumed += chunkSize + (chunkSize % 2L)
                    }
                }
                require(consumed < 0xFFFFFFFFL) { "$name ka WAV header malformed hai." }
            }
            return format!!.copy(dataOffset = dataOffset!!, dataSize = dataSize!!)
        }
    }

    private fun createHeader(sampleRate: Long, dataSize: Long): ByteArray {
        val header = ByteArray(HEADER_SIZE.toInt())
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        put32(header, 4, 36L + dataSize)
        "WAVEfmt ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        put32(header, 16, 16L)
        put16(header, 20, 1)
        put16(header, 22, 1)
        put32(header, 24, sampleRate)
        put32(header, 28, sampleRate * 2L)
        put16(header, 32, 2)
        put16(header, 34, 16)
        "data".toByteArray(Charsets.US_ASCII).copyInto(header, 36)
        put32(header, 40, dataSize)
        return header
    }

    private fun writeSilence(target: RandomAccessFile, byteCount: Long) {
        val zeros = ByteArray(16 * 1024)
        var remaining = byteCount
        while (remaining > 0L) {
            val count = minOf(zeros.size.toLong(), remaining).toInt()
            target.write(zeros, 0, count)
            remaining -= count
        }
    }

    private fun readExact(input: InputStream, size: Int): ByteArray {
        val result = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(result, offset, size - offset)
            if (count < 0) throw IllegalStateException("WAV file ka header incomplete hai.")
            offset += count
        }
        return result
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) throw IllegalStateException("WAV file incomplete hai.")
                remaining--
            }
        }
    }

    private fun signed16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) or (bytes[offset + 1].toInt() shl 8)).toShort().toInt()

    private fun uint16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun uint32(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)

    private fun put16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = value.toByte()
        bytes[offset + 1] = (value ushr 8).toByte()
    }

    private fun put32(bytes: ByteArray, offset: Int, value: Long) {
        for (index in 0..3) bytes[offset + index] = (value ushr (index * 8)).toByte()
    }
}
