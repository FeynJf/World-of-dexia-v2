package android.graphics

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

open class Rect() { @JvmField var left = 0; @JvmField var top = 0; @JvmField var right = 0; @JvmField var bottom = 0
    constructor(l: Int, t: Int, r: Int, b: Int) : this() { set(l, t, r, b) }
    fun set(l: Int, t: Int, r: Int, b: Int) { left = l; top = t; right = r; bottom = b }
    fun width() = right - left; fun height() = bottom - top }
open class RectF() { @JvmField var left = 0f; @JvmField var top = 0f; @JvmField var right = 0f; @JvmField var bottom = 0f
    constructor(l: Float, t: Float, r: Float, b: Float) : this() { set(l, t, r, b) }
    constructor(o: RectF) : this() { set(o.left, o.top, o.right, o.bottom) }
    fun set(l: Float, t: Float, r: Float, b: Float) { left = l; top = t; right = r; bottom = b }
    fun width() = right - left; fun height() = bottom - top
    fun centerX() = (left + right) / 2; fun centerY() = (top + bottom) / 2
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom }

class Bitmap(val img: BufferedImage) {
    enum class Config { ARGB_8888 }
    companion object { fun createBitmap(w: Int, h: Int, c: Config) = Bitmap(BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)) }
    val width get() = img.width; val height get() = img.height
    fun setPixels(px: IntArray, off: Int, stride: Int, x: Int, y: Int, w: Int, h: Int) { for (j in 0 until h) for (i in 0 until w) img.setRGB(x + i, y + j, px[off + j * stride + i]) }
}

abstract class Shader { enum class TileMode { CLAMP, REPEAT, MIRROR }; abstract fun toPaint(): java.awt.Paint }
class LinearGradient(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val cols: IntArray, val fr: FloatArray?, val tm: TileMode) : Shader() {
    constructor(x0: Float, y0: Float, x1: Float, y1: Float, c0: Int, c1: Int, tm: TileMode) : this(x0, y0, x1, y1, intArrayOf(c0, c1), null, tm)
    override fun toPaint(): java.awt.Paint {
        val f = fr ?: FloatArray(cols.size) { it.toFloat() / (cols.size - 1) }
        val a = Point2D.Float(x0, y0); var b = Point2D.Float(x1, y1); if (a.distance(b) < 0.001) b = Point2D.Float(x1 + 0.01f, y1 + 0.01f)
        return java.awt.LinearGradientPaint(a, b, f, Array(cols.size) { Color(cols[it], true) })
    }
}
class RadialGradient(val cx: Float, val cy: Float, val r: Float, val cols: IntArray, val fr: FloatArray?, val tm: TileMode) : Shader() {
    constructor(cx: Float, cy: Float, r: Float, c0: Int, c1: Int, tm: TileMode) : this(cx, cy, r, intArrayOf(c0, c1), null, tm)
    override fun toPaint(): java.awt.Paint {
        val f = fr ?: FloatArray(cols.size) { it.toFloat() / (cols.size - 1) }
        return java.awt.RadialGradientPaint(Point2D.Float(cx, cy), Math.max(.01f, r), f, Array(cols.size) { Color(cols[it], true) })
    }
}
open class PathEffect
class DashPathEffect(val iv: FloatArray, val ph: Float) : PathEffect()

class Typeface(val name: String, val style: Int) {
    companion object { const val NORMAL = 0; const val BOLD = 1
        @JvmField val DEFAULT = Typeface("SansSerif", 0); @JvmField val DEFAULT_BOLD = Typeface("SansSerif", 1); @JvmField val SERIF = Typeface("Serif", 0)
        @JvmStatic fun create(t: Typeface, s: Int) = Typeface(t.name, s) }
}

