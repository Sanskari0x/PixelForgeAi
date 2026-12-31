package com.pixelforge.engine.shader

/** A draggable control point in normalized input/output RGB tone-curve space. */
data class ToneCurvePoint(val input: Float, val output: Float)

/**
 * Builds a 256x1 RGB LUT from five ordered control points. The same curve is written to
 * R, G and B; callers may later supply independent channel point sets if desired.
 */
object ToneCurve5Point {
    fun identity(): List<ToneCurvePoint> = listOf(
        ToneCurvePoint(0f, 0f), ToneCurvePoint(.25f, .25f),
        ToneCurvePoint(.5f, .5f), ToneCurvePoint(.75f, .75f), ToneCurvePoint(1f, 1f)
    )

    fun rgbLut(points: List<ToneCurvePoint>): ByteArray {
        require(points.size == 5) { "A tone curve requires exactly five control points" }
        val sorted = points.sortedBy { it.input }
        require(sorted.first().input <= .0001f && sorted.last().input >= .9999f)
        for (i in 1 until sorted.size) require(sorted[i].input > sorted[i - 1].input) {
            "Tone-curve input coordinates must be strictly increasing"
        }
        val lut = ByteArray(256 * 3)
        for (i in 0..255) {
            val x = i / 255f
            var segment = 0
            while (segment < 3 && x > sorted[segment + 1].input) segment++
            val a = sorted[segment]
            val b = sorted[segment + 1]
            val t = ((x - a.input) / (b.input - a.input)).coerceIn(0f, 1f)
            val y = (a.output + (b.output - a.output) * t).coerceIn(0f, 1f)
            val byte = (y * 255f + .5f).toInt().toByte()
            val offset = i * 3
            lut[offset] = byte; lut[offset + 1] = byte; lut[offset + 2] = byte
        }
        return lut
    }
}
