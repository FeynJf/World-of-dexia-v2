package com.feynjf.daxia.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.feynjf.daxia.game.G
import com.feynjf.daxia.game.Items
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class UBtn(val id: String, val label: String, val r: RectF, val style: Int = 0, val icon: String? = null, var enabled: Boolean = true, var badge: Boolean = false)

object Style { const val GLASS = 0; const val GOLD = 1; const val PURPLE = 2; const val RED = 3; const val ROUND = 4; const val TEAL = 5 }

/** Palet "Neon Gamer": dasar gelap kebiruan + aksen neon; emas hanya untuk aksi utama dan barang berharga. */
object Pal {
    const val BG0 = 0xFF070914.toInt(); const val BG1 = 0xFF0E1226.toInt(); const val BG2 = 0xFF161B3A.toInt()
    const val CYAN = 0xFF27E5FF.toInt(); const val VIOLET = 0xFF8B5CFF.toInt(); const val MAGENTA = 0xFFFF4FD8.toInt()
    const val AMBER = 0xFFFFB84A.toInt(); const val GREEN = 0xFF4DFFA6.toInt(); const val RED = 0xFFFF4D6A.toInt()
    const val TEXT = 0xFFEAF0FF.toInt(); const val MUTED = 0xFF8F9BC4.toInt()
    val rarity = intArrayOf(0xFF5B6694.toInt(), 0xFF27E5FF.toInt(), 0xFFB07AFF.toInt())
}

/**
 * Pembantu gambar UI. Panel, tombol, dan slot digambar SEKALI ke bitmap lalu dipakai ulang tiap frame
 * (menghindari pembuatan gradien/shader setiap frame yang membuat HP lemah tersendat).
 */
