package com.edxelite.aivoicemotionstudio

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WavMergerTest {
    @Test
    fun mergesMonoFilesInOrderAndInserts250MsSilence() {
        val first = wavFile(sampleRate = 1_000, channels = 1, samples = listOf(1_000, -1_000))
        val second = wavFile(sampleRate = 1_000, channels = 1, samples = listOf(2_000))
        val output = tempWav()

        merge(listOf(first, second), output)

        val parsed = readWav(output)
        assertEquals(1_000L, parsed.sampleRate)
        assertEquals(1, parsed.channels)
        assertEquals(253, parsed.samples.size)
        assertEquals(1_000, parsed.samples[0])
        assertEquals(-1_000, parsed.samples[1])
        assertEquals(0, parsed.samples[2])
        assertEquals(0, parsed.samples[251])
        assertEquals(2_000, parsed.samples[252])
    }

    @Test
    fun downmixesStereoAndResamplesToFirstSegmentsRate() {
        val first = wavFile(sampleRate = 1_000, channels = 1, samples = listOf(10))
        val second = wavFile(
            sampleRate = 2_000,
            channels = 2,
            samples = listOf(1_000, 3_000, 2_000, 4_000, 3_000, 5_000, 4_000, 6_000)
        )
        val output = tempWav()

        merge(listOf(first, second), output)

        val parsed = readWav(output)
        assertEquals(1_000L, parsed.sampleRate)
        assertEquals(1, parsed.channels)
        assertEquals(253, parsed.samples.size)
        assertEquals(10, parsed.samples[0])
        assertEquals(0, parsed.samples[1])
        assertEquals(2_000, parsed.samples[251])
        assertEquals(4_000, parsed.samples[252])
    }

    @Test
    fun rejectsMalformedWavInput() {
        val first = wavFile(sampleRate = 1_000, channels = 1, samples = listOf(10))
        val output = tempWav()

        assertThrows(IllegalArgumentException::class.java) {
            WavMerger.mergeStreams(
                listOf(
                    { FileInputStream(first) },
                    { "not a wav file".byteInputStream() }
                ),
                listOf("first.wav", "broken.wav"),
                output
            )
        }
    }

    @Test
    fun rejectsLessThanTwoSegments() {
        val only = wavFile(sampleRate = 1_000, channels = 1, samples = listOf(10))

        assertThrows(IllegalArgumentException::class.java) {
            WavMerger.mergeStreams(
                listOf({ FileInputStream(only) }),
                listOf("only.wav"),
                tempWav()
            )
        }
    }

    private fun merge(files: List<File>, output: File) {
        WavMerger.mergeStreams(
            files.map { file -> { FileInputStream(file) } },
            files.map { it.name },
            output
        )
    }

    private data class ParsedWav(
        val sampleRate: Long,
        val channels: Int,
        val samples: List<Int>
    )

    private fun readWav(file: File): ParsedWav {
        val bytes = file.readBytes()
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        val sampleRate = uint32(bytes, 24)
        val channels = uint16(bytes, 22)
        val dataSize = uint32(bytes, 40).toInt()
        assertEquals(dataSize, bytes.size - 44)
        val samples = (44 until bytes.size step 2).map { offset ->
            ((bytes[offset].toInt() and 0xFF) or (bytes[offset + 1].toInt() shl 8)).toShort().toInt()
        }
        return ParsedWav(sampleRate, channels, samples)
    }

    private fun wavFile(sampleRate: Int, channels: Int, samples: List<Int>): File {
        val data = ByteArrayOutputStream()
        samples.forEach { sample ->
            val value = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            data.write(value and 0xFF)
            data.write((value ushr 8) and 0xFF)
        }
        val pcm = data.toByteArray()
        val header = ByteArray(44)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        put32(header, 4, 36L + pcm.size)
        "WAVEfmt ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        put32(header, 16, 16)
        put16(header, 20, 1)
        put16(header, 22, channels)
        put32(header, 24, sampleRate.toLong())
        put32(header, 28, sampleRate.toLong() * channels * 2L)
        put16(header, 32, channels * 2)
        put16(header, 34, 16)
        "data".toByteArray(Charsets.US_ASCII).copyInto(header, 36)
        put32(header, 40, pcm.size.toLong())
        return File.createTempFile("wav-merger-input-", ".wav").apply {
            writeBytes(header + pcm)
            deleteOnExit()
        }
    }

    private fun tempWav(): File = File.createTempFile("wav-merger-output-", ".wav").apply {
        deleteOnExit()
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
        repeat(4) { index -> bytes[offset + index] = (value ushr (index * 8)).toByte() }
    }
}
