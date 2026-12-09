package com.feynjf.daxia.game

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Jenis tanah. */
object G {
    const val DEEP = 0; const val SHALLOW = 1; const val SAND = 2; const val GRASS = 3
    const val FOREST = 4; const val ROCK = 5; const val SNOW = 6
    fun isWater(g: Int) = g == DEEP || g == SHALLOW
}

/** Jenis benda di atas tanah. */
object O {
    const val NONE = 0; const val TREE = 1; const val PINE = 2; const val ROCK = 3; const val BUSH = 4
    const val FLOWER = 5; const val TALL = 6; const val CRYSTAL = 7; const val STUMP = 8
    const val WORKBENCH = 9; const val FURNACE = 10; const val TORCH = 11; const val BED = 12; const val WALL = 13
    const val CROP0 = 14; const val CROP1 = 15; const val CROP2 = 16
    const val COAL = 17; const val IRON = 18; const val GOLD = 19; const val DIAMOND = 20
    fun solid(o: Int) = o == TREE || o == PINE || o == ROCK || o == BUSH || o == CRYSTAL || o == WORKBENCH || o == FURNACE || o == BED || o == WALL || o == COAL || o == IRON || o == GOLD || o == DIAMOND
    fun isCrop(o: Int) = o == CROP0 || o == CROP1 || o == CROP2
}

const val SAFE_RADIUS = 16.0   // zona aman di sekitar Kristal Daxia (titik awal dunia)

/**
 * Dunia tanpa batas. Tanah dibuat dari noise berdasarkan seed, dibagi per chunk 32x32 yang dibuat
 * saat dibutuhkan. Perubahan pemain (pohon ditebang, dll.) disimpan terpisah di [mods].
 */
class World(val seed: Long) {
    companion object { const val CS = 32 }
    class Chunk(val cx: Int, val cy: Int) { val ground = ByteArray(CS * CS); val obj = ByteArray(CS * CS) }

    private val noise = Noise(seed)
    private val chunks = HashMap<Long, Chunk>()
    private val mods = HashMap<Long, Int>()
    private val modsByChunk = HashMap<Long, ArrayList<Long>>()   // kunci chunk -> kunci petak yang diubah pemain

    fun tileKey(x: Int, y: Int): Long = (x.toLong() shl 32) xor (y.toLong() and 0xffffffffL)
    fun modsView(): Map<Long, Int> = mods
    @Synchronized fun putMod(key: Long, id: Int) {
        val tx = (key shr 32).toInt(); val ty = key.toInt()
        val ck = tileKey(Math.floorDiv(tx, CS), Math.floorDiv(ty, CS))
        if (mods.put(key, id) == null) modsByChunk.getOrPut(ck) { ArrayList() }.add(key)
        chunks[ck]?.obj?.set(Math.floorMod(ty, CS) * CS + Math.floorMod(tx, CS), id.toByte())
    }

    private fun smooth(a: Double, b: Double, x: Double): Double {
        val t = ((x - a) / (b - a)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t)
    }

    /** Tinggi tanah 0..1 (sudah diratakan di sekitar titik awal agar pemain mulai di daratan). */
    fun elevation(tx: Int, ty: Int): Double {
        var e = noise.fbm(tx / 85.0, ty / 85.0, 11, 5)
        val w = smooth(70.0, 22.0, hypot(tx.toDouble(), ty.toDouble()))
        e = e * (1 - w) + 0.55 * w
        return e
    }
    private fun moisture(tx: Int, ty: Int) = noise.fbm(tx / 60.0 + 500, ty / 60.0 - 300, 23, 4)
    private fun temperature(tx: Int, ty: Int): Double {
        var t = noise.fbm(tx / 140.0 - 90, ty / 140.0 + 40, 37, 3)
        val w = smooth(80.0, 25.0, hypot(tx.toDouble(), ty.toDouble()))
        t = t * (1 - w) + 0.5 * w
        return t
    }

    private fun genGround(tx: Int, ty: Int): Int {
        val e = elevation(tx, ty)
        if (e < .36) return G.DEEP
        if (e < .42) return G.SHALLOW
        if (e < .455) return G.SAND
        val t = temperature(tx, ty); val m = moisture(tx, ty)
        if (e > .645) return if (t < .45 || e > .74) G.SNOW else G.ROCK
        if (t < .40) return G.SNOW
        if (t > .64 && m < .46) return G.SAND
        return if (m > .52) G.FOREST else G.GRASS
    }

    private fun genObj(tx: Int, ty: Int, g: Int): Int {
        val d = hypot(tx.toDouble(), ty.toDouble())
        if (tx == 0 && ty == -3) return O.CRYSTAL
        val r = Hash.r01(seed, tx, ty, 71)
        val clear = d < 6.5
        return when (g) {
            G.GRASS -> when { r < .028 && !clear -> O.TREE; r < .034 && !clear -> O.BUSH; r < .10 -> O.FLOWER; r < .20 -> O.TALL; else -> O.NONE }
            G.FOREST -> when { r < .17 && !clear -> O.TREE; r < .20 && !clear -> O.BUSH; r < .30 -> O.TALL; else -> O.NONE }
            G.SNOW -> when { r < .06 && !clear -> O.PINE; r < .075 && !clear -> ore(tx, ty, d, true); else -> O.NONE }
            G.ROCK -> when { r < .11 && !clear -> ore(tx, ty, d, false); r < .125 && !clear -> O.PINE; else -> O.NONE }
            G.SAND -> if (r < .004 && !clear) O.ROCK else O.NONE
            else -> O.NONE
        }
    }

