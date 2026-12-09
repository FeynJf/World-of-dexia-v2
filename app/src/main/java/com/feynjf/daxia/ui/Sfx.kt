package com.feynjf.daxia.ui

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/** Efek suara kecil yang dibuat dari kode (tanpa file audio). Semua dibungkus try/catch agar tidak pernah membuat game crash. */
class Sfx {
    @Volatile var enabled = true
    private val tracks = HashMap<String, AudioTrack>()
    private val rate = 22050

    private fun tone(parts: List<Triple<Double, Int, Int>>, vol: Double): ShortArray {
        val out = ArrayList<Short>()
        for ((f, ms, wave) in parts) {
            val n = rate * ms / 1000
            for (i in 0 until n) {
                val t = i.toDouble() / rate; val ph = 2 * PI * f * t
                val s = when (wave) { 0 -> sin(ph); 1 -> if (sin(ph) >= 0) .6 else -.6; else -> (2 * ((f * t) % 1.0) - 1) * .6 }
                val env = Math.min(1.0, Math.min(i / 120.0, (n - i) / (n * .5 + 1)))
                out.add((s * env * vol * 32000).toInt().toShort())
            }
        }
        return out.toShortArray()
    }
    private fun add(name: String, parts: List<Triple<Double, Int, Int>>, vol: Double = .35) {
        try {
            val data = tone(parts, vol)
            val t = AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, data.size * 2, AudioTrack.MODE_STATIC)
            t.write(data, 0, data.size); tracks[name] = t
        } catch (e: Throwable) { }
    }
    fun init() {
        add("click", listOf(Triple(660.0, 50, 1)))
        add("swing", listOf(Triple(300.0, 70, 2), Triple(180.0, 60, 2)), .22)
        add("hit", listOf(Triple(220.0, 60, 1), Triple(120.0, 70, 2)))
        add("chop", listOf(Triple(150.0, 70, 2), Triple(110.0, 60, 2)))
        add("hurt", listOf(Triple(180.0, 90, 2), Triple(110.0, 140, 2)), .4)
        add("kill", listOf(Triple(392.0, 70, 1), Triple(587.0, 80, 1), Triple(784.0, 120, 1)), .3)
        add("pick", listOf(Triple(880.0, 60, 0), Triple(1175.0, 90, 0)), .3)
        add("level", listOf(Triple(523.0, 90, 1), Triple(659.0, 90, 1), Triple(784.0, 90, 1), Triple(1046.0, 180, 1)), .3)
        add("faint", listOf(Triple(300.0, 160, 2), Triple(220.0, 200, 2), Triple(140.0, 320, 2)), .4)
        add("slam", listOf(Triple(90.0, 160, 2)), .5)
        add("place", listOf(Triple(200.0, 60, 1), Triple(260.0, 50, 1)), .3)
        add("eat", listOf(Triple(500.0, 60, 0), Triple(420.0, 60, 0), Triple(520.0, 70, 0)), .28)
        add("craft", listOf(Triple(660.0, 60, 1), Triple(880.0, 60, 1), Triple(1100.0, 110, 1)), .28)
        add("mine", listOf(Triple(130.0, 60, 2), Triple(180.0, 50, 1)), .35)
        add("boom", listOf(Triple(70.0, 220, 2), Triple(50.0, 260, 2)), .6)
        add("arrow", listOf(Triple(900.0, 40, 2), Triple(600.0, 60, 2)), .22)
        add("fuse", listOf(Triple(1200.0, 100, 2), Triple(900.0, 100, 2)), .25)
        add("sleep", listOf(Triple(392.0, 160, 0), Triple(330.0, 200, 0), Triple(262.0, 320, 0)), .25)
        add("err", listOf(Triple(180.0, 90, 1), Triple(140.0, 110, 1)), .25)
    }
    fun play(name: String) {
        if (!enabled) return
        try { val t = tracks[name] ?: return; t.stop(); t.reloadStaticData(); t.play() } catch (e: Throwable) { }
    }
    fun release() { tracks.values.forEach { try { it.release() } catch (e: Throwable) { } }; tracks.clear() }
}
