package com.acp.snakemath.feature.game

/** A whole tune in memory as 16-bit samples, the channels of each frame side by side. */
internal class DecodedTune(val samples: ShortArray, val sampleRate: Int, val channels: Int)

private const val IMA_ADPCM = 0x11
private const val HEADER_BYTES = 4

private val INDEX_CHANGE = intArrayOf(-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8)
private val STEP = intArrayOf(
    7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97,
    107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
    876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428,
    4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350,
    22385, 24623, 27086, 29794, 32767,
)

private fun ByteArray.unsigned(at: Int) = this[at].toInt() and 0xFF
private fun ByteArray.int16(at: Int) = (unsigned(at) or (this[at + 1].toInt() shl 8))
private fun ByteArray.int32(at: Int) = int16(at) and 0xFFFF or (int16(at + 2) shl 16)
private fun ByteArray.name(at: Int) = String(this, at, 4, Charsets.ISO_8859_1)

/**
 * Decodes a WAV file of IMA ADPCM, four bits a sample, in one pass. Throws [IllegalArgumentException] for
 * anything else, or for a file that is cut short.
 */
internal fun decodeImaAdpcm(wav: ByteArray): DecodedTune {
    require(wav.size >= 12 && wav.name(0) == "RIFF" && wav.name(8) == "WAVE") { "Not a WAV file" }
    var channels = 0
    var rate = 0
    var blockBytes = 0
    var frames = -1
    var data = -1
    var dataBytes = 0
    var chunk = 12
    while (chunk + 8 <= wav.size) {
        val body = chunk + 8
        val size = wav.int32(chunk + 4)
        require(size >= 0 && size <= wav.size - body) { "A chunk runs past the end of the file" }
        when (wav.name(chunk)) {
            "fmt " -> {
                require(size >= 16 && wav.int16(body) == IMA_ADPCM && wav.int16(body + 14) == 4) { "Not IMA ADPCM" }
                channels = wav.int16(body + 2)
                rate = wav.int32(body + 4)
                blockBytes = wav.int16(body + 12)
            }
            "fact" -> frames = wav.int32(body)
            "data" -> {
                data = body
                dataBytes = size
            }
        }
        // Chunks start on even bytes.
        chunk = body + size + (size and 1)
    }
    require((channels == 1 || channels == 2) && rate > 0 && blockBytes > HEADER_BYTES * channels) { "Bad format" }
    require(data >= 0 && frames > 0) { "No samples" }
    // A block holds one sample in each channel's header and two in each byte that follows.
    val blockFrames = (blockBytes - HEADER_BYTES * channels) * 2 / channels + 1
    require((frames + blockFrames - 1) / blockFrames <= dataBytes / blockBytes) { "The file is cut short" }

    val samples = ShortArray(frames * channels)
    var block = data
    var start = 0
    while (start < frames) {
        val count = minOf(blockFrames, frames - start)
        for (channel in 0 until channels) {
            var predictor = wav.int16(block + HEADER_BYTES * channel)
            var index = wav.unsigned(block + HEADER_BYTES * channel + 2).coerceAtMost(STEP.lastIndex)
            var target = start * channels + channel
            samples[target] = predictor.toShort()
            // After the headers the channels take turns, four bytes (eight samples) each.
            val codes = block + HEADER_BYTES * (channels + channel)
            for (number in 0 until count - 1) {
                val byte = wav.unsigned(codes + (number shr 3) * HEADER_BYTES * channels + (number and 7 shr 1))
                val code = byte shr (number and 1) * 4 and 15
                val step = STEP[index]
                var change = step shr 3
                if (code and 4 != 0) change += step
                if (code and 2 != 0) change += step shr 1
                if (code and 1 != 0) change += step shr 2
                predictor = (if (code and 8 != 0) predictor - change else predictor + change)
                    .coerceIn(-32_768, 32_767)
                index = (index + INDEX_CHANGE[code]).coerceIn(0, STEP.lastIndex)
                target += channels
                samples[target] = predictor.toShort()
            }
        }
        block += blockBytes
        start += count
    }
    return DecodedTune(samples, rate, channels)
}
