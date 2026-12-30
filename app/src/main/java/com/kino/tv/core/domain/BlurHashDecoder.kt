package com.kino.tv.core.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.withSign

/**
 * Pure-Kotlin BlurHash decoder & O(1) ambient tint extractor.
 * Extracts the DC color component directly from Jellyfin's `ImageBlurHashes` with zero Bitmap
 * allocation or Palette CPU overhead on low-end Android TV hardware.
 */
object BlurHashDecoder {

    private const val ALPHABET =
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz#$%*+,-.:;=?@[]^_{|}~"

    const val FALLBACK_AMBIENT_ARGB: Int = 0xFF14161A.toInt()

    private val CHAR_MAP: IntArray = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { idx, ch ->
            if (ch.code < size) this[ch.code] = idx
        }
    }

    /**
     * O(1) extraction of the DC average RGB color from a BlurHash string.
     * Returns [FALLBACK_AMBIENT_ARGB] if null or malformed.
     */
    fun extractAmbientColorArgb(blurHash: String?): Int {
        if (blurHash.isNullOrBlank() || blurHash.length < 6) return FALLBACK_AMBIENT_ARGB
        val sizeFlag = decode83(blurHash, 0, 1) ?: return FALLBACK_AMBIENT_ARGB
        val numY = (sizeFlag / 9) + 1
        val numX = (sizeFlag % 9) + 1
        if (blurHash.length != 4 + 2 * numX * numY) return FALLBACK_AMBIENT_ARGB

        val dc = decode83(blurHash, 2, 6) ?: return FALLBACK_AMBIENT_ARGB
        val r = (dc shr 16) and 0xFF
        val g = (dc shr 8) and 0xFF
        val b = dc and 0xFF
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Decodes a compact ARGB pixel buffer (e.g. 24x14) for instant zero-flash placeholders.
     */
    fun decodePixelsArgb(
        blurHash: String?,
        width: Int = 20,
        height: Int = 12,
        punch: Float = 1f
    ): IntArray? {
        if (blurHash.isNullOrBlank() || blurHash.length < 6 || width <= 0 || height <= 0) return null
        val sizeFlag = decode83(blurHash, 0, 1) ?: return null
        val numY = (sizeFlag / 9) + 1
        val numX = (sizeFlag % 9) + 1
        if (blurHash.length != 4 + 2 * numX * numY) return null

        val quantMax = decode83(blurHash, 1, 2) ?: return null
        val maxVal = ((quantMax + 1).toFloat() / 166f) * punch

        val colors = Array(numX * numY) { FloatArray(3) }
        val dc = decode83(blurHash, 2, 6) ?: return null
        colors[0] = decodeDc(dc)

        for (i in 1 until colors.size) {
            val v = decode83(blurHash, 4 + i * 2, 6 + i * 2) ?: return null
            colors[i] = decodeAc(v, maxVal)
        }

        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var r = 0f
                var g = 0f
                var b = 0f
                for (j in 0 until numY) {
                    val cosY = cos(PI * y * j / height).toFloat()
                    for (i in 0 until numX) {
                        val basis = cos(PI * x * i / width).toFloat() * cosY
                        val color = colors[j * numX + i]
                        r += color[0] * basis
                        g += color[1] * basis
                        b += color[2] * basis
                    }
                }
                val intR = linearToSrgb(r)
                val intG = linearToSrgb(g)
                val intB = linearToSrgb(b)
                pixels[y * width + x] = (0xFF shl 24) or (intR shl 16) or (intG shl 8) or intB
            }
        }
        return pixels
    }

    private fun decode83(str: String, from: Int, to: Int): Int? {
        if (from < 0 || to > str.length || from >= to) return null
        var value = 0
        for (i in from until to) {
            val ch = str[i].code
            val digit = if (ch in CHAR_MAP.indices) CHAR_MAP[ch] else -1
            if (digit < 0) return null
            value = value * 83 + digit
        }
        return value
    }

    private fun decodeDc(value: Int): FloatArray {
        val r = (value shr 16) and 0xFF
        val g = (value shr 8) and 0xFF
        val b = value and 0xFF
        return floatArrayOf(srgbToLinear(r), srgbToLinear(g), srgbToLinear(b))
    }

    private fun decodeAc(value: Int, maxVal: Float): FloatArray {
        val quantR = value / (19 * 19)
        val quantG = (value / 19) % 19
        val quantB = value % 19
        return floatArrayOf(
            signedPow((quantR - 9) / 9f, 2f) * maxVal,
            signedPow((quantG - 9) / 9f, 2f) * maxVal,
            signedPow((quantB - 9) / 9f, 2f) * maxVal
        )
    }

    private fun signedPow(value: Float, exp: Float): Float =
        kotlin.math.abs(value).pow(exp).withSign(value)

    private fun srgbToLinear(value: Int): Float {
        val v = value / 255f
        return if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    private fun linearToSrgb(value: Float): Int {
        val v = value.coerceIn(0f, 1f)
        val srgb = if (v <= 0.0031308f) {
            v * 12.92f
        } else {
            1.055f * v.pow(1f / 2.4f) - 0.055f
        }
        return (srgb * 255f + 0.5f).toInt().coerceIn(0, 255)
    }
}
