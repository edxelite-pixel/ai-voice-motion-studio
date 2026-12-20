package com.edxelite.aivoicemotionstudio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WavFileValidatorTest {
    @Test
    fun acceptsCompleteNonEmptyPcm16Wav() {
        assertTrue(WavFileValidator.isValidPcm16(wavFile().inputStream()))
    }

    @Test
    fun rejectsEmptyWavDataChunk() {
        assertFalse(WavFileValidator.isValidPcm16(wavFile(payload = byteArrayOf()).inputStream()))
    }

    @Test
    fun rejectsTruncatedWavPayload() {
        val complete = wavFile()
        assertFalse(WavFileValidator.isValidPcm16(complete.copyOf(complete.size - 1).inputStream()))
    }

    @Test
    fun rejectsNonWavAndUnsupportedAudioFormat() {
        assertFalse(WavFileValidator.isValidPcm16("not a wav".byteInputStream()))
        assertFalse(WavFileValidator.isValidPcm16(wavFile(audioFormat = 3).inputStream()))
    }

    private fun wavFile(
        audioFormat: Int = 1,
        channels: Int = 1,
        sampleRate: Int = 16_000,
        bitsPerSample: Int = 16,
        payload: ByteArray = byteArrayOf(0x20, 0x03, 0xE0.toByte(), 0xFC.toByte())
    ): ByteArray {
        val blockAlign = channels * bitsPerSample / 8
        val header = ByteArray(44)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        put32(header, 4, 36L + payload.size)
        "WAVEfmt ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        put32(header, 16, 16)
        put16(header, 20, audioFormat)
        put16(header, 22, channels)
        put32(header, 24, sampleRate.toLong())
        put32(header, 28, sampleRate.toLong() * blockAlign)
        put16(header, 32, blockAlign)
        put16(header, 34, bitsPerSample)
        "data".toByteArray(Charsets.US_ASCII).copyInto(header, 36)
        put32(header, 40, payload.size.toLong())
        return header + payload
    }

    private fun put16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = value.toByte()
        bytes[offset + 1] = (value ushr 8).toByte()
    }

    private fun put32(bytes: ByteArray, offset: Int, value: Long) {
        repeat(4) { index -> bytes[offset + index] = (value ushr (index * 8)).toByte() }
    }
}
