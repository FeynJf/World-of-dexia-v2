package com.feynjf.daxia.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.feynjf.daxia.game.G
import com.feynjf.daxia.game.Hash
import com.feynjf.daxia.game.Mob
import com.feynjf.daxia.game.MobKind
import com.feynjf.daxia.game.O
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
fun hexc(h: Int) = h or (0xFF shl 24)

/** Semua gambar dunia dibuat lewat kode (tanpa file gambar): bitmap tanah/benda + karakter + mob. */
class Art {
    companion object { const val T = 32; const val OBJ = 64 }
    val ground = Array(7) { arrayOfNulls<Bitmap>(4) }
    val objs = HashMap<Int, Array<Bitmap?>>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rf = RectF()

    private val base = intArrayOf(0xFF245FA8.toInt(), 0xFF3A8EDE.toInt(), 0xFFE8D49C.toInt(), 0xFF67B34D.toInt(), 0xFF3F8F4A.toInt(), 0xFF8B90A4.toInt(), 0xFFEEF3FB.toInt())

    fun build() {
        for (g in 0..6) for (v in 0..3) ground[g][v] = makeGround(g, v)
        objs[O.TREE] = arrayOf(makeTree(0), makeTree(1))
        objs[O.PINE] = arrayOf(makePine())
        objs[O.ROCK] = arrayOf(makeRock(0), makeRock(1))
        objs[O.BUSH] = arrayOf(makeBush())
        objs[O.FLOWER] = arrayOf(makeFlower(0xFFFF6B8A.toInt()), makeFlower(0xFFFFD54F.toInt()), makeFlower(0xFFFFFFFF.toInt()), makeFlower(0xFF9C7CFF.toInt()))
        objs[O.TALL] = arrayOf(makeTall(0), makeTall(1))
        objs[O.STUMP] = arrayOf(makeStump())
        objs[O.COAL] = arrayOf(makeOre(0xFF23252F.toInt(), 0xFF3C3F4E.toInt()))
        objs[O.IRON] = arrayOf(makeOre(0xFFE8B890.toInt(), 0xFFC98A5E.toInt()))
        objs[O.GOLD] = arrayOf(makeOre(0xFFFFD54F.toInt(), 0xFFE0A21A.toInt()))
        objs[O.DIAMOND] = arrayOf(makeOre(0xFF6FF0FF.toInt(), 0xFFB6FFF8.toInt()))
        objs[O.WORKBENCH] = arrayOf(makeWorkbench()); objs[O.FURNACE] = arrayOf(makeFurnace()); objs[O.TORCH] = arrayOf(makeTorch())
        objs[O.BED] = arrayOf(makeBed()); objs[O.WALL] = arrayOf(makeWall())
        objs[O.CROP0] = arrayOf(makeCrop(0)); objs[O.CROP1] = arrayOf(makeCrop(1)); objs[O.CROP2] = arrayOf(makeCrop(2))
        for (g in 0..6) for (k in 0..3) blend[g][k] = makeBlend(g, k)
    }

