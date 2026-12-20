package com.edxelite.aivoicemotionstudio

import java.io.BufferedInputStream
import java.io.InputStream

/**
 * Checks that a generated file is a complete, non-empty PCM16 RIFF/WAVE file
 * before it is published to shared storage or added to audio history.
 */
internal object WavFileValidator {
    fun isValidPcm16(input: InputStream): Boolean = runCatching {
        validate(BufferedInputStream(input))
    }.getOrDefault(false)

    private fun validate(input: InputStream): Boolean {
        input.use { stream ->
            val header = readExact(stream, 12)
            if (ascii(header, 0, 4) != "RIFF" || ascii(header, 8, 4) != "WAVE") return false

            var remaining = uint32(header, 4) - 4L
            if (remaining < 8L) return false
            var audioFormat = -1
            var channels = 0
            var sampleRate = 0L
            var blockAlign = 0
            var bitsPerSample = 0
            var dataSize: Long? = null

            while (remaining >= 8L && (audioFormat < 0 || dataSize == null)) {
                val chunk = readExact(stream, 8)
                remaining -= 8L
                val chunkName = ascii(chunk, 0, 4)
                val chunkSize = uint32(chunk, 4)
                val paddedSize = chunkSize + (chunkSize and 1L)
                if (paddedSize > remaining) return false

                if (chunkName == "fmt ") {
                    if (chunkSize < 16L) return false
                    val format = readExact(stream, 16)
                    audioFormat = uint16(format, 0)
                    channels = uint16(format, 2)
                    sampleRate = uint32(format, 4)
                    blockAlign = uint16(format, 12)
                    bitsPerSample = uint16(format, 14)
                    skipFully(stream, chunkSize - 16L + (chunkSize and 1L))
                } else {
                    if (chunkName == "data") dataSize = chunkSize
                    skipFully(stream, paddedSize)
                }
                remaining -= paddedSize
            }

            val size = dataSize ?: return false
            return audioFormat == 1 &&
                channels in 1..2 &&
                sampleRate in 8_000L..192_000L &&
                bitsPerSample == 16 &&
                blockAlign == channels * 2 &&
                size > 0L &&
                size % blockAlign == 0L
        }
    }

    private fun readExact(input: InputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count < 0) throw IllegalArgumentException("WAV header incomplete")
            offset += count
        }
        return bytes
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) throw IllegalArgumentException("WAV data incomplete")
                remaining--
            }
        }
    }

    private fun ascii(bytes: ByteArray, offset: Int, size: Int): String =
        String(bytes, offset, size, Charsets.US_ASCII)

    private fun uint16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun uint32(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
}