class Paint(flags: Int = 0) {
    companion object { const val ANTI_ALIAS_FLAG = 1 }
    enum class Style { FILL, STROKE, FILL_AND_STROKE }; enum class Align { LEFT, CENTER, RIGHT }; enum class Cap { BUTT, ROUND, SQUARE }; enum class Join { MITER, ROUND, BEVEL }
    constructor() : this(0)
    var color = 0xFF000000.toInt(); var style = Style.FILL; var strokeWidth = 1f; var shader: Shader? = null; var textSize = 12f
    var textAlign = Align.LEFT; var typeface: Typeface = Typeface.DEFAULT; var letterSpacing = 0f; var isFilterBitmap = false
    var alpha = 255; var strokeCap = Cap.BUTT; var strokeJoin = Join.MITER; var pathEffect: PathEffect? = null; var isAntiAlias = true
    var shR = 0f; var shDx = 0f; var shDy = 0f; var shC = 0
    fun setShadowLayer(r: Float, dx: Float, dy: Float, c: Int) { shR = r; shDx = dx; shDy = dy; shC = c }
    fun clearShadowLayer() { shR = 0f; shC = 0 }
    fun font(): Font { val f = Font(typeface.name, if (typeface.style == 1) Font.BOLD else Font.PLAIN, 1).deriveFont(textSize)
        return if (letterSpacing != 0f) f.deriveFont(mapOf(java.awt.font.TextAttribute.TRACKING to letterSpacing)) else f }
    fun measureText(s: String): Float { val g = BufferedImage(1, 1, 2).createGraphics(); return font().createGlyphVector(g.fontRenderContext, s).logicalBounds.width.toFloat() }
}

class Path {
    enum class Direction { CW, CCW }
    val p = Path2D.Float()
    fun reset() { p.reset() }; fun moveTo(x: Float, y: Float) { p.moveTo(x.toDouble(), y.toDouble()) }; fun lineTo(x: Float, y: Float) { p.lineTo(x.toDouble(), y.toDouble()) }
    fun cubicTo(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) { p.curveTo(a.toDouble(), b.toDouble(), c.toDouble(), d.toDouble(), e.toDouble(), f.toDouble()) }
    fun quadTo(a: Float, b: Float, c: Float, d: Float) { p.quadTo(a.toDouble(), b.toDouble(), c.toDouble(), d.toDouble()) }
    fun close() { p.closePath() }
    fun addRoundRect(r: RectF, rx: Float, ry: Float, d: Direction) { p.append(RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), rx * 2, ry * 2), false) }
    fun addRoundRect(r: RectF, radii: FloatArray, d: Direction) { p.append(RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), radii[0] * 2, radii[0] * 2), false) }
    fun addCircle(x: Float, y: Float, r: Float, d: Direction) { p.append(Ellipse2D.Float(x - r, y - r, r * 2, r * 2), false) }
}