    /** Strip transisi tepi: warna tetangga memudar ke dalam petak (tepi terrain halus, bukan kotak tajam). */
    val blend = Array(7) { arrayOfNulls<Bitmap>(4) }
    /** Cahaya hangat (dipakai obor, kristal, pemain di malam hari) dibuat sekali sebagai bitmap, bukan shader per frame. */
    val glow: Bitmap by lazy {
        val bm = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
        p.style = Paint.Style.FILL; p.shader = RadialGradient(64f, 64f, 64f, intArrayOf(argb(255, 255, 214, 140), argb(120, 255, 170, 80), argb(0, 255, 140, 60)), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(64f, 64f, 64f, p); p.shader = null; bm
    }
    private fun makeBlend(g: Int, k: Int): Bitmap {
        val horiz = k < 2; val w = if (horiz) 12 else T; val h = if (horiz) T else 12
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
        val col = base[g]; val a0 = argb(150, col shr 16 and 255, col shr 8 and 255, col and 255); val a1 = argb(0, col shr 16 and 255, col shr 8 and 255, col and 255)
        p.style = Paint.Style.FILL
        p.shader = when (k) { 0 -> LinearGradient(0f, 0f, w.toFloat(), 0f, a0, a1, Shader.TileMode.CLAMP); 1 -> LinearGradient(w.toFloat(), 0f, 0f, 0f, a0, a1, Shader.TileMode.CLAMP)
            2 -> LinearGradient(0f, 0f, 0f, h.toFloat(), a0, a1, Shader.TileMode.CLAMP); else -> LinearGradient(0f, h.toFloat(), 0f, 0f, a0, a1, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null; return bm
    }
    private fun makeOre(fleck: Int, fleck2: Int): Bitmap {
        val bm = makeRock(0); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        for (pt in arrayOf(floatArrayOf(-12f, -26f, 5f), floatArrayOf(6f, -32f, 6f), floatArrayOf(14f, -18f, 4.5f), floatArrayOf(-4f, -16f, 4f), floatArrayOf(-16f, -14f, 3.5f))) { ov(c, cx + pt[0], h + pt[1], pt[2], pt[2], fleck2); ov(c, cx + pt[0] - 1, h + pt[1] - 1.2f, pt[2] * .7f, pt[2] * .7f, fleck) }
        return bm
    }
    private fun makeWorkbench(): Bitmap {
        val bm = obmp(1.1f, 1.0f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 5, 30f, 7f, argb(70, 0, 0, 0)); p.style = Paint.Style.FILL
        p.color = 0xFF5A3A1E.toInt(); c.drawRect(cx - 28, h - 26, cx - 20, h - 6, p); c.drawRect(cx + 20, h - 26, cx + 28, h - 6, p)
        p.shader = LinearGradient(0f, h - 44, 0f, h - 24, 0xFFC4894A.toInt(), 0xFF8A5A2A.toInt(), Shader.TileMode.CLAMP); rf.set(cx - 32, h - 44, cx + 32, h - 24); c.drawRoundRect(rf, 4f, 4f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.color = 0xFF4A2E14.toInt(); c.drawRoundRect(rf, 4f, 4f, p); c.drawLine(cx - 10, h - 44, cx - 10, h - 24, p); c.drawLine(cx + 12, h - 44, cx + 12, h - 24, p); p.style = Paint.Style.FILL
        p.color = 0xFFC9D0E4.toInt(); rf.set(cx - 22, h - 54, cx - 6, h - 46); c.drawRoundRect(rf, 2f, 2f, p); p.color = 0xFF7A5230.toInt(); c.drawRect(cx + 6, h - 58, cx + 10, h - 44, p); p.color = 0xFFA9B0C4.toInt(); c.drawRect(cx + 2, h - 60, cx + 16, h - 56, p)
        return bm
    }
    private fun makeFurnace(): Bitmap {
        val bm = obmp(1.0f, 1.1f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 5, 30f, 7f, argb(70, 0, 0, 0)); p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, h - 66, 0f, h - 6, 0xFFA9B0C4.toInt(), 0xFF626A84.toInt(), Shader.TileMode.CLAMP); rf.set(cx - 28, h - 66, cx + 28, h - 6); c.drawRoundRect(rf, 6f, 6f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0xFF3C4260.toInt(); c.drawRoundRect(rf, 6f, 6f, p); p.style = Paint.Style.FILL
        p.color = 0xFF14161F.toInt(); rf.set(cx - 15, h - 38, cx + 15, h - 10); c.drawRoundRect(rf, 8f, 8f, p); p.color = 0xFFFF8A2E.toInt(); rf.set(cx - 9, h - 26, cx + 9, h - 11); c.drawOval(rf, p); p.color = 0xFFFFD27A.toInt(); rf.set(cx - 5, h - 22, cx + 5, h - 12); c.drawOval(rf, p)
        p.color = 0xFF3C4260.toInt(); c.drawRect(cx - 18, h - 58, cx + 18, h - 54, p); for (i in 0 until 3) c.drawRect(cx - 14f + i * 11, h - 52, cx - 8f + i * 11, h - 42, p)
        return bm
    }
    private fun makeTorch(): Bitmap {
        val bm = obmp(.6f, 1.0f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 4, 9f, 3f, argb(60, 0, 0, 0)); p.style = Paint.Style.FILL; p.color = 0xFF7A5230.toInt(); c.drawRect(cx - 3, h - 34, cx + 3, h - 5, p); p.color = 0xFF3A2A18.toInt(); c.drawRect(cx - 4, h - 36, cx + 4, h - 30, p)
        return bm
    }
    private fun makeBed(): Bitmap {
        val bm = obmp(1.4f, .9f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 5, 40f, 8f, argb(70, 0, 0, 0)); p.style = Paint.Style.FILL
        p.color = 0xFF5A3A1E.toInt(); rf.set(cx - 38, h - 34, cx + 38, h - 8); c.drawRoundRect(rf, 5f, 5f, p)
        p.color = 0xFFF1F1F8.toInt(); rf.set(cx - 34, h - 40, cx - 12, h - 20); c.drawRoundRect(rf, 7f, 7f, p)
        p.shader = LinearGradient(0f, h - 38, 0f, h - 14, 0xFFFF6A86.toInt(), 0xFFC21E4A.toInt(), Shader.TileMode.CLAMP); rf.set(cx - 14, h - 38, cx + 34, h - 14); c.drawRoundRect(rf, 6f, 6f, p); p.shader = null
        p.color = argb(70, 255, 255, 255); c.drawRect(cx - 10, h - 36, cx + 30, h - 31, p)
        return bm
    }
    private fun makeWall(): Bitmap {
        val bm = obmp(1.0f, 1.1f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 4, 30f, 6f, argb(60, 0, 0, 0)); p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, h - 62, 0f, h - 4, 0xFFC4894A.toInt(), 0xFF7E5226.toInt(), Shader.TileMode.CLAMP); rf.set(cx - 30, h - 62, cx + 30, h - 4); c.drawRoundRect(rf, 3f, 3f, p); p.shader = null
        p.color = 0xFF5A3A1E.toInt(); for (i in 1..3) c.drawRect(cx - 30, h - 62f + i * 14.5f, cx + 30, h - 61f + i * 14.5f, p)
        p.color = argb(90, 255, 235, 190); c.drawRect(cx - 30, h - 62, cx + 30, h - 57, p)
        return bm
    }
    private fun makeCrop(stage: Int): Bitmap {
        val bm = obmp(1f, .9f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat()
        p.style = Paint.Style.FILL; p.color = argb(70, 70, 40, 20); rf.set(6f, h - 14, w - 6, h - 4); c.drawOval(rf, p)
        val rnd = Random(77L + stage); p.strokeCap = Paint.Cap.ROUND
        val n = if (stage == 0) 4 else 7; val hh = when (stage) { 0 -> 10f; 1 -> 22f; else -> 30f }
        for (i in 0 until n) {
            val x = 12f + i * ((w - 24f) / (n - 1)) + rnd.nextInt(5) - 2; val top = h - 8 - hh - rnd.nextInt(5)
            p.style = Paint.Style.STROKE; p.strokeWidth = if (stage == 0) 2f else 2.4f; p.color = if (stage == 2) 0xFFD9B04A.toInt() else 0xFF4FA84A.toInt(); c.drawLine(x, h - 8, x + rnd.nextInt(5) - 2, top, p)
            p.style = Paint.Style.FILL
            if (stage == 2) { p.color = 0xFFF0CC5E.toInt(); for (k in 0 until 3) { rf.set(x - 3f, top - 2f + k * 4f, x + 3f, top + 4f + k * 4f); c.drawOval(rf, p) } }
            else if (stage == 1) { p.color = 0xFF6FCB5A.toInt(); rf.set(x - 5f, top, x + 1f, top + 5f); c.drawOval(rf, p); rf.set(x, top + 6f, x + 6f, top + 11f); c.drawOval(rf, p) }
            else { p.color = 0xFF7BD866.toInt(); rf.set(x - 3f, top - 1f, x + 3f, top + 4f); c.drawOval(rf, p) }
        }
        return bm
    }

    private fun shade(c: Int, f: Float): Int {
        val r = ((c shr 16 and 255) * f).toInt().coerceIn(0, 255); val g = ((c shr 8 and 255) * f).toInt().coerceIn(0, 255); val b = ((c and 255) * f).toInt().coerceIn(0, 255)
        return (c ushr 24 shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun makeGround(g: Int, v: Int): Bitmap {
        val bm = Bitmap.createBitmap(T, T, Bitmap.Config.ARGB_8888); val c = Canvas(bm); val rnd = Random((g * 31 + v * 7 + 5).toLong())
        p.style = Paint.Style.FILL; p.shader = null
        p.color = base[g]; c.drawRect(0f, 0f, T.toFloat(), T.toFloat(), p)
        when (g) {
            G.DEEP, G.SHALLOW -> {
                p.shader = LinearGradient(0f, 0f, 0f, T.toFloat(), shade(base[g], 1.08f), shade(base[g], .92f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, T.toFloat(), T.toFloat(), p); p.shader = null
                p.color = argb(40, 255, 255, 255)
                for (i in 0 until 3) { val x = rnd.nextInt(T - 8).toFloat(); val y = rnd.nextInt(T).toFloat(); c.drawRect(x, y, x + 6 + rnd.nextInt(5), y + 1f, p) }
            }
            G.SAND -> { for (i in 0 until 26) { p.color = if (rnd.nextBoolean()) argb(70, 255, 245, 200) else argb(60, 150, 120, 60); val x = rnd.nextInt(T).toFloat(); val y = rnd.nextInt(T).toFloat(); c.drawRect(x, y, x + 1.6f, y + 1.6f, p) } }
            G.GRASS, G.FOREST -> {
                for (i in 0 until 34) {
                    val light = rnd.nextBoolean(); p.color = if (light) shade(base[g], 1.18f) else shade(base[g], .84f)
                    val x = rnd.nextInt(T).toFloat(); val y = rnd.nextInt(T - 3).toFloat(); c.drawRect(x, y, x + 1.3f, y + 2.6f, p)
                }
            }
            G.ROCK -> {
                for (i in 0 until 10) { p.color = if (rnd.nextBoolean()) argb(60, 255, 255, 255) else argb(70, 40, 40, 70); val x = rnd.nextInt(T - 6).toFloat(); val y = rnd.nextInt(T - 4).toFloat(); c.drawRect(x, y, x + 3 + rnd.nextInt(5), y + 2f + rnd.nextInt(3), p) }
                p.color = argb(80, 40, 40, 70); p.style = Paint.Style.STROKE; p.strokeWidth = 1f
                for (i in 0 until 2) { val x = rnd.nextInt(T).toFloat(); val y = rnd.nextInt(T).toFloat(); c.drawLine(x, y, x + rnd.nextInt(10) - 5, y + 7f, p) }
                p.style = Paint.Style.FILL
            }
            G.SNOW -> { for (i in 0 until 18) { p.color = if (rnd.nextBoolean()) argb(110, 190, 215, 245) else argb(160, 255, 255, 255); val x = rnd.nextInt(T).toFloat(); val y = rnd.nextInt(T).toFloat(); c.drawRect(x, y, x + 2f, y + 1.6f, p) } }
        }
        return bm
    }

    // ---- benda (digambar dalam piksel 64 per petak, jangkar di tengah-bawah) ----
    private fun obmp(wTiles: Float, hTiles: Float) = Bitmap.createBitmap((OBJ * wTiles).toInt(), (OBJ * hTiles).toInt(), Bitmap.Config.ARGB_8888)
    private fun ov(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = color; rf.set(cx - rx, cy - ry, cx + rx, cy + ry); c.drawOval(rf, p) }
    private fun ovs(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int, w: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color; rf.set(cx - rx, cy - ry, cx + rx, cy + ry); c.drawOval(rf, p); p.style = Paint.Style.FILL }

    private fun makeTree(v: Int): Bitmap {
        val bm = obmp(1.7f, 2.3f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 7, 22f, 7f, argb(70, 0, 0, 0))
        p.shader = LinearGradient(cx - 7, 0f, cx + 7, 0f, 0xFF8A5A33.toInt(), 0xFF5A3418.toInt(), Shader.TileMode.CLAMP); p.style = Paint.Style.FILL
        path.reset(); path.moveTo(cx - 7, h - 8); path.lineTo(cx - 5, h - 52); path.lineTo(cx + 5, h - 52); path.lineTo(cx + 7, h - 8); path.close(); c.drawPath(path, p); p.shader = null
        val g1 = if (v == 0) 0xFF3E9A48.toInt() else 0xFF4FA84A.toInt()
        val blobs = arrayOf(floatArrayOf(-18f, -64f, 24f, 22f), floatArrayOf(18f, -66f, 24f, 22f), floatArrayOf(0f, -88f, 28f, 26f), floatArrayOf(-8f, -48f, 26f, 18f), floatArrayOf(14f, -50f, 24f, 18f))
        for (b in blobs) { ov(c, cx + b[0], h + b[1], b[2], b[3], shade(g1, .78f)) }
        for (b in blobs) { ov(c, cx + b[0] - 1, h + b[1] - 3, b[2] - 3, b[3] - 3, g1) }
        for (b in blobs) { ov(c, cx + b[0] - 7, h + b[1] - 9, b[2] * .55f, b[3] * .45f, shade(g1, 1.25f)) }
        if (v == 1) { ov(c, cx - 14, h - 60, 3f, 3f, 0xFFE0506A.toInt()); ov(c, cx + 10, h - 70, 3f, 3f, 0xFFE0506A.toInt()); ov(c, cx + 2, h - 50, 3f, 3f, 0xFFE0506A.toInt()) }
        return bm
    }
    private fun makePine(): Bitmap {
        val bm = obmp(1.5f, 2.4f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 6, 18f, 6f, argb(70, 0, 0, 0))
        p.color = 0xFF5A3A22.toInt(); p.style = Paint.Style.FILL; c.drawRect(cx - 4, h - 22, cx + 4, h - 6, p)
        for (i in 0 until 4) {
            val by = h - 18 - i * 28f; val half = 32f - i * 6f
            path.reset(); path.moveTo(cx - half, by); path.lineTo(cx, by - 40f); path.lineTo(cx + half, by); path.close()
            p.color = shade(0xFF2D7A4A.toInt(), 1f - i * .04f); c.drawPath(path, p)
            path.reset(); path.moveTo(cx - half * .55f, by - 14); path.lineTo(cx, by - 40f); path.lineTo(cx + half * .55f, by - 14); path.close()
            p.color = argb(235, 245, 250, 255); c.drawPath(path, p)
            p.color = argb(70, 0, 20, 40); path.reset(); path.moveTo(cx, by - 40f); path.lineTo(cx + half, by); path.lineTo(cx + half * .2f, by); path.close(); c.drawPath(path, p)
        }
        return bm
    }
    private fun makeRock(v: Int): Bitmap {
        val bm = obmp(1.1f, .95f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 5, 26f, 7f, argb(70, 0, 0, 0))
        path.reset(); path.moveTo(cx - 26, h - 8); path.lineTo(cx - 22, h - 30); path.lineTo(cx - 8, h - 44); path.lineTo(cx + 12, h - 40); path.lineTo(cx + 26, h - 22); path.lineTo(cx + 24, h - 8); path.close()
        p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, h - 44, 0f, h - 8, 0xFFC4C9DC.toInt(), 0xFF70778F.toInt(), Shader.TileMode.CLAMP); c.drawPath(path, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0xFF3C4260.toInt(); c.drawPath(path, p)
        p.style = Paint.Style.FILL; p.color = argb(120, 255, 255, 255); path.reset(); path.moveTo(cx - 18, h - 32); path.lineTo(cx - 8, h - 41); path.lineTo(cx + 2, h - 38); path.lineTo(cx - 8, h - 30); path.close(); c.drawPath(path, p)
        if (v == 1) ov(c, cx + 10, h - 22, 6f, 3f, argb(150, 90, 150, 80))
        return bm
    }
    private fun makeBush(): Bitmap {
        val bm = obmp(1.1f, .9f); val c = Canvas(bm); val w = bm.width.toFloat(); val h = bm.height.toFloat(); val cx = w / 2
        ov(c, cx, h - 5, 26f, 7f, argb(70, 0, 0, 0))
        ov(c, cx - 14, h - 22, 17f, 15f, 0xFF2F7F3B.toInt()); ov(c, cx + 14, h - 22, 17f, 15f, 0xFF2F7F3B.toInt()); ov(c, cx, h - 30, 20f, 18f, 0xFF2F7F3B.toInt())
        ov(c, cx - 14, h - 24, 14f, 12f, 0xFF3FA04A.toInt()); ov(c, cx + 14, h - 24, 14f, 12f, 0xFF3FA04A.toInt()); ov(c, cx, h - 32, 17f, 15f, 0xFF4BB556.toInt())
        for (pt in arrayOf(floatArrayOf(-12f, -26f), floatArrayOf(8f, -34f), floatArrayOf(16f, -22f), floatArrayOf(-2f, -20f), floatArrayOf(-18f, -16f))) { ov(c, cx + pt[0], h + pt[1], 3.6f, 3.6f, 0xFFD6304C.toInt()); ov(c, cx + pt[0] - 1, h + pt[1] - 1.4f, 1.2f, 1.2f, 0xFFFFC0C8.toInt()) }
        return bm
    }
    private fun makeFlower(col: Int): Bitmap {
        val bm = obmp(1f, .6f); val c = Canvas(bm); val rnd = Random(col.toLong())
        for (i in 0 until 4) {
            val x = 10f + rnd.nextInt(44); val y = 18f + rnd.nextInt(18)
            p.color = 0xFF2F8A3C.toInt(); p.style = Paint.Style.FILL; c.drawRect(x - .8f, y, x + .8f, y + 8, p)
            for (k in 0 until 5) { val a = k * 2 * PI / 5; ov(c, x + (cos(a) * 3.2).toFloat(), y + (sin(a) * 3.2).toFloat(), 2.6f, 2.6f, col) }
            ov(c, x, y, 1.8f, 1.8f, 0xFFFFD54F.toInt())
        }
        return bm
    }
    private fun makeTall(v: Int): Bitmap {
        val bm = obmp(1f, .55f); val c = Canvas(bm); val rnd = Random(40L + v)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 9) { val x = 8f + rnd.nextInt(48); val y = 34f; p.color = if (i % 2 == 0) 0xFF4FA84A.toInt() else 0xFF2F7F3B.toInt(); c.drawLine(x, y, x + rnd.nextInt(9) - 4, y - 10f - rnd.nextInt(10), p) }
        p.style = Paint.Style.FILL; return bm
    }
    private fun makeStump(): Bitmap {
        val bm = obmp(.8f, .6f); val c = Canvas(bm); val cx = bm.width / 2f; val h = bm.height.toFloat()
        ov(c, cx, h - 5, 18f, 5f, argb(60, 0, 0, 0)); p.color = 0xFF6E4524.toInt(); p.style = Paint.Style.FILL; c.drawRect(cx - 12, h - 20, cx + 12, h - 7, p)
        ov(c, cx, h - 7, 12f, 5f, 0xFF6E4524.toInt()); ov(c, cx, h - 20, 12f, 5f, 0xFFD8B070.toInt()); ovs(c, cx, h - 20, 6f, 2.4f, 0xFFB38848.toInt(), 1f)
        return bm
    }

    // ---------------------------------------------------------------- ORANG
    /** Menggambar orang. Satuan lokal: 16 = 1 petak, titik (0,0) = telapak kaki. Pemanggil sudah translate+scale. */
    fun person(c: Canvas, dir: Int, walk: Double, moving: Boolean, swing: Float, hair: Int, tunic: Int, skin: Int, alpha: Int = 255) {
        val flip = dir == 1
        c.save(); if (flip) c.scale(-1f, 1f)
        val side = dir == 1 || dir == 2
        val bob = if (moving) (Math.abs(sin(walk)) * 1.0).toFloat() else 0f
        val ls = if (moving) (sin(walk) * 3.2).toFloat() else 0f
        p.style = Paint.Style.FILL; p.shader = null
        // bayangan
        p.color = argb(70 * alpha / 255, 0, 0, 0); rf.set(-7f, -2.2f, 7f, 2.2f); c.drawOval(rf, p)
        val ol = 0xFF2A1F3D.toInt()
        // kaki
        fun leg(x: Float, off: Float) { p.color = 0xFF3A3558.toInt(); rf.set(x - 2.4f, -9f + off * .2f, x + 2.4f, -1f + off); c.drawRoundRect(rf, 1.5f, 1.5f, p); p.color = 0xFF2A1F3D.toInt(); rf.set(x - 3f, -2f + off, x + 3f, 0f + off * .3f); c.drawRoundRect(rf, 1.5f, 1.5f, p) }
        if (side) { leg(-2f, ls); leg(2.5f, -ls) } else { leg(-3.2f, ls); leg(3.2f, -ls) }
        c.translate(0f, -bob)
        // tubuh
        val bw = if (side) 6.4f else 8.4f
        p.shader = LinearGradient(0f, -19f, 0f, -8f, shade(tunic, 1.2f), shade(tunic, .78f), Shader.TileMode.CLAMP)
        rf.set(-bw, -19f, bw, -8f); c.drawRoundRect(rf, 3f, 3f, p); p.shader = null
        p.color = 0xFFE7C26B.toInt(); c.drawRect(-bw + .5f, -11f, bw - .5f, -9.6f, p)
        // lengan
        val sw = if (swing > 0f) (-1.9f + swing * 3.6f) else 0f
        p.color = shade(tunic, .92f)
        if (side) { rf.set(-1.4f, -18f, 2.6f, -10.5f); c.drawRoundRect(rf, 2f, 2f, p) }
        else { val a = if (moving) (sin(walk) * 1.6).toFloat() else 0f; rf.set(-bw - 2.6f, -18f + a, -bw + .6f, -10f + a); c.drawRoundRect(rf, 2f, 2f, p); rf.set(bw - .6f, -18f - a, bw + 2.6f, -10f - a); c.drawRoundRect(rf, 2f, 2f, p) }
        // kapak (saat memukul)
        if (swing > 0f) {
            c.save(); val ang = (-70f + swing * 140f)
            val hx = if (side) 3f else bw + 1.5f; c.translate(hx, -14f); c.rotate(ang)
            p.color = 0xFF7A5230.toInt(); c.drawRect(-.8f, -11f, .8f, 1f, p)
            p.color = 0xFFC9D0E4.toInt(); path.reset(); path.moveTo(.8f, -11f); path.lineTo(5.5f, -12.5f); path.lineTo(5.5f, -6.5f); path.lineTo(.8f, -7.5f); path.close(); c.drawPath(path, p)
            c.restore()
        }
        // kepala
        p.color = skin; rf.set(-7.2f, -31f, 7.2f, -17f); c.drawOval(rf, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = .8f; p.color = shade(skin, .6f); c.drawOval(rf, p); p.style = Paint.Style.FILL
        if (dir == 3) { p.color = hair; rf.set(-7.8f, -32f, 7.8f, -16.5f); c.drawOval(rf, p); p.color = shade(hair, 1.2f); rf.set(-4f, -29f, 2f, -25f); c.drawOval(rf, p) }
        else {
            p.color = hair; rf.set(-8f, -32.6f, 8f, -23f); c.drawOval(rf, p)
            if (side) { p.color = hair; rf.set(-8.4f, -29f, -1f, -17f); c.drawOval(rf, p) } else { c.drawRect(-8f, -28f, -5f, -22f, p); c.drawRect(5f, -28f, 8f, -22f, p) }
            p.color = shade(hair, 1.25f); rf.set(-4.5f, -31f, 1f, -28f); c.drawOval(rf, p)
            // mata
            p.color = 0xFF1C1430.toInt()
            if (side) { rf.set(2.4f, -25f, 4.6f, -20.6f); c.drawOval(rf, p); p.color = 0xFFFFFFFF.toInt(); c.drawCircle(3.9f, -24f, .7f, p) }
            else { rf.set(-4.6f, -25f, -2.2f, -20.6f); c.drawOval(rf, p); rf.set(2.2f, -25f, 4.6f, -20.6f); c.drawOval(rf, p); p.color = 0xFFFFFFFF.toInt(); c.drawCircle(-3.6f, -24f, .75f, p); c.drawCircle(3.6f, -24f, .75f, p) }
            p.color = argb(90, 255, 110, 130); if (!side) { c.drawCircle(-5.2f, -19.5f, 1.3f, p); c.drawCircle(5.2f, -19.5f, 1.3f, p) } else c.drawCircle(4.8f, -19.6f, 1.2f, p)
        }
        c.restore()
    }

    // ---------------------------------------------------------------- MOB (port dari versi web, satuan 16/petak)
    private fun ln(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, col: Int) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.color = col; c.drawLine(x1, y1, x2, y2, p); p.style = Paint.Style.FILL }
    private fun poly(c: Canvas, col: Int, vararg v: Float) { path.reset(); path.moveTo(v[0], v[1]); var i = 2; while (i < v.size) { path.lineTo(v[i], v[i + 1]); i += 2 }; path.close(); p.shader = null; p.style = Paint.Style.FILL; p.color = col; c.drawPath(path, p) }
    private fun glow(c: Canvas, x: Float, y: Float, r: Float, col: Int, a: Float) {
        p.style = Paint.Style.FILL; p.shader = RadialGradient(x, y, r, (col and 0xFFFFFF) or ((255 * a).toInt().coerceIn(0, 255) shl 24), col and 0xFFFFFF, Shader.TileMode.CLAMP); c.drawCircle(x, y, r, p); p.shader = null
    }
    private fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, col: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = col; c.drawRect(l, t, r, b, p) }
    private fun outline(c: Canvas, col: Int, w: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = col }

    fun mob(c: Canvas, m: Mob) {
        p.style = Paint.Style.FILL; p.shader = null
        when (m.kind) {
            MobKind.SLIME -> {
                val hv = m.hopv.toFloat(); val sq = 1f - .1f * sin(m.t * 5).toFloat() + hv * .22f; val sx = 2f - sq
                c.save(); c.translate(0f, -hv * 7); c.scale(sx, sq)
                path.reset(); path.moveTo(-7f, 0f); path.cubicTo(-8.5f, -8f, -4.5f, -11.5f, 0f, -11.5f); path.cubicTo(4.5f, -11.5f, 8.5f, -8f, 7f, 0f); path.close()
                p.shader = LinearGradient(0f, -11f, 0f, 0f, intArrayOf(0xFFC6F58A.toInt(), 0xFF58C84E.toInt(), 0xFF2B8C3A.toInt()), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP); c.drawPath(path, p); p.shader = null
                outline(c, 0xFF1D5A2C.toInt(), .8f); c.drawPath(path, p); p.style = Paint.Style.FILL
                p.color = argb(70, 20, 90, 40); rf.set(-5.2f, -5.6f, 5.2f, -.8f); c.drawOval(rf, p)
                p.color = argb(130, 40, 120, 60); c.drawCircle(1.6f, -5.4f, 1.6f, p)
                p.color = argb(190, 255, 255, 255); rf.set(-5.4f, -9.9f, -.6f, -7.3f); c.drawOval(rf, p)
                p.color = 0xFF10261A.toInt(); rf.set(-3.65f, -7.3f, -1.15f, -3.9f); c.drawOval(rf, p); rf.set(1.15f, -7.3f, 3.65f, -3.9f); c.drawOval(rf, p)
                p.color = 0xFFFFFFFF.toInt(); c.drawCircle(-2f, -6.2f, .5f, p); c.drawCircle(2.8f, -6.2f, .5f, p)
                c.restore()
            }
            MobKind.BOAR -> {
                c.save(); c.scale(m.face.toFloat(), 1f)
                val ch = m.st == "charge"; val wd = m.st == "wind"
                val sw = (sin(m.t * (if (ch) 26 else 12)) * (if (m.st == "idle") 1 else 2)).toFloat()
                if (wd) c.translate(0f, (-.8 * sin(m.t * 40)).toFloat())
                ln(c, -6f, -4f, -6f + sw * .7f, 0f, 2.1f, 0xFF4A2A12.toInt()); ln(c, -2.4f, -4f, -2.4f - sw * .7f, 0f, 2.1f, 0xFF4A2A12.toInt()); ln(c, 3.4f, -4f, 3.4f + sw * .7f, 0f, 2.1f, 0xFF4A2A12.toInt()); ln(c, 7f, -4f, 7f - sw * .7f, 0f, 2.1f, 0xFF4A2A12.toInt())
                rf.set(-10.4f, -14.4f, 10.4f, -1.6f)
                p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -14f, 0f, -2f, intArrayOf(0xFFA8744A.toInt(), 0xFF7A4A26.toInt(), 0xFF52301A.toInt()), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF2E170A.toInt(), .8f); c.drawOval(rf, p)
                poly(c, 0xFF3A2010.toInt(), -8f, -12f, -6f, -16f, -4f, -13f, -1.6f, -17f, .6f, -13.4f, 3f, -16.4f, 4.6f, -12.6f)
                ln(c, -10f, -9f, -12.6f, -11.4f, 1.3f, 0xFF5A3418.toInt())
                rf.set(3.8f, -12.1f, 14.2f, -3.1f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -12f, 0f, -3f, 0xFFB4804F.toInt(), 0xFF7A4A26.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF2E170A.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFFE29A88.toInt(); rf.set(10.8f, -8.9f, 16f, -4.3f); c.drawOval(rf, p)
                p.color = 0xFF5A2A22.toInt(); c.drawCircle(13.8f, -7.2f, .5f, p); c.drawCircle(14.4f, -5.8f, .4f, p)
                poly(c, 0xFFFFF7DE.toInt(), 11f, -5f, 12.8f, -5.6f, 13.6f, -9.4f); poly(c, 0xFFFFF7DE.toInt(), 9.6f, -4.6f, 11.2f, -4.8f, 10.6f, -8f)
                p.color = 0xFF6A3C1E.toInt(); rf.set(5.1f, -14f, 8.1f, -9.6f); c.drawOval(rf, p)
                if (ch || wd) glow(c, 9.6f, -9f, 5f, 0xFFFF4646.toInt(), .6f)
                p.color = if (ch) 0xFFFF3B3B.toInt() else 0xFF1C0F08.toInt(); c.drawCircle(9.6f, -9f, 1f, p)
                c.restore()
            }
            MobKind.WOLF -> {
                c.save(); c.scale(m.face.toFloat(), 1f)
                val sp = if (m.st == "idle") 1.0 else 2.4; val sw = (sin(m.t * (if (m.st == "lunge") 24 else 13)) * sp).toFloat(); val lg = if (m.st == "lunge") 3f else 0f
                ln(c, -11f, -10f, -18f, -14f + (sin(m.t * 6) * 1.4).toFloat(), 2.6f, 0xFF6A7390.toInt()); ln(c, -16.6f, -13.4f, -18.4f, -14.6f, 1.6f, 0xFFC3CADA.toInt())
                for (a in arrayOf(floatArrayOf(-7f, sw), floatArrayOf(-3f, -sw), floatArrayOf(4f, -sw), floatArrayOf(8f, sw))) ln(c, a[0], -5f, a[0] + a[1] * .8f + (if (a[0] > 0) lg else -lg), 0f, 1.8f, 0xFF555E78.toInt())
                rf.set(-10.6f, -14.4f, 10.6f, -4.4f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -14f, 0f, -4f, intArrayOf(0xFFA1AAC0.toInt(), 0xFF7C86A0.toInt(), 0xFF566079.toInt()), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF2C3350.toInt(), .8f); c.drawOval(rf, p)
                poly(c, 0xFF4C5572.toInt(), -8f, -13f, -5f, -16f, -2f, -13.4f, 1f, -16.4f, 3.6f, -13f)
                p.style = Paint.Style.FILL; p.color = 0xFFD5DAE8.toInt(); rf.set(-.4f, -9f, 8.4f, -4.6f); c.drawOval(rf, p)
                rf.set(5.4f, -15.2f, 14.6f, -7.6f); p.shader = LinearGradient(0f, -15f, 0f, -8f, 0xFFAAB3C8.toInt(), 0xFF7C86A0.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF2C3350.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                poly(c, 0xFF9099B2.toInt(), 13f, -12.8f, 19f, -10.4f, 13.4f, -8.8f); p.color = 0xFF10131F.toInt(); c.drawCircle(18.6f, -10.6f, .9f, p)
                poly(c, 0xFF6A7390.toInt(), 8f, -14f, 9f, -19f, 11.4f, -14.2f); poly(c, 0xFFD79AA8.toInt(), 8.8f, -14.4f, 9.2f, -17.4f, 10.6f, -14.4f)
                glow(c, 11.4f, -12.4f, 5f, 0xFFFFDC50.toInt(), .7f); p.color = 0xFFFFE060.toInt(); rf.set(10.1f, -13.3f, 12.7f, -11.5f); c.drawOval(rf, p)
                if (m.st == "wind" || m.st == "lunge") { poly(c, 0xFFFFFFFF.toInt(), 14.6f, -9.4f, 15.4f, -7.6f, 16.2f, -9.4f); poly(c, 0xFFFFFFFF.toInt(), 16.6f, -9.6f, 17.4f, -7.8f, 18.2f, -9.6f) }
                c.restore()
            }
            MobKind.COW -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val sw = (sin(m.t * (if (m.panic > 0) 18 else 7)) * (if (m.st == "idle" && m.panic <= 0 && m.wait > 1.0) .3 else 1.6)).toFloat()
                for (a in arrayOf(floatArrayOf(-7f, sw), floatArrayOf(-3f, -sw), floatArrayOf(4f, -sw), floatArrayOf(8f, sw))) ln(c, a[0], -5f, a[0] + a[1] * .6f, 0f, 2.4f, 0xFF3A2A22.toInt())
                rf.set(-11f, -15f, 11f, -4.2f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -15f, 0f, -4f, 0xFFFFFFFF.toInt(), 0xFFD4D8E6.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF3A3A4E.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFF4A3426.toInt(); rf.set(-8f, -14f, -2f, -9f); c.drawOval(rf, p); rf.set(2f, -11.5f, 8f, -6.5f); c.drawOval(rf, p)
                p.color = 0xFFF2A0B0.toInt(); rf.set(-6f, -6.8f, -2f, -3.8f); c.drawOval(rf, p)
                p.color = 0xFFFFFFFF.toInt(); rf.set(7f, -15.5f, 15f, -8.5f); c.drawOval(rf, p); outline(c, 0xFF3A3A4E.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFFF2A0B0.toInt(); rf.set(11.5f, -12.2f, 16.2f, -8.4f); c.drawOval(rf, p); poly(c, 0xFFEADFC4.toInt(), 8.4f, -15f, 8f, -18f, 10f, -15.6f); poly(c, 0xFFEADFC4.toInt(), 12f, -15.4f, 13.4f, -18f, 14f, -15f)
                p.color = 0xFF1C1430.toInt(); c.drawCircle(10.8f, -12f, .9f, p); ln(c, -11f, -12f, -13.4f, -8f, 1.2f, 0xFF3A2A22.toInt())
                c.restore()
            }
            MobKind.PIG -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val sw = (sin(m.t * (if (m.panic > 0) 20 else 8)) * 1.4).toFloat()
                for (a in arrayOf(floatArrayOf(-5f, sw), floatArrayOf(-2f, -sw), floatArrayOf(3f, -sw), floatArrayOf(6f, sw))) ln(c, a[0], -3.6f, a[0] + a[1] * .5f, 0f, 2.2f, 0xFFD87A92.toInt())
                rf.set(-9f, -12f, 9f, -3.4f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -12f, 0f, -3f, 0xFFFFB3C4.toInt(), 0xFFEC8CA6.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF9A3A58.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.color = 0xFFEC8CA6.toInt(); path.reset(); path.moveTo(-9f, -9f); path.quadTo(-12f, -12f, -10f, -13f); path.quadTo(-8f, -11f, -11f, -10f); c.drawPath(path, p); p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, -13f, 0f, -5f, 0xFFFFC0CE.toInt(), 0xFFEC8CA6.toInt(), Shader.TileMode.CLAMP); rf.set(4.5f, -13f, 13f, -5f); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF9A3A58.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFFD8708C.toInt(); rf.set(10.5f, -10.5f, 15f, -6.3f); c.drawOval(rf, p); p.color = 0xFF7A2A44.toInt(); c.drawCircle(12.2f, -8.4f, .6f, p); c.drawCircle(13.8f, -8.4f, .6f, p)
                poly(c, 0xFFEC8CA6.toInt(), 5.6f, -12.6f, 6f, -15.4f, 8.6f, -13f); p.color = 0xFF1C1430.toInt(); c.drawCircle(8.4f, -10f, .9f, p)
                c.restore()
            }
            MobKind.SHEEP -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val sw = (sin(m.t * (if (m.panic > 0) 18 else 7)) * 1.4).toFloat()
                for (a in arrayOf(floatArrayOf(-5f, sw), floatArrayOf(-1.5f, -sw), floatArrayOf(3f, -sw), floatArrayOf(6.5f, sw))) ln(c, a[0], -5f, a[0] + a[1] * .5f, 0f, 1.8f, 0xFF3A3A48.toInt())
                p.style = Paint.Style.FILL
                for (pt in arrayOf(floatArrayOf(-6f, -9f, 5.2f), floatArrayOf(0f, -11f, 5.6f), floatArrayOf(6f, -9f, 5.2f), floatArrayOf(-3f, -7f, 5f), floatArrayOf(3f, -7f, 5f))) { p.color = 0xFFE6E8F2.toInt(); c.drawCircle(pt[0], pt[1] + .8f, pt[2], p) }
                for (pt in arrayOf(floatArrayOf(-6f, -9f, 5.2f), floatArrayOf(0f, -11f, 5.6f), floatArrayOf(6f, -9f, 5.2f), floatArrayOf(-3f, -7f, 5f), floatArrayOf(3f, -7f, 5f))) { p.color = 0xFFFFFFFF.toInt(); c.drawCircle(pt[0] - .5f, pt[1], pt[2] - 1f, p) }
                p.color = 0xFF4A4658.toInt(); rf.set(8.5f, -12.5f, 14.5f, -6f); c.drawOval(rf, p); p.color = 0xFFFFFFFF.toInt(); c.drawCircle(10f, -13.2f, 2.4f, p)
                p.color = 0xFFF2F2FA.toInt(); c.drawCircle(11f, -10f, .8f, p); p.color = 0xFF1C1430.toInt(); c.drawCircle(11.6f, -9.9f, .6f, p)
                c.restore()
            }
            MobKind.CHICKEN -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val bob = (sin(m.t * (if (m.panic > 0) 22 else 9)) * .8).toFloat()
                ln(c, -1f, -3f, -1.6f, 0f, 1f, 0xFFF2B53A.toInt()); ln(c, 2f, -3f, 2.4f, 0f, 1f, 0xFFF2B53A.toInt())
                c.translate(0f, bob * .4f)
                poly(c, 0xFFE8E8F2.toInt(), -5f, -9f, -9f, -12f, -7f, -6f); poly(c, 0xFFFFFFFF.toInt(), -5f, -8f, -8.6f, -10.4f, -6.4f, -6f)
                rf.set(-5.5f, -9f, 4.5f, -2.6f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -9f, 0f, -3f, 0xFFFFFFFF.toInt(), 0xFFD9DCEA.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF8A8CA0.toInt(), .6f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFFEBEDF6.toInt(); rf.set(-3.4f, -7f, 2f, -4f); c.drawOval(rf, p)
                p.color = 0xFFFFFFFF.toInt(); c.drawCircle(4f, -9.6f, 2.8f, p); p.color = 0xFFE23A4A.toInt(); rf.set(2.6f, -13.2f, 5.6f, -10.6f); c.drawOval(rf, p); c.drawCircle(4.2f, -7f, .9f, p)
                poly(c, 0xFFF29A2E.toInt(), 6.4f, -10.2f, 9f, -9.4f, 6.4f, -8.4f); p.color = 0xFF1C1430.toInt(); c.drawCircle(4.8f, -9.9f, .55f, p)
                c.restore()
            }
            MobKind.ZOMBIE -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val sw = (sin(m.t * 7) * 2.4).toFloat(); val wd = m.st == "wind"
                ln(c, -2f, -9f, -2f + sw * .5f, 0f, 3.2f, 0xFF2E2F5A.toInt()); ln(c, 2.4f, -9f, 2.4f - sw * .5f, 0f, 3.2f, 0xFF2E2F5A.toInt())
                rf.set(-5.5f, -20f, 5.5f, -8.4f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -20f, 0f, -8f, 0xFF3FA6A0.toInt(), 0xFF1F6E78.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(rf, 3f, 3f, p); p.shader = null
                p.color = 0xFF174E58.toInt(); poly(c, 0xFF174E58.toInt(), -5.5f, -9f, -3.5f, -7f, -1.5f, -9.2f, .5f, -7.2f, 2.5f, -9.2f, 4.5f, -7f, 5.5f, -9f, 5.5f, -8.4f, -5.5f, -8.4f)
                val ay = if (wd) -26f else -17f; ln(c, 3f, -18f, 11f, ay + 1f, 3f, 0xFF6BB86A.toInt()); ln(c, 1f, -17f, 9f, ay + 4.4f, 3f, 0xFF5AA25A.toInt())
                rf.set(-6.2f, -31f, 6.2f, -19.4f); p.shader = LinearGradient(0f, -31f, 0f, -19f, 0xFF8FD27E.toInt(), 0xFF5AA25A.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(rf, 4f, 4f, p); p.shader = null
                outline(c, 0xFF2A5A34.toInt(), .8f); c.drawRoundRect(rf, 4f, 4f, p); p.style = Paint.Style.FILL
                poly(c, 0xFF2A2236.toInt(), -6.4f, -29f, -3f, -33f, 1f, -30.6f, 4f, -33f, 6.4f, -28f, 6.4f, -26f, -6.4f, -26f)
                p.color = 0xFFF4F7C2.toInt(); rf.set(1.4f, -26f, 4.8f, -22.6f); c.drawOval(rf, p); rf.set(-3.6f, -26f, -.4f, -22.6f); c.drawOval(rf, p); p.color = 0xFF1C1430.toInt(); c.drawCircle(3.6f, -24.2f, .9f, p); c.drawCircle(-1.6f, -24.2f, .9f, p)
                p.color = 0xFF2A1E2C.toInt(); rf.set(-.5f, -22.6f, 4f, -20.6f); c.drawOval(rf, p)
                c.restore()
            }
            MobKind.SKELETON -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val sw = (sin(m.t * 7) * 2.2).toFloat(); val wd = m.st == "wind"; val bone = 0xFFEDE6D2.toInt()
                ln(c, -1.6f, -9f, -1.6f + sw * .5f, 0f, 1.8f, bone); ln(c, 2f, -9f, 2f - sw * .5f, 0f, 1.8f, bone)
                ln(c, 0f, -20f, 0f, -9f, 2.2f, bone); for (i in 0 until 4) ln(c, -4.4f, -18f + i * 2.6f, 4.4f, -18f + i * 2.6f, 1.5f, bone); box(c, -2.5f, -10.4f, 2.5f, -8.4f, bone)
                ln(c, 4f, -18f, 10f, -17.4f, 1.6f, bone); ln(c, -1f, -17f, 5f, -15.2f, 1.6f, bone)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.color = 0xFF9A6B3A.toInt(); rf.set(8.2f, -24f, 14.6f, -10.5f); c.drawArc(rf, -80f, 160f, false, p)
                p.strokeWidth = .6f; p.color = 0xFFE8E8F0.toInt(); val sx0 = if (wd) 8.6f else 11.2f; c.drawLine(11.4f, -23.4f, sx0, -17.4f, p); c.drawLine(11.4f, -11f, sx0, -17.4f, p)
                if (wd) { p.strokeWidth = 1.1f; p.color = 0xFFFFC84A.toInt(); c.drawLine(sx0, -17.4f, 16f, -17.4f, p) }
                p.style = Paint.Style.FILL
                rf.set(-5.8f, -30f, 5.8f, -19.4f); p.shader = LinearGradient(0f, -30f, 0f, -19f, 0xFFFFFFF4.toInt(), 0xFFDCD2B6.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(rf, 4f, 4f, p); p.shader = null
                outline(c, 0xFF7A7260.toInt(), .8f); c.drawRoundRect(rf, 4f, 4f, p); p.style = Paint.Style.FILL
                p.color = 0xFF1C1430.toInt(); rf.set(1f, -26.4f, 4.6f, -22.6f); c.drawOval(rf, p); rf.set(-3.6f, -26.4f, -.2f, -22.6f); c.drawOval(rf, p)
                p.color = 0xFF4A6AFF.toInt(); c.drawCircle(3f, -24.6f, .6f, p); c.drawCircle(-1.9f, -24.6f, .6f, p); p.color = 0xFF1C1430.toInt(); for (i in 0 until 3) c.drawRect(-2.6f + i * 2.2f, -21.6f, -2.0f + i * 2.2f, -20.2f, p)
                c.restore()
            }
            MobKind.SPIDER -> {
                c.save(); c.scale(m.face.toFloat(), 1f); val lg = if (m.st == "idle") 1.0 else 2.6; val lunge = m.st == "lunge"
                for (i in 0 until 4) { val ph = m.t * (if (m.st == "idle") 5 else 14) + i; val l = (sin(ph) * lg).toFloat(); val bx = -4.5f + i * 3.2f
                    ln(c, bx, -5.5f, bx - 4f + l, 0f, 1.3f, 0xFF2B1F3E.toInt()); ln(c, bx + 1f, -5.5f, bx + 6f - l, -.6f, 1.3f, 0xFF2B1F3E.toInt()); ln(c, bx, -6f, bx - 3f, -9f, 1.1f, 0xFF3A2C52.toInt()) }
                rf.set(-8f, -11.4f, 1.8f, -3.8f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -11f, 0f, -4f, 0xFF6A4A92.toInt(), 0xFF2B1F3E.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF1A1228.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFF8A66B8.toInt(); rf.set(-5.4f, -10.4f, -1.4f, -8.6f); c.drawOval(rf, p)
                rf.set(.4f, -10.8f, 8f, -4.2f); p.shader = LinearGradient(0f, -11f, 0f, -4f, 0xFF4A3470.toInt(), 0xFF2B1F3E.toInt(), Shader.TileMode.CLAMP); c.drawOval(rf, p); p.shader = null
                outline(c, 0xFF1A1228.toInt(), .8f); c.drawOval(rf, p); p.style = Paint.Style.FILL
                p.color = 0xFFFF3A4A.toInt(); for (pt in arrayOf(floatArrayOf(5.4f, -8.6f), floatArrayOf(6.8f, -7.6f), floatArrayOf(4.4f, -7.4f))) c.drawCircle(pt[0], pt[1], .75f, p)
                glow(c, 5.6f, -8f, 4f, 0xFFFF3A4A.toInt(), .45f); if (lunge || m.st == "wind") { poly(c, 0xFFF4F4FF.toInt(), 6.6f, -5.4f, 7.2f, -3.4f, 7.8f, -5.4f) }
                c.restore()
            }
            MobKind.BLASTER -> {
                val fuse = m.st == "fuse"; val pulse = if (fuse) 1f + .12f * sin(m.t * 30).toFloat() + (1.4f - m.w.toFloat()).coerceIn(0f, 1.4f) * .18f else 1f
                val sw = (sin(m.t * 8) * 1.2).toFloat()
                ln(c, -4f, -5f, -4f + sw * .5f, 0f, 2.6f, 0xFF3C6A34.toInt()); ln(c, 4f, -5f, 4f - sw * .5f, 0f, 2.6f, 0xFF3C6A34.toInt())
                c.save(); c.translate(0f, -2f); c.scale(pulse, pulse); c.translate(0f, 2f)
                rf.set(-7.8f, -22f, 7.8f, -3.6f); p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, -22f, 0f, -4f, intArrayOf(0xFF8FD65A.toInt(), 0xFF4E9A3A.toInt(), 0xFF2E6A2A.toInt()), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP); c.drawRoundRect(rf, 7f, 7f, p); p.shader = null
                outline(c, 0xFF1E4A1E.toInt(), .8f); c.drawRoundRect(rf, 7f, 7f, p); p.style = Paint.Style.FILL
                p.color = argb(150, 30, 90, 30); for (pt in arrayOf(floatArrayOf(-4f, -9f, 2f), floatArrayOf(3f, -6f, 1.8f), floatArrayOf(-1f, -13f, 1.6f), floatArrayOf(4f, -16f, 1.8f), floatArrayOf(-5f, -17f, 1.5f))) c.drawCircle(pt[0], pt[1], pt[2], p)
                p.color = argb(120, 190, 255, 140); c.drawCircle(-3f, -19f, 1.6f, p)
                glow(c, -3f, -14f, 5f, 0xFFFFE23A.toInt(), if (fuse) .9f else .5f); glow(c, 3f, -14f, 5f, 0xFFFFE23A.toInt(), if (fuse) .9f else .5f)
                p.color = 0xFFFFF27A.toInt(); rf.set(-5.2f, -16f, -1.2f, -11.6f); c.drawOval(rf, p); rf.set(1.2f, -16f, 5.2f, -11.6f); c.drawOval(rf, p); p.color = 0xFF2A2200.toInt(); c.drawCircle(-3.2f, -13.6f, 1.1f, p); c.drawCircle(3.2f, -13.6f, 1.1f, p)
                ln(c, 0f, -22f, 1.4f, -26f, 1.2f, 0xFF6A5A3A.toInt()); val sp = (sin(m.t * 25) * .6).toFloat(); glow(c, 1.6f, -27f, if (fuse) 6f else 3.2f, 0xFFFF9A3C.toInt(), .9f); p.color = 0xFFFFE08A.toInt(); c.drawCircle(1.6f + sp, -27.2f, if (fuse) 1.6f else 1f, p)
                if (fuse && ((m.t * 14).toInt() % 2 == 0)) { p.color = argb(150, 255, 255, 255); rf.set(-7.8f, -22f, 7.8f, -3.6f); c.drawRoundRect(rf, 7f, 7f, p) }
                c.restore()
            }
            MobKind.GOLEM -> {
                val wd = m.st == "wind"; val sh = if (wd) (sin(m.t * 50) * .7).toFloat() else 0f; val wk = if (m.st == "idle") 0f else (sin(m.t * 6) * 1.2).toFloat()
                val ar = if (wd) -9f * (1f - (Math.max(0.0, m.w) / .95).toFloat()) - 3f else 0f
                c.save(); c.translate(sh, 0f)
                fun stone(x: Float, y: Float, w: Float, h: Float, r: Float) {
                    rf.set(x, y, x + w, y + h); p.style = Paint.Style.FILL; p.shader = LinearGradient(x, y, x + w, y + h, 0xFFBCC2D6.toInt(), 0xFF6D7490.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(rf, r, r, p); p.shader = null
                    outline(c, 0xFF3C4260.toInt(), .7f); c.drawRoundRect(rf, r, r, p); p.style = Paint.Style.FILL
                }
                stone(-7f, -6f + wk * .5f, 5.4f, 6f, 1.5f); stone(1.6f, -6f - wk * .5f, 5.4f, 6f, 1.5f)
                stone(-8.4f, -21f, 16.8f, 15f, 4f)
                stone(-13.4f, -21f + ar * .4f, 5.6f, 7f, 2f); stone(7.8f, -21f + ar * .4f, 5.6f, 7f, 2f)
                stone(-14f, -14f + ar, 4.8f, 11f, 2f); stone(9.2f, -14f + ar, 4.8f, 11f, 2f)
                stone(-5.2f, -28f, 10.4f, 8.4f, 3f)
                p.color = argb(150, 90, 150, 80); rf.set(-6.4f, -17.2f, -1.6f, -14.8f); c.drawOval(rf, p); rf.set(3f, -25f, 7f, -23f); c.drawOval(rf, p)
                ln(c, 3f, -20f, 5f, -16f, .6f, argb(180, 30, 36, 60)); ln(c, -5f, -9f, -3f, -12f, .6f, argb(180, 30, 36, 60))
                val pl = (.55 + .45 * sin(m.t * 3.5) + (if (wd) .5 else 0.0)).toFloat()
                glow(c, 0f, -14f, 8f, 0xFF5AE6FF.toInt(), .5f * pl); poly(c, 0xFF7FF3FF.toInt(), 0f, -17.6f, 2.4f, -14f, 0f, -10.6f, -2.4f, -14f); poly(c, 0xFFD8FFFF.toInt(), 0f, -17.6f, 2.4f, -14f, 0f, -14f)
                p.color = if (wd) 0xFFFF6A6A.toInt() else 0xFF7FF3FF.toInt(); rf.set(-3.5f, -24.8f, -.9f, -24f); c.drawOval(rf, p); rf.set(.9f, -24.8f, 3.5f, -24f); c.drawOval(rf, p)
                c.restore()
            }
        }
    }

    /** Panah kerangka. Satuan 16/petak, ujung di (0,0) menghadap arah (dx,dy). */
    fun arrow(c: Canvas, dx: Float, dy: Float) {
        val l = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(.01f); val ux = dx / l; val uy = dy / l
        ln(c, -ux * 9f, -uy * 9f, 0f, 0f, 1.3f, 0xFFD8C8A0.toInt()); poly(c, 0xFFE8E8F4.toInt(), ux * 2.5f, uy * 2.5f, -uy * 1.8f - ux * 1f, ux * 1.8f - uy * 1f, uy * 1.8f - ux * 1f, -ux * 1.8f - uy * 1f)
        ln(c, -ux * 9f, -uy * 9f, -ux * 11f - uy * 1.8f, -uy * 11f + ux * 1.8f, 1f, 0xFFFF6A86.toInt()); ln(c, -ux * 9f, -uy * 9f, -ux * 11f + uy * 1.8f, -uy * 11f - ux * 1.8f, 1f, 0xFFFF6A86.toInt())
    }

    /** Nyala obor (animasi). Satuan 16/petak, dasar nyala di (0,0). */
    fun flame(c: Canvas, t: Double, scale: Float = 1f) {
        val f = (sin(t * 11) * .5 + .5).toFloat(); val h = (7f + f * 2f) * scale
        glow(c, 0f, -h * .6f, 18f * scale, 0xFFFFA83C.toInt(), .38f + .12f * f)
        path.reset(); path.moveTo(0f, -h); path.quadTo(3.4f * scale, -h * .45f, 0f, 0f); path.quadTo(-3.4f * scale, -h * .45f, 0f, -h); p.shader = null; p.style = Paint.Style.FILL; p.color = 0xFFFF8A2E.toInt(); c.drawPath(path, p)
        path.reset(); path.moveTo(0f, -h * .72f); path.quadTo(1.8f * scale, -h * .35f, 0f, 0f); path.quadTo(-1.8f * scale, -h * .35f, 0f, -h * .72f); p.color = 0xFFFFE08A.toInt(); c.drawPath(path, p)
    }

    /** Kristal Daxia (penanda awal dunia), beranimasi. Satuan lokal 16/petak, jangkar di dasar. */
    fun crystal(c: Canvas, t: Double) {
        val pulse = (.65 + .35 * sin(t * 2.2)).toFloat()
        p.style = Paint.Style.FILL; p.shader = null
        p.color = argb(70, 0, 0, 0); rf.set(-12f, -3f, 12f, 3f); c.drawOval(rf, p)
        p.color = 0xFF6D7490.toInt(); rf.set(-10f, -8f, 10f, -1f); c.drawRoundRect(rf, 2.5f, 2.5f, p); p.color = 0xFF9AA2BC.toInt(); rf.set(-8f, -11f, 8f, -6f); c.drawRoundRect(rf, 2.5f, 2.5f, p)
        val by = -10f - (sin(t * 1.6) * 1.6).toFloat()
        glow(c, 0f, by - 14f, 26f, 0xFFFFC84A.toInt(), .45f * pulse)
        poly(c, 0xFFFFF1B0.toInt(), 0f, by - 32f, -9f, by - 15f, 0f, by - 14f)
        poly(c, 0xFFFFD45E.toInt(), 0f, by - 32f, 0f, by - 14f, 9f, by - 15f)
        poly(c, 0xFFF0A020.toInt(), -9f, by - 15f, 0f, by - 14f, 0f, by + 2f)
        poly(c, 0xFFC06A10.toInt(), 9f, by - 15f, 0f, by - 14f, 0f, by + 2f)
        poly(c, argb(190, 255, 255, 255), -6.5f, by - 20f, -3f, by - 26f, -1.6f, by - 17f)
        outline(c, 0xFF7A3A08.toInt(), .9f); path.reset(); path.moveTo(0f, by - 32f); path.lineTo(9f, by - 15f); path.lineTo(0f, by + 2f); path.lineTo(-9f, by - 15f); path.close(); c.drawPath(path, p); p.style = Paint.Style.FILL
    }
}
