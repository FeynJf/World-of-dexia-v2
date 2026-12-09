package com.feynjf.daxia.game

import kotlin.math.floor

/** Hash deterministik (splitmix64) -> angka acak yang selalu sama untuk koordinat yang sama. */
object Hash {
    private fun mix64(z0: Long): Long {
        var z = z0 + (-7046029254386353131L)
        z = (z xor (z ushr 30)) * (-4658895280553007687L)
        z = (z xor (z ushr 27)) * (-7723592293110705685L)
        return z xor (z ushr 31)
    }
    fun h(seed: Long, x: Int, y: Int, salt: Int): Long =
        mix64(seed xor mix64(x.toLong() * 73856093L xor (y.toLong() * 19349663L) xor (salt.toLong() * 83492791L)))
    /** Angka 0..1 (tidak termasuk 1). */
    fun r01(seed: Long, x: Int, y: Int, salt: Int): Double =
        (h(seed, x, y, salt) ushr 11).toDouble() / (1L shl 53).toDouble()
}

/** Value-noise halus + fBm. Output kira-kira 0..1. */
class Noise(private val seed: Long) {
    private fun lat(ix: Int, iy: Int, salt: Int) = Hash.r01(seed, ix, iy, salt)
    fun value(x: Double, y: Double, salt: Int): Double {
        val x0 = floor(x).toInt(); val y0 = floor(y).toInt()
        val fx = x - x0; val fy = y - y0
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = lat(x0, y0, salt); val b = lat(x0 + 1, y0, salt)
        val c = lat(x0, y0 + 1, salt); val d = lat(x0 + 1, y0 + 1, salt)
        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy
    }
    fun fbm(x: Double, y: Double, salt: Int, oct: Int = 4): Double {
        var a = 1.0; var f = 1.0; var sum = 0.0; var norm = 0.0
        for (i in 0 until oct) { sum += a * value(x * f, y * f, salt + i * 131); norm += a; a *= .5; f *= 2.0 }
        return sum / norm
    }
}