class Canvas(val img: BufferedImage) {
    constructor(bm: Bitmap) : this(bm.img)
    val g = img.createGraphics()
    private val st = ArrayList<Pair<AffineTransform, Shape?>>()
    init { g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON) }
    val width get() = img.width; val height get() = img.height
    fun save() { st.add(Pair(g.transform, g.clip)) }
    fun restore() { val (t, c) = st.removeAt(st.size - 1); g.transform = t; g.clip = c }
    fun translate(x: Float, y: Float) { g.translate(x.toDouble(), y.toDouble()) }
    fun scale(x: Float, y: Float) { g.scale(x.toDouble(), y.toDouble()) }
    fun rotate(deg: Float) { g.rotate(Math.toRadians(deg.toDouble())) }
    fun clipPath(p: Path) { g.clip(p.p) }
    fun clipRect(l: Float, t: Float, r: Float, b: Float) { g.clip(Rectangle2D.Float(l, t, r - l, b - t)) }
    private fun setP(p: Paint) { g.paint = p.shader?.toPaint() ?: Color(p.color, true) }
    private fun draw(s: Shape, p: Paint) {
        setP(p)
        if (p.style == Paint.Style.FILL) g.fill(s)
        else { val cap = when (p.strokeCap) { Paint.Cap.ROUND -> BasicStroke.CAP_ROUND; Paint.Cap.SQUARE -> BasicStroke.CAP_SQUARE; else -> BasicStroke.CAP_BUTT }
            val jn = when (p.strokeJoin) { Paint.Join.ROUND -> BasicStroke.JOIN_ROUND; Paint.Join.BEVEL -> BasicStroke.JOIN_BEVEL; else -> BasicStroke.JOIN_MITER }
            val de = p.pathEffect as? DashPathEffect
            g.stroke = if (de != null) BasicStroke(Math.max(.01f, p.strokeWidth), cap, jn, 10f, de.iv, de.ph) else BasicStroke(Math.max(.01f, p.strokeWidth), cap, jn)
            g.draw(s) }
    }
    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) = draw(Rectangle2D.Float(l, t, r - l, b - t), p)
    fun drawRoundRect(r: RectF, rx: Float, ry: Float, p: Paint) = draw(RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), rx * 2, ry * 2), p)
    fun drawOval(r: RectF, p: Paint) = draw(Ellipse2D.Float(r.left, r.top, r.width(), r.height()), p)
    fun drawCircle(x: Float, y: Float, r: Float, p: Paint) = draw(Ellipse2D.Float(x - r, y - r, r * 2, r * 2), p)
    fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) { val q = Paint(); q.color = p.color; q.shader = p.shader; q.style = Paint.Style.STROKE; q.strokeWidth = p.strokeWidth; q.strokeCap = p.strokeCap; q.pathEffect = p.pathEffect; draw(Line2D.Float(x1, y1, x2, y2), q) }
    fun drawPath(pa: Path, p: Paint) = draw(pa.p, p)
    fun drawArc(r: RectF, start: Float, sweep: Float, useCenter: Boolean, p: Paint) = draw(java.awt.geom.Arc2D.Float(r.left, r.top, r.width(), r.height(), -start, -sweep, if (useCenter) java.awt.geom.Arc2D.PIE else java.awt.geom.Arc2D.OPEN), p)
    fun drawBitmap(b: Bitmap, s: Rect?, d: Rect, p: Paint?) = db(b, s, d.left.toFloat(), d.top.toFloat(), d.right.toFloat(), d.bottom.toFloat(), p)
    fun drawBitmap(b: Bitmap, s: Rect?, d: RectF, p: Paint?) = db(b, s, d.left, d.top, d.right, d.bottom, p)
    private fun db(b: Bitmap, s: Rect?, l: Float, t: Float, r: Float, bt: Float, p: Paint?) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, if (p != null && p.isFilterBitmap) RenderingHints.VALUE_INTERPOLATION_BILINEAR else RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        val sr = s ?: Rect(0, 0, b.width, b.height)
        val oldC = g.composite; if (p != null && p.alpha < 255) g.composite = java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, p.alpha / 255f)
        g.drawImage(b.img, l.toInt(), t.toInt(), r.toInt(), bt.toInt(), sr.left, sr.top, sr.right, sr.bottom, null)
        g.composite = oldC
    }
    fun drawText(s: String, x: Float, y: Float, p: Paint) {
        val gv = p.font().createGlyphVector(g.fontRenderContext, s); val w = gv.logicalBounds.width.toFloat()
        val ox = when (p.textAlign) { Paint.Align.CENTER -> x - w / 2; Paint.Align.RIGHT -> x - w; else -> x }
        val shape = gv.getOutline(ox, y)
        if (p.shC != 0 && p.style == Paint.Style.FILL) { g.paint = Color(p.shC, true); g.fill(AffineTransform.getTranslateInstance(p.shDx.toDouble(), p.shDy.toDouble()).createTransformedShape(shape)) }
        if (p.shC != 0 && p.style == Paint.Style.STROKE) { g.paint = Color(p.shC, true); g.stroke = BasicStroke(p.strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(AffineTransform.getTranslateInstance(p.shDx.toDouble(), p.shDy.toDouble()).createTransformedShape(shape)) }
        setP(p)
        if (p.style == Paint.Style.STROKE) { g.stroke = BasicStroke(Math.max(.01f, p.strokeWidth), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(shape) } else g.fill(shape)
    }
}
