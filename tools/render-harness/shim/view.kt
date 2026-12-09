package android.view

import android.content.Context
import android.graphics.Canvas

class MotionEvent(val actionMasked: Int, val pts: List<FloatArray>, val actionIndex: Int = 0) {
    companion object { const val ACTION_DOWN = 0; const val ACTION_UP = 1; const val ACTION_MOVE = 2; const val ACTION_CANCEL = 3; const val ACTION_POINTER_DOWN = 5; const val ACTION_POINTER_UP = 6 }
    val pointerCount get() = pts.size
    fun getX(i: Int) = pts[i][0]; fun getY(i: Int) = pts[i][1]; fun getPointerId(i: Int) = i
}
class Surface { val isValid = true }
interface SurfaceHolder {
    interface Callback { fun surfaceCreated(h: SurfaceHolder); fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int); fun surfaceDestroyed(h: SurfaceHolder) }
    val surface: Surface
    fun addCallback(c: Callback); fun setFixedSize(w: Int, h: Int); fun setSizeFromLayout()
    fun lockCanvas(): Canvas?; fun lockHardwareCanvas(): Canvas?; fun unlockCanvasAndPost(c: Canvas)
}
open class SurfaceView(val ctx: Context) {
    var width = 1000; var height = 500; var isFocusable = false
    val holder: SurfaceHolder = object : SurfaceHolder {
        override val surface = Surface()
        override fun addCallback(c: SurfaceHolder.Callback) {}; override fun setFixedSize(w: Int, h: Int) {}; override fun setSizeFromLayout() {}
        override fun lockCanvas(): Canvas? = null; override fun lockHardwareCanvas(): Canvas? = null; override fun unlockCanvasAndPost(c: Canvas) {}
    }
    open fun onTouchEvent(e: MotionEvent): Boolean = true
    fun post(r: Runnable): Boolean { r.run(); return true }
}
