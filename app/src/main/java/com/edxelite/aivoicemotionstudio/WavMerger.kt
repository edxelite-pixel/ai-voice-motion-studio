package com.edxelite.aivoicemotionstudio

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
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
    private const val COPY_BUFFER_SIZE = 32 * 1024

    private data class WavInfo(
        val dataOffset: Long,
        val dataSize: Long,
        val audioFormat: Int,
        val channels: Int,
        val sampleRate: Long,
        val byteRate: Long,
        val blockAlign: Int,
        val bitsPerSample: Int
    )

    fun merge(context: Context, parts: List<BatchAudioPart>, output: File) {
        require(parts.size >= 2) { "Merge ke liye kam se kam 2 audio files chahiye." }
        val sources = parts.map { part ->
            {
                when {
                    part.file != null -> FileInputStream(part.file)
                    part.uri != null -> context.contentResolver.openInputStream(part.uri)
                        ?: throw IllegalStateException("${part.name} open nahi ho payi.")
                    else -> throw IllegalStateException("${part.name} ka saved path nahi mila.")
                }
            }
        }
        val infos = sources.mapIndexed { index, open ->
            inspect(open, parts[index].name)
        }
        val first = infos.first()
        require(first.audioFormat == 1 && first.bitsPerSample == 16) {
            "Selected voice provider ka WAV PCM 16-bit format mein nahi hai; merge nahi ho sakta."
        }
        infos.forEachIndexed { index, info ->
            require(
                info.audioFormat == first.audioFormat &&
                    info.channels == first.channels &&
                    info.sampleRate == first.sampleRate &&
                    info.bitsPerSample == first.bitsPerSample &&
                    info.blockAlign == first.blockAlign
            ) {
                "Audio segment ${index + 1} ka sample format baaki files se alag hai. Isliye safe merge nahi ho paya."
            }
            require(info.dataSize % info.blockAlign == 0L) {
                "Audio segment ${index + 1} ka WAV data incomplete hai."
            }
        }

        val silenceBytes = (first.sampleRate * first.blockAlign * SILENCE_BETWEEN_SEGMENTS_MS / 1000L)
            .let { it - (it % first.blockAlign) }
        val totalDataSize = infos.sumOf { it.dataSize } + silenceBytes * (infos.size - 1)
        require(totalDataSize <= 0xFFFFFFFFL - HEADER_SIZE) { "Merged story file bahut badi hai." }
        output.parentFile?.mkdirs()
        RandomAccessFile(output, "rw").use { target ->
            target.setLength(0L)
            target.write(ByteArray(HEADER_SIZE.toInt()))
            val buffer = ByteArray(COPY_BUFFER_SIZE)
            infos.forEachIndexed { index, info ->
                sources[index]().use { raw ->
                    BufferedInputStream(raw).use { input ->
                        skipFully(input, info.dataOffset)
                        var remaining = info.dataSize
                        while (remaining > 0L) {
                            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                            if (read < 0) throw IllegalStateException("Audio segment ${index + 1} beech mein truncate ho gayi.")
                            target.write(buffer, 0, read)
                            remaining -= read
                        }
                    }
                }
                if (index < infos.lastIndex) writeSilence(target, silenceBytes, buffer)
            }
            target.seek(0L)
            target.write(createHeader(first, totalDataSize))
            target.fd.sync()
        }
        require(output.exists() && output.length() == HEADER_SIZE + totalDataSize) {
            "Merged story file verify nahi ho payi."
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
                        val audioFormat = uint16(fmt, 0)
                        val channels = uint16(fmt, 2)
                        val sampleRate = uint32(fmt, 4)
                        val byteRate = uint32(fmt, 8)
                        val blockAlign = uint16(fmt, 12)
                        val bits = uint16(fmt, 14)
                        skipFully(input, chunkSize - 16L)
                        consumed += chunkSize - 16L
                        if (chunkSize % 2L == 1L) {
                            skipFully(input, 1L)
                            consumed++
                        }
                        format = WavInfo(0L, 0L, audioFormat, channels, sampleRate, byteRate, blockAlign, bits)
                    }
                    "data" -> {
                        dataOffset = consumed
                        dataSize = chunkSize
                        skipFully(input, chunkSize)
                        consumed += chunkSize
                        if (chunkSize % 2L == 1L) {
                            skipFully(input, 1L)
                            consumed++
                        }
                    }
                    else -> {
                        skipFully(input, chunkSize + (chunkSize % 2L))
                        consumed += chunkSize + (chunkSize % 2L)
                    }
                }
                require(consumed < 0xFFFFFFFFL) { "$name ka WAV header malformed hai." }
            }
            val parsed = format!!
            require(parsed.channels in 1..2 && parsed.sampleRate > 0L &&
                parsed.blockAlign == parsed.channels * parsed.bitsPerSample / 8) {
                "$name ka audio format supported nahi hai."
            }
            return parsed.copy(dataOffset = dataOffset!!, dataSize = dataSize!!)
        }
    }

    private fun createHeader(info: WavInfo, dataSize: Long): ByteArray {
        val header = ByteArray(HEADER_SIZE.toInt())
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        put32(header, 4, 36L + dataSize)
        "WAVEfmt ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        put32(header, 16, 16L)
        put16(header, 20, 1)
        put16(header, 22, info.channels)
        put32(header, 24, info.sampleRate)
        put32(header, 28, info.sampleRate * info.blockAlign)
        put16(header, 32, info.blockAlign)
        put16(header, 34, info.bitsPerSample)
        "data".toByteArray(Charsets.US_ASCII).copyInto(header, 36)
        put32(header, 40, dataSize)
        return header
    }

    private fun writeSilence(target: RandomAccessFile, byteCount: Long, buffer: ByteArray) {
        buffer.fill(0)
        var remaining = byteCount
        while (remaining > 0L) {
            val count = minOf(buffer.size.toLong(), remaining).toInt()
            target.write(buffer, 0, count)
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