    /** Batu di pegunungan: sebagian berisi bijih. Emas & berlian hanya jauh dari titik awal. */
    private fun ore(tx: Int, ty: Int, d: Double, snow: Boolean): Int {
        val r = Hash.r01(seed, tx, ty, 72)
        return when {
            r < .42 -> O.ROCK
            r < .76 -> O.COAL
            r < .93 -> O.IRON
            r < .985 -> if (d > 70) O.GOLD else O.IRON
            else -> if (d > 110) O.DIAMOND else O.GOLD.let { if (d > 70) it else O.IRON }
        }
    }

    /** Chunk yang sudah dibuat tanpa memicu pembuatan (untuk renderer). */
    @Synchronized fun peekChunk(cx: Int, cy: Int): Chunk? = chunks[tileKey(cx, cy)]

    @Synchronized fun chunk(cx: Int, cy: Int): Chunk {
        val k = tileKey(cx, cy)
        chunks[k]?.let { return it }
        val c = Chunk(cx, cy)
        for (ly in 0 until CS) for (lx in 0 until CS) {
            val tx = cx * CS + lx; val ty = cy * CS + ly
            val g = genGround(tx, ty)
            c.ground[ly * CS + lx] = g.toByte()
            c.obj[ly * CS + lx] = genObj(tx, ty, g).toByte()
        }
        modsByChunk[k]?.let { for (tk in it) { val tx = (tk shr 32).toInt(); val ty = tk.toInt(); c.obj[Math.floorMod(ty, CS) * CS + Math.floorMod(tx, CS)] = mods.getValue(tk).toByte() } }
        chunks[k] = c
        return c
    }

    fun groundAt(tx: Int, ty: Int): Int {
        val c = chunk(Math.floorDiv(tx, CS), Math.floorDiv(ty, CS))
        return c.ground[Math.floorMod(ty, CS) * CS + Math.floorMod(tx, CS)].toInt()
    }
    fun objAt(tx: Int, ty: Int): Int {
        val c = chunk(Math.floorDiv(tx, CS), Math.floorDiv(ty, CS))
        return c.obj[Math.floorMod(ty, CS) * CS + Math.floorMod(tx, CS)].toInt()
    }
    fun setObj(tx: Int, ty: Int, id: Int) { putMod(tileKey(tx, ty), id) }

    /** Isi jendela petak (w x h) ke array g/o sekaligus per chunk: jauh lebih cepat daripada groundAt/objAt per petak. */
    @Synchronized fun fill(x0: Int, y0: Int, w: Int, h: Int, g: ByteArray, o: ByteArray) {
        val cx0 = Math.floorDiv(x0, CS); val cx1 = Math.floorDiv(x0 + w - 1, CS); val cy0 = Math.floorDiv(y0, CS); val cy1 = Math.floorDiv(y0 + h - 1, CS)
        for (cy in cy0..cy1) for (cx in cx0..cx1) {
            val c = chunk(cx, cy)
            val ax = max(x0, cx * CS); val bx = min(x0 + w, cx * CS + CS); val ay = max(y0, cy * CS); val by = min(y0 + h, cy * CS + CS)
            for (ty in ay until by) {
                val src = (ty - cy * CS) * CS + (ax - cx * CS); val dst = (ty - y0) * w + (ax - x0); val n = bx - ax
                System.arraycopy(c.ground, src, g, dst, n); System.arraycopy(c.obj, src, o, dst, n)
            }
        }
    }

    fun solid(tx: Int, ty: Int): Boolean = G.isWater(groundAt(tx, ty)) || O.solid(objAt(tx, ty))

    /** Boleh berdiri di (x,y) untuk benda selebar 2*hw? */
    fun canStand(x: Double, y: Double, hw: Double): Boolean {
        val x0 = Math.floor(x - hw).toInt(); val x1 = Math.floor(x + hw).toInt()
        val y0 = Math.floor(y - .15).toInt(); val y1 = Math.floor(y).toInt()
        for (ty in y0..y1) for (tx in x0..x1) if (solid(tx, ty)) return false
        return true
    }

    /** Buang chunk yang jauh dari pemain agar memori tidak membengkak di dunia tanpa batas. */
    @Synchronized fun trim(cx: Int, cy: Int, radius: Int) {
        val it = chunks.entries.iterator()
        while (it.hasNext()) {
            val c = it.next().value
            if (max(Math.abs(c.cx - cx), Math.abs(c.cy - cy)) > radius) it.remove()
        }
    }
    fun loadedChunks() = chunks.size

    /** Warna peta (ARGB) untuk satu petak: dipakai minimap dan layar peta. */
    fun mapColor(tx: Int, ty: Int): Int {
        val g = groundAt(tx, ty); val o = objAt(tx, ty)
        val sh = ((Hash.r01(seed, tx, ty, 5) - .5) * 14).toInt()
        fun c(r: Int, gg: Int, b: Int): Int =
            (0xFF shl 24) or (min(255, max(0, r + sh)) shl 16) or (min(255, max(0, gg + sh)) shl 8) or min(255, max(0, b + sh))
        if (o == O.CRYSTAL) return c(255, 214, 90)
        if (o == O.WORKBENCH || o == O.BED || o == O.WALL) return c(150, 100, 50)
        if (o == O.FURNACE || o == O.TORCH) return c(255, 150, 60)
        if (O.isCrop(o)) return c(200, 190, 60)
        if (o == O.TREE || o == O.PINE) return when (g) { G.SNOW -> c(170, 200, 190); else -> c(38, 112, 52) }
        return when (g) {
            G.DEEP -> c(28, 78, 150); G.SHALLOW -> c(52, 128, 205); G.SAND -> c(228, 210, 152)
            G.GRASS -> c(104, 176, 76); G.FOREST -> c(62, 140, 70); G.ROCK -> c(138, 142, 160); else -> c(240, 245, 252)
        }
    }
}