class Ui(val dens: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val q = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    val rf = RectF()
    private val blit = Paint().apply { isFilterBitmap = true }
    private val cache = HashMap<String, Bitmap>()
    private val srcR = Rect()
    fun d(x: Float) = x * dens
    fun clearCache() { cache.clear() }

    private fun cached(key: String, w: Int, h: Int, draw: (Canvas) -> Unit): Bitmap {
        cache[key]?.let { return it }
        if (cache.size > 160) cache.clear()
        val bm = Bitmap.createBitmap(Math.max(2, w), Math.max(2, h), Bitmap.Config.ARGB_8888)
        draw(Canvas(bm)); cache[key] = bm; return bm
    }
    private fun blitCached(c: Canvas, bm: Bitmap, l: Float, t: Float, pad: Int) {
        val x = Math.round(l).toFloat() - pad; val y = Math.round(t).toFloat() - pad
        rf.set(x, y, x + bm.width, y + bm.height); srcR.set(0, 0, bm.width, bm.height); c.drawBitmap(bm, srcR, rf, blit)
    }

    // ------------------------------------------------------------ teks
    fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT, bold: Boolean = true, shadow: Boolean = true, serif: Boolean = false, spacing: Float = 0f) {
        p.shader = null; p.style = Paint.Style.FILL; p.textSize = size; p.color = color; p.textAlign = align; p.letterSpacing = spacing
        p.typeface = if (serif) Typeface.create(Typeface.SERIF, Typeface.BOLD) else if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        if (shadow && size > d(15f)) p.setShadowLayer(size * .08f, 0f, size * .06f, 0xAA000000.toInt()) else p.clearShadowLayer()
        c.drawText(s, x, y, p); p.clearShadowLayer(); p.letterSpacing = 0f; p.typeface = Typeface.DEFAULT
    }
    fun textW(s: String, size: Float, bold: Boolean = true): Float { p.textSize = size; p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT; p.letterSpacing = 0f; return p.measureText(s) }

    // ------------------------------------------------------------ bentuk potong-sudut
    private fun chamfer(r: RectF, cut: Float, out: Path) {
        out.reset(); out.moveTo(r.left + cut, r.top); out.lineTo(r.right - cut, r.top); out.lineTo(r.right, r.top + cut); out.lineTo(r.right, r.bottom - cut)
        out.lineTo(r.right - cut, r.bottom); out.lineTo(r.left + cut, r.bottom); out.lineTo(r.left, r.bottom - cut); out.lineTo(r.left, r.top + cut); out.close()
    }
    private fun glowPath(cv: Canvas, pa: Path, col: Int, w: Float) {
        q.shader = null; q.style = Paint.Style.STROKE; q.strokeJoin = Paint.Join.ROUND
        for (i in 3 downTo 1) { q.strokeWidth = w * i / 1.5f; q.color = (col and 0xFFFFFF) or ((10 + (4 - i) * 9) shl 24); cv.drawPath(pa, q) }
        q.style = Paint.Style.FILL
    }

    /** Panel kaca gelap dengan tepi neon gradien, aksen sudut, dan garis pemindai halus. */
    fun panel(c: Canvas, r: RectF, rad: Float, a: Int = 225, gold: Boolean = true) {
        val w = r.width().toInt(); val h = r.height().toInt(); val pad = d(10f).toInt(); val cut = Math.min(d(14f), rad * .9f + d(4f))
        val bm = cached("P$w,$h,$a,$cut", w + pad * 2, h + pad * 2) { cv ->
            val rr = RectF(pad.toFloat(), pad.toFloat(), pad + w.toFloat(), pad + h.toFloat()); val pa = Path(); chamfer(rr, cut, pa)
            glowPath(cv, pa, Pal.VIOLET, d(2.2f))
            q.shader = LinearGradient(0f, rr.top, 0f, rr.bottom, intArrayOf(argb(a, 24, 30, 66), argb(a, 12, 15, 36), argb(a, 7, 9, 22)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
            q.style = Paint.Style.FILL; cv.drawPath(pa, q); q.shader = null
            cv.save(); cv.clipPath(pa); q.shader = LinearGradient(0f, rr.top, 0f, rr.top + rr.height() * .34f, argb(34, 160, 190, 255), 0, Shader.TileMode.CLAMP); cv.drawRect(rr.left, rr.top, rr.right, rr.top + rr.height() * .34f, q); q.shader = null
            q.color = argb(10, 140, 170, 255); var yy = rr.top + d(3f); while (yy < rr.bottom) { cv.drawRect(rr.left, yy, rr.right, yy + 1f, q); yy += d(5f) }; cv.restore()
            q.shader = LinearGradient(rr.left, 0f, rr.right, 0f, intArrayOf(argb(220, 39, 229, 255), argb(140, 139, 92, 255), argb(220, 255, 79, 216)), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            q.style = Paint.Style.STROKE; q.strokeWidth = d(1.4f); cv.drawPath(pa, q); q.shader = null
            q.color = Pal.CYAN; q.strokeWidth = d(2.2f); q.strokeCap = Paint.Cap.ROUND; val L = d(12f)
            cv.drawLine(rr.left + cut, rr.top, rr.left + cut + L, rr.top, q); cv.drawLine(rr.left, rr.top + cut, rr.left, rr.top + cut + L, q)
            q.color = Pal.MAGENTA; cv.drawLine(rr.right - cut, rr.bottom, rr.right - cut - L, rr.bottom, q); cv.drawLine(rr.right, rr.bottom - cut, rr.right, rr.bottom - cut - L, q)
            q.style = Paint.Style.FILL
        }
        blitCached(c, bm, r.left, r.top, pad)
    }

    private fun btnColors(style: Int): IntArray = when (style) {
        Style.GOLD -> intArrayOf(0xFFFFE08A.toInt(), 0xFFFFA52E.toInt(), 0xFF2B1600.toInt(), 0xFFFFB84A.toInt())
        Style.PURPLE -> intArrayOf(0xFF9E7BFF.toInt(), 0xFF5B34D6.toInt(), 0xFFFFFFFF.toInt(), 0xFF8B5CFF.toInt())
        Style.RED -> intArrayOf(0xFFFF7A92.toInt(), 0xFFC21E4A.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF4D6A.toInt())
        Style.TEAL -> intArrayOf(0xFF7BFFD0.toInt(), 0xFF12B38A.toInt(), 0xFF04241B.toInt(), 0xFF4DFFA6.toInt())
        else -> intArrayOf(argb(235, 40, 50, 104), argb(235, 14, 18, 44), Pal.TEXT, Pal.CYAN)
    }

    fun button(c: Canvas, b: UBtn, pressed: Boolean, fs: Float = d(17f)) {
        val r = b.r; val w = r.width().toInt(); val h = r.height().toInt(); val pad = d(9f).toInt()
        val col = btnColors(b.style)
        val bm = cached("B${b.style},$w,$h,$pressed,${b.enabled}", w + pad * 2, h + pad * 2) { cv ->
            val oy = if (pressed) d(1.5f) else 0f
            val rr = RectF(pad.toFloat(), pad.toFloat() + oy, pad + w.toFloat(), pad + h.toFloat() + oy); val pa = Path()
            if (b.style == Style.ROUND) pa.addCircle(rr.centerX(), rr.centerY(), Math.min(rr.width(), rr.height()) / 2, Path.Direction.CW) else chamfer(rr, Math.min(d(11f), rr.height() * .3f), pa)
            glowPath(cv, pa, col[3], d(2.4f))
            val dim = if (b.enabled) 1f else .45f
            fun sh(cl: Int): Int = (((cl ushr 24) * dim).toInt() shl 24) or (cl and 0xFFFFFF)
            q.shader = LinearGradient(0f, rr.top, 0f, rr.bottom, sh(if (pressed) col[1] else col[0]), sh(col[1]), Shader.TileMode.CLAMP); q.style = Paint.Style.FILL; cv.drawPath(pa, q); q.shader = null
            cv.save(); cv.clipPath(pa); q.color = argb(if (b.style == Style.GLASS || b.style == Style.ROUND) 22 else 56, 255, 255, 255); cv.drawRect(rr.left, rr.top, rr.right, rr.top + rr.height() * .45f, q)
            q.color = argb(40, 0, 0, 0); cv.drawRect(rr.left, rr.bottom - rr.height() * .12f, rr.right, rr.bottom, q); cv.restore()
            q.style = Paint.Style.STROKE; q.strokeWidth = d(1.2f); q.color = if (b.style == Style.GLASS || b.style == Style.ROUND) argb(190, 39, 229, 255) else argb(150, 255, 255, 255); cv.drawPath(pa, q); q.style = Paint.Style.FILL
        }
        blitCached(c, bm, r.left, r.top, pad)
        val tc = if (b.enabled) col[2] else argb(150, (col[2] shr 16) and 255, (col[2] shr 8) and 255, col[2] and 255)
        val dy = if (pressed) d(1.5f) else 0f
        val ic = b.icon
        if (ic != null) { if (Items.all.containsKey(ic)) item(c, ic, r.centerX(), r.centerY() + dy, r.height() * .3f) else icon(c, ic, r.centerX(), r.centerY() + dy, r.height() * .3f, tc) }
        else text(c, b.label.uppercase(), r.centerX(), r.centerY() + dy + fs * .34f, fs * .92f, tc, Paint.Align.CENTER, shadow = false, spacing = .06f)
        if (b.badge) { p.shader = null; p.style = Paint.Style.FILL; p.color = Pal.MAGENTA; c.drawCircle(r.right - d(6f), r.top + d(6f), d(6f), p); p.color = 0xFFFFFFFF.toInt(); c.drawCircle(r.right - d(6f), r.top + d(6f), d(2.2f), p) }
    }

    /** Slot item/hotbar: kotak potong-sudut dengan bingkai warna kelangkaan. */
    fun slot(c: Canvas, r: RectF, selected: Boolean, rarity: Int, dim: Boolean) {
        val w = r.width().toInt(); val h = r.height().toInt(); val pad = d(8f).toInt(); val rc = Pal.rarity[rarity.coerceIn(0, 2)]
        val bm = cached("S$w,$h,$selected,$rarity,$dim", w + pad * 2, h + pad * 2) { cv ->
            val rr = RectF(pad.toFloat(), pad.toFloat(), pad + w.toFloat(), pad + h.toFloat()); val pa = Path(); chamfer(rr, d(7f), pa)
            if (selected) glowPath(cv, pa, Pal.CYAN, d(3f))
            q.shader = LinearGradient(0f, rr.top, 0f, rr.bottom, argb(if (dim) 150 else 235, 34, 42, 92), argb(if (dim) 150 else 235, 10, 13, 34), Shader.TileMode.CLAMP); q.style = Paint.Style.FILL; cv.drawPath(pa, q); q.shader = null
            q.style = Paint.Style.STROKE; q.strokeWidth = if (selected) d(2f) else d(1.2f); q.color = if (selected) Pal.CYAN else (rc and 0xFFFFFF) or (if (dim) 0x55000000 else 0xAA000000.toInt()); cv.drawPath(pa, q); q.style = Paint.Style.FILL
            if (!dim) { q.shader = RadialGradient(rr.centerX(), rr.bottom, rr.width() * .8f, (rc and 0xFFFFFF) or (60 shl 24), 0, Shader.TileMode.CLAMP); cv.save(); cv.clipPath(pa); cv.drawRect(rr.left, rr.top, rr.right, rr.bottom, q); cv.restore(); q.shader = null }
        }
        blitCached(c, bm, r.left, r.top, pad)
    }

    /** Bar bersegmen dengan kilau. */
    fun bar(c: Canvas, r: RectF, frac: Float, c1: Int, c2: Int, segs: Int = 10) {
        val rad = Math.min(d(5f), r.height() / 2)
        p.shader = null; p.style = Paint.Style.FILL; p.color = argb(170, 4, 6, 18); c.drawRoundRect(r, rad, rad, p)
        val f = frac.coerceIn(0f, 1f)
        if (f > 0.005f) {
            rf.set(r.left + 1f, r.top + 1f, r.left + Math.max(r.height(), (r.width() - 2f) * f), r.bottom - 1f)
            p.shader = LinearGradient(rf.left, rf.top, rf.left, rf.bottom, c1, c2, Shader.TileMode.CLAMP); c.drawRoundRect(rf, rad, rad, p); p.shader = null
            p.color = argb(80, 255, 255, 255); c.drawRect(rf.left + rad * .6f, rf.top + 1f, rf.right - rad * .6f, rf.top + r.height() * .32f, p)
        }
        if (segs > 1) { p.color = argb(110, 4, 6, 18); val sw = r.width() / segs; for (i in 1 until segs) c.drawRect(r.left + sw * i - .6f, r.top, r.left + sw * i + .6f, r.bottom, p) }
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1f); p.color = argb(120, 140, 170, 255); c.drawRoundRect(r, rad, rad, p); p.style = Paint.Style.FILL
    }

    /** Pil kecil berwarna (mis. "SEGERA", "Lv 2"). */
    fun chip(c: Canvas, s: String, cx: Float, cy: Float, size: Float, bg: Int, fg: Int) {
        val w = textW(s, size) + size * 1.1f; rf.set(cx - w / 2, cy - size * .78f, cx + w / 2, cy + size * .62f)
        p.shader = null; p.style = Paint.Style.FILL; p.color = bg; c.drawRoundRect(rf, size * .5f, size * .5f, p)
        text(c, s, cx, cy + size * .34f, size, fg, Paint.Align.CENTER, shadow = false, spacing = .05f)
    }

    // ------------------------------------------------------------ ikon item
    private fun ln(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, col: Int) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.color = col; c.drawLine(x1, y1, x2, y2, p); p.style = Paint.Style.FILL }
    private fun poly(c: Canvas, col: Int, vararg v: Float) { path.reset(); path.moveTo(v[0], v[1]); var i = 2; while (i < v.size) { path.lineTo(v[i], v[i + 1]); i += 2 }; path.close(); p.shader = null; p.style = Paint.Style.FILL; p.color = col; c.drawPath(path, p) }
    private fun dot(c: Canvas, x: Float, y: Float, r: Float, col: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = col; c.drawCircle(x, y, r, p) }
    private fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, col: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = col; rf.set(l, t, r, b); c.drawRoundRect(rf, rad, rad, p) }

    fun item(c: Canvas, id: String, cx: Float, cy: Float, s: Float) {
        val it = Items.all[id]
        p.shader = null; p.style = Paint.Style.FILL; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        val tcol = intArrayOf(0xFFB88A55.toInt(), 0xFFB88A55.toInt(), 0xFF8A90A4.toInt(), 0xFFE6ECFA.toInt(), 0xFF6FF0FF.toInt())
        val brown = 0xFF7A5230.toInt()
        if (it != null && it.cat == "pick") {
            ln(c, cx - s * .7f, cy + s, cx + s * .5f, cy - s * .5f, s * .22f, brown); p.style = Paint.Style.STROKE; p.strokeWidth = s * .3f; p.color = tcol[it.tier]
            path.reset(); path.moveTo(cx - s * .55f, cy - s * .75f); path.quadTo(cx + s * .15f, cy - s * 1.15f, cx + s * 1.0f, cy - s * .2f); c.drawPath(path, p); p.style = Paint.Style.FILL; return
        }
        if (it != null && it.cat == "axe") { ln(c, cx - s * .7f, cy + s, cx + s * .4f, cy - s * .7f, s * .22f, brown); poly(c, tcol[it.tier], cx + s * .1f, cy - s * .95f, cx + s * 1.0f, cy - s * .55f, cx + s * .8f, cy + s * .15f, cx + s * .1f, cy - s * .15f); return }
        if (it != null && it.cat == "sword") { ln(c, cx - s * .75f, cy + s * .75f, cx + s * .85f, cy - s * .85f, s * .3f, tcol[it.tier]); ln(c, cx - s * .65f, cy + s * .15f, cx - s * .15f, cy + s * .65f, s * .22f, brown); ln(c, cx - s * .8f, cy + s * .8f, cx - s * .95f, cy + s * .95f, s * .26f, brown); return }
        if (it != null && it.cat == "armor") { poly(c, if (it.tier == 1) 0xFFB88A55.toInt() else 0xFFC9D0E4.toInt(), cx - s, cy - s * .7f, cx - s * .45f, cy - s * .9f, cx, cy - s * .6f, cx + s * .45f, cy - s * .9f, cx + s, cy - s * .7f, cx + s * .75f, cy + s * .9f, cx - s * .75f, cy + s * .9f); box(c, cx - s * .1f, cy - s * .6f, cx + s * .1f, cy + s * .9f, 0f, argb(70, 0, 0, 0)); return }
        when (id) {
            "coal" -> { poly(c, 0xFF2A2C38.toInt(), cx - s, cy + s * .6f, cx - s * .8f, cy - s * .2f, cx - s * .2f, cy - s * .8f, cx + s * .6f, cy - s * .5f, cx + s, cy + s * .6f); dot(c, cx - s * .2f, cy - s * .2f, s * .18f, argb(120, 255, 255, 255)) }
            "iron_ore", "gold_ore" -> { icon(c, "stone", cx, cy, s, 0); val oc = if (id == "iron_ore") 0xFFE8B890.toInt() else 0xFFFFD54F.toInt(); dot(c, cx - s * .3f, cy - s * .1f, s * .2f, oc); dot(c, cx + s * .3f, cy + s * .2f, s * .22f, oc); dot(c, cx, cy - s * .45f, s * .16f, oc) }
            "iron", "gold" -> { poly(c, if (id == "iron") 0xFFC9D0E4.toInt() else 0xFFFFC84A.toInt(), cx - s * .9f, cy + s * .5f, cx - s * .55f, cy - s * .4f, cx + s * .9f, cy - s * .4f, cx + s * .6f, cy + s * .5f); box(c, cx - s * .45f, cy - s * .3f, cx + s * .6f, cy - s * .12f, 0f, argb(110, 255, 255, 255)) }
            "diamond" -> { icon(c, "core", cx, cy, s, 0); dot(c, cx - s * .2f, cy - s * .3f, s * .16f, argb(150, 255, 255, 255)) }
            "string" -> { p.style = Paint.Style.STROKE; p.strokeWidth = s * .16f; p.color = 0xFFEAEAF4.toInt(); path.reset(); path.moveTo(cx - s, cy + s * .6f); path.cubicTo(cx - s * .2f, cy - s, cx + s * .2f, cy + s, cx + s, cy - s * .6f); c.drawPath(path, p); p.style = Paint.Style.FILL }
            "bone" -> { ln(c, cx - s * .7f, cy + s * .7f, cx + s * .7f, cy - s * .7f, s * .3f, 0xFFF3EBD6.toInt()); for (pt in arrayOf(floatArrayOf(-.95f, .45f), floatArrayOf(-.45f, .95f), floatArrayOf(.95f, -.45f), floatArrayOf(.45f, -.95f))) dot(c, cx + pt[0] * s, cy + pt[1] * s, s * .26f, 0xFFF3EBD6.toInt()) }
            "feather" -> { path.reset(); path.moveTo(cx - s * .8f, cy + s * .9f); path.quadTo(cx - s * 1.0f, cy - s * .5f, cx + s * .8f, cy - s * .95f); path.quadTo(cx + s * .9f, cy + s * .2f, cx - s * .8f, cy + s * .9f); p.color = 0xFFF4F7FF.toInt(); c.drawPath(path, p); ln(c, cx - s * .8f, cy + s * .9f, cx + s * .3f, cy - s * .4f, s * .1f, 0xFFB8C0D8.toInt()) }
            "wool" -> { for (pt in arrayOf(floatArrayOf(-.5f, .1f), floatArrayOf(.5f, .1f), floatArrayOf(0f, -.5f), floatArrayOf(-.2f, .5f), floatArrayOf(.3f, .5f))) dot(c, cx + pt[0] * s, cy + pt[1] * s, s * .5f, 0xFFF2F2F8.toInt()) }
            "leather" -> { box(c, cx - s * .9f, cy - s * .7f, cx + s * .9f, cy + s * .7f, s * .3f, 0xFFA8693C.toInt()); box(c, cx - s * .6f, cy, cx + s * .6f, cy + s * .08f, 0f, argb(90, 0, 0, 0)) }
            "gunpowder" -> { for (pt in arrayOf(floatArrayOf(-.5f, .3f), floatArrayOf(.1f, .5f), floatArrayOf(.5f, .1f), floatArrayOf(-.1f, -.3f), floatArrayOf(.4f, -.5f), floatArrayOf(-.6f, -.4f))) dot(c, cx + pt[0] * s, cy + pt[1] * s, s * .26f, 0xFF6A6D84.toInt()) }
            "wheat" -> { ln(c, cx, cy + s, cx, cy - s * .7f, s * .1f, 0xFFD9B45A.toInt()); p.color = 0xFFE8C86A.toInt(); for (i in 0 until 4) { rf.set(cx - s * .4f, cy - s * .8f + i * s * .38f, cx, cy - s * .5f + i * s * .38f); c.drawOval(rf, p); rf.set(cx, cy - s * .8f + i * s * .38f, cx + s * .4f, cy - s * .5f + i * s * .38f); c.drawOval(rf, p) } }
            "seed" -> { p.color = 0xFF9A6B3A.toInt(); for (pt in arrayOf(floatArrayOf(-.5f, .2f), floatArrayOf(.4f, .3f), floatArrayOf(0f, -.4f))) { rf.set(cx + pt[0] * s - s * .3f, cy + pt[1] * s - s * .2f, cx + pt[0] * s + s * .3f, cy + pt[1] * s + s * .2f); c.drawOval(rf, p) }; ln(c, cx, cy - s * .4f, cx, cy - s * .9f, s * .1f, 0xFF3FA04A.toInt()) }
            "raw_meat", "steak" -> { p.color = if (id == "steak") 0xFF8A4A2A.toInt() else 0xFFE06A7A.toInt(); rf.set(cx - s * .95f, cy - s * .65f, cx + s * .95f, cy + s * .65f); c.drawOval(rf, p); p.color = if (id == "steak") 0xFFB8703F.toInt() else 0xFFF3A0AA.toInt(); rf.set(cx - s * .6f, cy - s * .4f, cx + s * .5f, cy + s * .35f); c.drawOval(rf, p); dot(c, cx + s * .55f, cy - s * .35f, s * .22f, 0xFFF8EBD8.toInt()) }
            "bread" -> { box(c, cx - s * .95f, cy - s * .5f, cx + s * .95f, cy + s * .6f, s * .5f, 0xFFC98A3E.toInt()); box(c, cx - s * .8f, cy - s * .45f, cx + s * .8f, cy + s * .1f, s * .4f, 0xFFE8B25E.toInt()); ln(c, cx - s * .3f, cy - s * .3f, cx - s * .1f, cy + s * .05f, s * .09f, 0xFFA86A2A.toInt()); ln(c, cx + s * .1f, cy - s * .3f, cx + s * .3f, cy + s * .05f, s * .09f, 0xFFA86A2A.toInt()) }
            "workbench" -> { box(c, cx - s, cy - s * .35f, cx + s, cy + s * .1f, 0f, 0xFF9A6B3A.toInt()); box(c, cx - s * .85f, cy + s * .1f, cx - s * .6f, cy + s, 0f, 0xFF6E4524.toInt()); box(c, cx + s * .6f, cy + s * .1f, cx + s * .85f, cy + s, 0f, 0xFF6E4524.toInt()); box(c, cx - s * .4f, cy - s * .65f, cx + s * .1f, cy - s * .35f, 0f, 0xFFC9D0E4.toInt()) }
            "furnace" -> { box(c, cx - s * .9f, cy - s * .9f, cx + s * .9f, cy + s * .9f, s * .2f, 0xFF8A90A8.toInt()); box(c, cx - s * .5f, cy - s * .1f, cx + s * .5f, cy + s * .7f, s * .2f, 0xFF1B1D28.toInt()); dot(c, cx, cy + s * .35f, s * .28f, 0xFFFF9A3C.toInt()); dot(c, cx, cy + s * .4f, s * .14f, 0xFFFFE08A.toInt()) }
            "torch" -> { ln(c, cx, cy + s * .95f, cx, cy - s * .1f, s * .3f, brown); path.reset(); path.moveTo(cx, cy - s * .95f); path.quadTo(cx + s * .6f, cy - s * .3f, cx, cy + s * .05f); path.quadTo(cx - s * .6f, cy - s * .3f, cx, cy - s * .95f); p.color = 0xFFFF9A3C.toInt(); c.drawPath(path, p); dot(c, cx, cy - s * .35f, s * .2f, 0xFFFFE08A.toInt()) }
            "bed" -> { box(c, cx - s * .95f, cy - s * .55f, cx - s * .35f, cy + s * .15f, s * .2f, 0xFFEDEDF5.toInt()); box(c, cx - s * .45f, cy - s * .3f, cx + s * .95f, cy + s * .35f, s * .15f, 0xFFE0405A.toInt()); box(c, cx - s, cy + s * .35f, cx - s * .8f, cy + s * .8f, 0f, 0xFF6E4524.toInt()); box(c, cx + s * .8f, cy + s * .35f, cx + s, cy + s * .8f, 0f, 0xFF6E4524.toInt()) }
            "wall" -> { box(c, cx - s * .9f, cy - s * .9f, cx + s * .9f, cy + s * .9f, s * .1f, 0xFF9A6B3A.toInt()); box(c, cx - s * .9f, cy - s * .3f, cx + s * .9f, cy - s * .22f, 0f, 0xFF6E4524.toInt()); box(c, cx - s * .9f, cy + s * .35f, cx + s * .9f, cy + s * .43f, 0f, 0xFF6E4524.toInt()) }
            else -> icon(c, id, cx, cy, s, 0xFFFFFFFF.toInt())
        }
        p.style = Paint.Style.FILL
    }

    fun icon(c: Canvas, name: String, cx: Float, cy: Float, s: Float, col: Int) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = col; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        when (name) {
            "pause" -> { box(c, cx - s * .62f, cy - s * .7f, cx - s * .15f, cy + s * .7f, s * .15f, col); box(c, cx + s * .15f, cy - s * .7f, cx + s * .62f, cy + s * .7f, s * .15f, col) }
            "map" -> {
                poly(c, col, cx - s, cy - s * .7f, cx - s * .33f, cy - s * .9f, cx + s * .33f, cy - s * .7f, cx + s, cy - s * .9f, cx + s, cy + s * .7f, cx + s * .33f, cy + s * .9f, cx - s * .33f, cy + s * .7f, cx - s, cy + s * .9f)
                p.color = argb(120, 0, 0, 0); p.style = Paint.Style.STROKE; p.strokeWidth = s * .12f; c.drawLine(cx - s * .33f, cy - s * .9f, cx - s * .33f, cy + s * .7f, p); c.drawLine(cx + s * .33f, cy - s * .7f, cx + s * .33f, cy + s * .9f, p); p.style = Paint.Style.FILL
            }
            "bag" -> { box(c, cx - s * .85f, cy - s * .55f, cx + s * .85f, cy + s * .95f, s * .3f, col); p.style = Paint.Style.STROKE; p.strokeWidth = s * .2f; p.color = col; rf.set(cx - s * .45f, cy - s * 1.0f, cx + s * .45f, cy - s * .2f); c.drawArc(rf, 180f, 180f, false, p); p.style = Paint.Style.FILL; box(c, cx - s * .85f, cy, cx + s * .85f, cy + s * .1f, 0f, argb(110, 0, 0, 0)) }
            "craft" -> { ln(c, cx - s * .8f, cy + s * .8f, cx + s * .5f, cy - s * .5f, s * .26f, col); rf.set(cx - s * .1f, cy - s * 1.0f, cx + s * 1.0f, cy + s * .1f); p.color = col; c.drawArc(rf, 200f, 120f, true, p) }
            "online" -> { p.style = Paint.Style.STROKE; p.strokeWidth = s * .2f; p.color = col; for (i in 1..3) { rf.set(cx - s * i * .42f, cy + s * .4f - s * i * .42f, cx + s * i * .42f, cy + s * .4f + s * i * .42f); c.drawArc(rf, 225f, 90f, false, p) }; p.style = Paint.Style.FILL; c.drawCircle(cx, cy + s * .5f, s * .2f, p) }
            "axe" -> { ln(c, cx - s * .6f, cy + s * .9f, cx + s * .5f, cy - s * .7f, s * .26f, 0xFF7A5230.toInt()); poly(c, col, cx + s * .15f, cy - s * .95f, cx + s * 1.0f, cy - s * .55f, cx + s * .75f, cy + s * .15f, cx + s * .1f, cy - s * .15f) }
            "berry" -> { dot(c, cx - s * .38f, cy + s * .2f, s * .5f, 0xFFE0304C.toInt()); dot(c, cx + s * .38f, cy + s * .2f, s * .5f, 0xFFE0304C.toInt()); dot(c, cx, cy - s * .35f, s * .5f, 0xFFE0304C.toInt()); dot(c, cx - s * .5f, cy + s * .05f, s * .14f, 0xFFFFC0C8.toInt()); dot(c, cx, cy - s * .85f, s * .2f, 0xFF3FA04A.toInt()) }
            "wood" -> { box(c, cx - s, cy - s * .35f, cx + s, cy + s * .55f, s * .3f, 0xFF7A5230.toInt()); rf.set(cx + s * .45f, cy - s * .35f, cx + s * 1.0f, cy + s * .55f); p.color = 0xFFD8B070.toInt(); c.drawOval(rf, p); dot(c, cx + s * .72f, cy + s * .1f, s * .1f, 0xFF5A3A22.toInt()) }
            "stone" -> { poly(c, 0xFF9AA2BC.toInt(), cx - s, cy + s * .6f, cx - s * .8f, cy - s * .2f, cx - s * .2f, cy - s * .8f, cx + s * .6f, cy - s * .5f, cx + s, cy + s * .6f); dot(c, cx - s * .3f, cy - s * .2f, s * .22f, argb(120, 255, 255, 255)) }
            "gel" -> { path.reset(); path.moveTo(cx - s, cy + s * .7f); path.cubicTo(cx - s * 1.1f, cy - s * .3f, cx - s * .4f, cy - s * .9f, cx, cy - s * .9f); path.cubicTo(cx + s * .4f, cy - s * .9f, cx + s * 1.1f, cy - s * .3f, cx + s, cy + s * .7f); path.close(); p.color = 0xFF58C84E.toInt(); c.drawPath(path, p); dot(c, cx - s * .35f, cy - s * .3f, s * .2f, argb(170, 255, 255, 255)) }
            "tusk" -> { path.reset(); path.moveTo(cx - s * .6f, cy + s * .9f); path.quadTo(cx - s * .5f, cy - s * .6f, cx + s * .7f, cy - s * .9f); path.quadTo(cx + s * .1f, cy - s * .1f, cx - s * .1f, cy + s * .9f); path.close(); p.color = 0xFFFFF7DE.toInt(); c.drawPath(path, p) }
            "pelt" -> { poly(c, 0xFF8E97AF.toInt(), cx - s, cy - s * .4f, cx - s * .5f, cy - s * .8f, cx, cy - s * .5f, cx + s * .5f, cy - s * .8f, cx + s, cy - s * .3f, cx + s * .8f, cy + s * .4f, cx + s * .2f, cy + s * .85f, cx - s * .6f, cy + s * .6f) }
            "core" -> { poly(c, 0xFF3DDBC0.toInt(), cx, cy - s, cx + s * .75f, cy, cx, cy + s, cx - s * .75f, cy); poly(c, 0xFFB6FFF0.toInt(), cx, cy - s, cx + s * .75f, cy, cx, cy) }
            "heart" -> { path.reset(); path.moveTo(cx, cy + s * .9f); path.cubicTo(cx - s * 1.5f, cy - s * .1f, cx - s * .9f, cy - s * 1.1f, cx, cy - s * .4f); path.cubicTo(cx + s * .9f, cy - s * 1.1f, cx + s * 1.5f, cy - s * .1f, cx, cy + s * .9f); p.color = col; c.drawPath(path, p) }
            "food" -> { rf.set(cx - s * .9f, cy - s * .45f, cx + s * .5f, cy + s * .65f); p.color = col; c.drawOval(rf, p); dot(c, cx + s * .75f, cy - s * .55f, s * .28f, 0xFFF8EBD8.toInt()); dot(c, cx + s * .95f, cy - s * .2f, s * .22f, 0xFFF8EBD8.toInt()) }
            "coin" -> { dot(c, cx, cy, s, 0xFFFFC84A.toInt()); p.color = 0xFFB87A12.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = s * .2f; c.drawCircle(cx, cy, s * .65f, p); p.style = Paint.Style.FILL }
            "plus" -> { ln(c, cx - s * .7f, cy, cx + s * .7f, cy, s * .3f, col); ln(c, cx, cy - s * .7f, cx, cy + s * .7f, s * .3f, col) }
            "center" -> { p.style = Paint.Style.STROKE; p.strokeWidth = s * .22f; c.drawCircle(cx, cy, s * .55f, p); c.drawLine(cx, cy - s * 1.0f, cx, cy - s * .55f, p); c.drawLine(cx, cy + s * 1.0f, cx, cy + s * .55f, p); c.drawLine(cx - s * 1.0f, cy, cx - s * .55f, cy, p); c.drawLine(cx + s * 1.0f, cy, cx + s * .55f, cy, p); p.style = Paint.Style.FILL }
            "star" -> { path.reset(); for (i in 0 until 10) { val a = -PI / 2 + i * PI / 5; val rr = if (i % 2 == 0) s else s * .45f; val x = cx + (cos(a) * rr).toFloat(); val y = cy + (sin(a) * rr).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }; path.close(); c.drawPath(path, p) }
            "hand" -> { box(c, cx - s * .6f, cy - s * .1f, cx + s * .6f, cy + s * .9f, s * .3f, col); for (i in 0 until 4) box(c, cx - s * .6f + i * s * .32f, cy - s * .9f, cx - s * .6f + i * s * .32f + s * .24f, cy + s * .1f, s * .12f, col) }
        }
        p.style = Paint.Style.FILL
    }

    fun biomeName(g: Int) = when (g) { G.DEEP -> "Laut dalam"; G.SHALLOW -> "Perairan dangkal"; G.SAND -> "Pantai & gurun"; G.GRASS -> "Padang rumput"; G.FOREST -> "Hutan"; G.ROCK -> "Pegunungan"; else -> "Tanah bersalju" }
}
