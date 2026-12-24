package com.acp.snakemath.feature.game

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Printed by docs/verification/T-029/make-music.js for the file it wrote: its samples, little-endian. */
private const val SHIPPED_SAMPLES_SHA256 = "d2de14b70f54abc1fed0a461323d3116c7605759a50bda04ea80652edda7ffff"

class ImaAdpcmTest {
    private fun little(size: Int, fill: ByteBuffer.() -> Unit): ByteArray =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()

    private fun chunk(name: String, body: ByteArray): ByteArray =
        name.toByteArray(Charsets.ISO_8859_1) + little(4) { putInt(body.size) } + body +
            ByteArray(body.size and 1)

    /** An IMA ADPCM WAV file made of [blocks], each starting with one four-byte header for each channel. */
    private fun wav(channels: Int, blockAlign: Int, frames: Int, vararg blocks: ByteArray, format: Int = 0x11,
        rate: Int = 32_000): ByteArray {
        val perBlock = (blockAlign - 4 * channels) * 2 / channels + 1
        val body = ByteArrayOutputStream().apply {
            write("WAVE".toByteArray(Charsets.ISO_8859_1))
            write(chunk("fmt ", little(20) {
                putShort(format.toShort()); putShort(channels.toShort()); putInt(rate); putInt(rate / 2)
                putShort(blockAlign.toShort()); putShort(4); putShort(2); putShort(perBlock.toShort())
            }))
            write(chunk("fact", little(4) { putInt(frames) }))
            write(chunk("data", blocks.fold(ByteArray(0)) { all, block -> all + block }))
        }.toByteArray()
        return chunk("RIFF", body)
    }

    private fun header(predictor: Int, index: Int) = little(4) { putShort(predictor.toShort()); put(index.toByte()) }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun assertSamples(tune: DecodedTune, vararg expected: Int) =
        assertEquals(expected.toList(), tune.samples.map { it.toInt() })

    @Test fun decodesKnownValuesLowHalfFirst() {
        // Codes 7, 15, 0, 8 and then four times 0.
        val tune = decodeImaAdpcm(wav(1, 8, 9, header(0, 0) + bytes(0xF7, 0x80, 0x00, 0x00)))
        assertEquals(32_000, tune.sampleRate)
        assertEquals(1, tune.channels)
        assertSamples(tune, 0, 11, -19, -15, -18, -15, -12, -10, -8)
    }

    @Test fun stereoTakesFourBytesOfEachChannelInTurnAndPutsFramesSideBySide() {
        val block = header(100, 0) + header(-100, 0) + bytes(0, 0, 0, 0) + bytes(0x07, 0, 0, 0)
        val tune = decodeImaAdpcm(wav(2, 16, 9, block))
        assertEquals(2, tune.channels)
        val right = intArrayOf(-100, -89, -87, -86, -85, -84, -83, -82, -81)
        assertEquals(List(9) { 100 }, List(9) { tune.samples[it * 2].toInt() })
        assertEquals(right.toList(), List(9) { tune.samples[it * 2 + 1].toInt() })
    }

    @Test fun eachBlockStartsFromItsOwnHeaderAndTheFactChunkEndsTheTune() {
        val first = header(0, 0) + bytes(0, 0, 0, 0)
        val second = header(1_000, 0) + bytes(0x07, 0, 0, 0)
        val tune = decodeImaAdpcm(wav(1, 8, 12, first, second))
        assertSamples(tune, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 1_011, 1_013)
    }

    @Test fun samplesStopAtTheLimitsOfSixteenBits() {
        // Code 7 twice from just under the top at the largest step, then code 15 twice.
        val tune = decodeImaAdpcm(wav(1, 8, 5, header(32_000, 88) + bytes(0x77, 0xFF, 0, 0)))
        assertSamples(tune, 32_000, 32_767, 32_767, -28_669, -32_768)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anotherKindOfFileIsRefused() {
        decodeImaAdpcm(ByteArray(64) { 7 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun anotherWavFormatIsRefused() {
        decodeImaAdpcm(wav(1, 8, 9, header(0, 0) + bytes(0, 0, 0, 0), format = 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aFileCutShortIsRefused() {
        decodeImaAdpcm(wav(1, 8, 100, header(0, 0) + bytes(0, 0, 0, 0)))
    }

    @Test fun theShippedTuneDecodesToTheSamplesTheScriptMeasured() {
        val tune = decodeImaAdpcm(File("src/main/res/raw/music_round.wav").readBytes())
        assertEquals(32_000, tune.sampleRate)
        assertEquals(2, tune.channels)
        assertEquals(1_280_000 * 2, tune.samples.size)
        val bytes = ByteBuffer.allocate(tune.samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asShortBuffer().put(tune.samples)
        val checksum = MessageDigest.getInstance("SHA-256").digest(bytes.array()).joinToString("") { "%02x".format(it) }
        assertEquals(SHIPPED_SAMPLES_SHA256, checksum)
    }
}
