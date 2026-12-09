package com.feynjf.daxia.ui

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.feynjf.daxia.game.Arrow
import com.feynjf.daxia.game.Defs
import com.feynjf.daxia.game.G
import com.feynjf.daxia.game.Game
import com.feynjf.daxia.game.IType
import com.feynjf.daxia.game.Items
import com.feynjf.daxia.game.Mob
import com.feynjf.daxia.game.O
import com.feynjf.daxia.game.Player
import com.feynjf.daxia.game.SAFE_RADIUS
import com.feynjf.daxia.game.SaveCodec
import com.feynjf.daxia.game.Waypoint
import com.feynjf.daxia.game.World
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Jembatan ke Activity (simpan data, update, keluar, mode klasik). */
interface Host {
    fun launchClassic(); fun quit()
    fun readSave(key: String): String?; fun writeSave(key: String, v: String); fun deleteSave(key: String)
    fun versionName(): String; fun versionCode(): Int
    fun checkUpdate(); fun startUpdate(); fun cancelUpdate()
    fun prefs(): SharedPreferences
    fun isLowRam(): Boolean
}

class GameView(ctx: Context, private val host: Host) : SurfaceView(ctx), SurfaceHolder.Callback, Runnable {
    private enum class Scr { TITLE, PLAY, MAP, PAUSE, SETTINGS, CRAFT, ONLINE }
    private val SAVE_KEY = "native_world"
    private val lock = Any()
    private val dens = ctx.resources.displayMetrics.density
    private val ui = Ui(dens)
    private val art = Art()
    private val sfx = Sfx()
    private fun d(x: Float) = x * dens

    private var scr = Scr.TITLE
    private var prevScr = Scr.TITLE
    private var game: Game? = null
    private val titleGame = Game(20240229L)
    private var hasSave = false
    @Volatile private var running = false
    private var thread: Thread? = null; private var worker: Thread? = null
    @Volatile private var wx = 0.0; @Volatile private var wy = 0.0; @Volatile private var wworld: World? = null
    private var W = 1; private var H = 1
    private var sx = 1f
    private var ut = 0.0
    private var saveT = 20.0
    private var wasSafe = true
    private var splash = ""
    private var autoCheckT = 3.5

    // input
    @Volatile private var btns: List<UBtn> = emptyList()
    private var pressedId: String? = null
    private var joyId = -1; private var joyBX = 0f; private var joyBY = 0f; private var joyX = 0f; private var joyY = 0f
    private var actId = -1; private var attackHeld = false
    private var confirm: String? = null

    // pengaturan
    private var sound = true; private var quality = 0; private var joySize = 1; private var fxMode = 0; private var fpsPref = 0; private var onlineNotify = false

    // kinerja
    private var fxLevel = 2; private var fxMax = 2
    private var ema = 16.0; private var fCount = 0; private var goodSec = 0.0; private var targetFps = 60

    // update
    private var updOpen = false; private var updPhase = "idle"; private var updMsg = ""; private var updPct = 0
    private var updVersion = ""; private var updSize = 0L; private var updNotes = ""; private var updAvail = false; private var updUser = false

    // peta
    private var mapCx = 0.0; private var mapCy = 0.0; private var mapScale = 3.5f * dens
    private var selWp: Waypoint? = null
    private var dragId = -1; private var dragLX = 0f; private var dragLY = 0f; private var dragMoved = 0f
    private var pinchD0 = 0f; private var pinchS0 = 1f; private var pinching = false
    private val cellCache = HashMap<Long, Bitmap>()

    // tas & kerajinan
    private var craftTab = 0; private var craftSel = 0; private var invSel: String? = null; private var craftScroll = 0f
    private var listTop = 0f; private var listBottom = 0f; private var listLeft = 0f; private var listRight = 0f; private var listMax = 0f
    private var craftDown = -1; private var craftMoved = 0f; private var craftLY = 0f

    // alat gambar bersama
    private val nearest = Paint().apply { isFilterBitmap = false }
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val src = Rect(); private val dst = Rect(); private val rf = RectF(); private val rf2 = RectF()
    private val pp = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private var gA = ByteArray(0); private var oA = ByteArray(0); private var gw = 0; private var gx0 = 0; private var gy0 = 0
    private val entBuf = ArrayList<Any>()
    private val entCmp = Comparator<Any> { a, b -> java.lang.Double.compare(entY(a), entY(b)) }
    private fun entY(e: Any): Double = when (e) { is Player -> e.y; is Mob -> e.y; is Arrow -> e.y + .8; else -> 0.0 }

    init {
        holder.addCallback(this)
        val pr = host.prefs()
        sound = pr.getBoolean("sound", true); quality = pr.getInt("quality", 0); joySize = pr.getInt("joy", 1)
        fxMode = pr.getInt("fxmode", 0); fpsPref = pr.getInt("fps", 0); onlineNotify = pr.getBoolean("online_notify", false)
        sfx.enabled = sound
        hasSave = host.readSave(SAVE_KEY) != null
        val sp = arrayOf("Dunia tanpa batas!", "Ada zombi malam ini!", "Tanam, panen, bertahan!", "Awas peledak lumut!", "Bangun rumahmu!", "Obor menahan monster!", "Tidur biar malam cepat berlalu!", "Update 3.5!", "Cari berlian!")
        splash = sp[(System.nanoTime() % sp.size).toInt().let { if (it < 0) -it else it }]
        isFocusable = true
        applyPerfPrefs()
    }

    private fun applyPerfPrefs() {
        fxMax = when (quality) { 2 -> 1; else -> 2 }
        fxLevel = when (fxMode) { 1 -> 2; 2 -> 1; 3 -> 0; else -> if (host.isLowRam()) min(1, fxMax) else fxMax }
        if (fxMode == 0) fxLevel = min(fxLevel, fxMax)
        targetFps = when (fpsPref) { 1 -> 30; 2 -> 60; else -> if (host.isLowRam()) 30 else 60 }
    }

    // ------------------------------------------------------------------ siklus hidup
    override fun surfaceCreated(h: SurfaceHolder) { applyQuality(); start() }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { }
    override fun surfaceDestroyed(h: SurfaceHolder) { stop() }
    private fun applyQuality() {
        val sc = when (quality) { 1 -> 1f; 2 -> .67f; else -> if (host.isLowRam()) .8f else 1f }
        try { if (sc >= .99f) holder.setSizeFromLayout() else holder.setFixedSize((width * sc).toInt().coerceAtLeast(320), (height * sc).toInt().coerceAtLeast(200)) } catch (e: Throwable) { }
    }
    private fun start() {
        if (running) return; running = true
        thread = Thread(this, "daxia-loop").also { it.start() }
        // pekerja latar: membuat chunk di sekitar pemain SEBELUM dibutuhkan, agar tidak tersendat saat berjalan
        worker = Thread {
            while (running) {
                try { val w = wworld; if (w != null) { val cx = Math.floorDiv(wx.toInt(), World.CS); val cy = Math.floorDiv(wy.toInt(), World.CS)
                    for (r in 0..2) for (dy in -r..r) for (dx in -r..r) if (max(abs(dx), abs(dy)) == r) w.chunk(cx + dx, cy + dy) }
                    Thread.sleep(90) } catch (e: Throwable) { }
            }
        }.also { it.isDaemon = true; it.start() }
    }
    private fun stop() { running = false; try { thread?.join(800) } catch (e: Throwable) { }; thread = null; worker = null }
    fun onPauseGame() { synchronized(lock) { saveNow() }; stop() }
    fun onResumeGame() { if (holder.surface != null && holder.surface.isValid) start() }
    fun release() { sfx.release() }

    fun onBack() {
        synchronized(lock) {
            if (confirm != null) { confirm = null; return }
            if (updOpen) { if (updPhase == "downloading") host.cancelUpdate() else updOpen = false; return }
            when (scr) {
                Scr.TITLE -> host.quit()
                Scr.PLAY -> scr = Scr.PAUSE
                Scr.PAUSE, Scr.MAP, Scr.CRAFT -> scr = Scr.PLAY
                Scr.SETTINGS, Scr.ONLINE -> scr = prevScr
            }
        }
    }

    fun onUpdate(j: JSONObject) {
        synchronized(lock) {
            when (j.optString("state")) {
                "available" -> { updAvail = true; updPhase = "available"; updVersion = j.optString("version"); updSize = j.optLong("size"); updNotes = j.optString("notes"); if (updUser) updOpen = true }
                "uptodate" -> { updAvail = false; updPhase = "uptodate"; updMsg = j.optString("info").ifEmpty { "Kamu sudah memakai versi terbaru (${host.versionName()})." } }
                "error" -> { updPhase = "error"; updMsg = j.optString("info").ifEmpty { "Terjadi kesalahan." } }
                "progress" -> { updPhase = "downloading"; updPct = j.optInt("pct"); updOpen = true }
                "downloaded" -> { updPhase = "downloaded"; updPct = 100; saveNow() }
                "needpermission" -> { updPhase = "needperm"; updOpen = true }
                "installing" -> { updPhase = "installing" }
                "cancelled" -> { updPhase = "available" }
            }
        }
    }

    // ------------------------------------------------------------------ loop
    override fun run() {
        art.build(); sfx.init()
        var last = System.nanoTime()
        while (running) {
            val t0 = System.nanoTime()
            val dt = min(.05, (t0 - last) / 1e9); last = t0
            var c: Canvas? = null
            try { c = if (Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas() } catch (e: Throwable) { try { c = holder.lockCanvas() } catch (e2: Throwable) { c = null } }
            if (c != null) {
                try { synchronized(lock) { W = c.width; H = c.height; sx = W.toFloat() / max(1, width); tick(dt); render(c) } }
                catch (e: Throwable) { android.util.Log.e("Daxia", "render gagal", e) }
                finally { try { holder.unlockCanvasAndPost(c) } catch (e: Throwable) { } }
            } else { try { Thread.sleep(30) } catch (e: Throwable) { } }
            val fps = if (scr == Scr.PLAY) targetFps else min(targetFps, 30)
            val budget = 1_000_000_000L / fps; val used = System.nanoTime() - t0
            adapt(used / 1e6, budget / 1e6)
            if (used < budget) { val rest = budget - used; try { Thread.sleep(rest / 1_000_000, (rest % 1_000_000).toInt()) } catch (e: Throwable) { } }
        }
    }

    /** Penyesuaian otomatis: bila frame lambat, matikan efek berat bertahap; bila lancar lama, nyalakan lagi. */
    private fun adapt(ms: Double, budgetMs: Double) {
        if (fxMode != 0 || scr != Scr.PLAY) return
        ema = ema * .93 + ms * .07; fCount++
        if (fCount >= 45) {
            fCount = 0
            if (ema > budgetMs * 1.35 && fxLevel > 0) { fxLevel--; goodSec = 0.0 }
            else if (ema < budgetMs * .7) { goodSec += .75; if (goodSec > 14 && fxLevel < fxMax) { fxLevel++; goodSec = 0.0 } } else goodSec = 0.0
        }
    }

    private fun tick(dt: Double) {
        ut += dt
        val g = game
        if (scr == Scr.PLAY && g != null) {
            g.update(dt, joyX.toDouble(), joyY.toDouble(), attackHeld)
            for (e in g.events) sfx.play(e); g.events.clear()
            val s = g.inSafe(g.p.x, g.p.y)
            if (s != wasSafe) { wasSafe = s; g.toast(if (s) "Zona aman Kristal Daxia" else "Meninggalkan zona aman — hati-hati!", if (s) 0xFF8BF6A8.toInt() else 0xFFFFB074.toInt()) }
            saveT -= dt; if (saveT <= 0) { saveT = 20.0; saveNow() }
            wx = g.p.x; wy = g.p.y; wworld = g.world
        } else if (scr == Scr.TITLE) { wx = 0.0; wy = 0.0; wworld = titleGame.world }
        if (scr == Scr.TITLE) { autoCheckT -= dt; if (autoCheckT in -1.0..0.0) { autoCheckT = -5.0; host.checkUpdate() } }
    }

    private fun saveNow() { val g = game ?: return; try { host.writeSave(SAVE_KEY, SaveCodec.encode(g)); hasSave = true } catch (e: Throwable) { } }

    // ------------------------------------------------------------------ aksi tombol
    private fun newGame() {
        val seed = System.nanoTime() xor 0x2545F4914F6CDD1DL
        val g = Game(seed); game = g; host.deleteSave(SAVE_KEY); wasSafe = true
        g.toast("Selamat datang! Geser di kiri layar untuk berjalan, tombol kapak untuk menebang.", 0xFFFFE08A.toInt())
        g.toast("Tebang pohon → kayu → buat Meja Kerja di menu Tas & Kerajinan.", 0xFFFFFFFF.toInt())
        scr = Scr.PLAY; saveNow()
    }
    private fun continueGame() {
        val t = host.readSave(SAVE_KEY); val g = if (t != null) SaveCodec.decode(t) else null
        if (g == null) { newGame(); return }
        game = g; wasSafe = g.inSafe(g.p.x, g.p.y); scr = Scr.PLAY
        if (g.p.hp <= 0) g.p.hp = (g.p.maxHp() / 2).toDouble()
        g.toast("Selamat datang kembali, ${g.p.name}!", 0xFFFFE08A.toInt())
    }
    private fun setPref(k: String, v: Int) { host.prefs().edit().putInt(k, v).apply() }

    private fun onButton(id: String) {
        sfx.play("click")
        val g = game
        if (confirm != null) { if (id == "yes") { confirm = null; newGame() } else if (id == "no") confirm = null; return }
        if (updOpen) {
            when (id) {
                "upd_go" -> { updPhase = "downloading"; updPct = 0; host.startUpdate() }
                "upd_close" -> { if (updPhase == "downloading") host.cancelUpdate() else updOpen = false }
            }; return
        }
        when (id) {
            "play" -> if (hasSave) continueGame() else newGame()
            "new" -> if (hasSave) confirm = "new" else newGame()
            "classic" -> host.launchClassic()
            "settings" -> { prevScr = scr; scr = Scr.SETTINGS }
            "online" -> { prevScr = scr; scr = Scr.ONLINE }
            "notify" -> { onlineNotify = !onlineNotify; host.prefs().edit().putBoolean("online_notify", onlineNotify).apply() }
            "quit" -> host.quit()
            "update" -> { updUser = true; if (updAvail) updOpen = true else { updPhase = "checking"; updOpen = true; host.checkUpdate() } }
            "resume" -> scr = Scr.PLAY
            "map" -> openMap()
            "pause" -> scr = Scr.PAUSE
            "bag" -> { craftScroll = 0f; scr = Scr.CRAFT }
            "craftclose" -> scr = Scr.PLAY
            "tab0" -> { craftTab = 0; craftScroll = 0f }
            "tab1" -> { craftTab = 1; craftScroll = 0f }
            "totitle" -> { saveNow(); game = null; scr = Scr.TITLE }
            "back" -> scr = prevScr
            "snd" -> { sound = !sound; sfx.enabled = sound; host.prefs().edit().putBoolean("sound", sound).apply() }
            "qual" -> { quality = (quality + 1) % 3; setPref("quality", quality); applyPerfPrefs(); ui.clearCache(); post { applyQuality() } }
            "fxm" -> { fxMode = (fxMode + 1) % 4; setPref("fxmode", fxMode); applyPerfPrefs() }
            "fps" -> { fpsPref = (fpsPref + 1) % 3; setPref("fps", fpsPref); applyPerfPrefs() }
            "joy-" -> { joySize = max(0, joySize - 1); setPref("joy", joySize) }
            "joy+" -> { joySize = min(2, joySize + 1); setPref("joy", joySize) }
            "checkupd" -> { updUser = true; if (updAvail) updOpen = true else { updPhase = "checking"; updOpen = true; host.checkUpdate() } }
            "wake" -> g?.respawn()
            "mapclose" -> scr = Scr.PLAY
            "mapcenter" -> { if (g != null) { mapCx = g.p.x; mapCy = g.p.y } }
            "mapwp" -> { if (g != null) { val w = g.addWaypoint(); selWp = w; g.toast("Penanda ditambahkan: ${w.name}", 0xFFFFE08A.toInt()) } }
            "wpdel" -> { val w = selWp; if (g != null && w != null) { g.waypoints.remove(w); selWp = null } }
            "wphome" -> { mapCx = 0.0; mapCy = -3.0 }
            "craftdo" -> { if (g != null) { val r = Items.recipes.getOrNull(craftSel); if (r != null) g.craft(r) } }
            "invuse" -> { if (g != null) { val id = invSel; val it = if (id != null) Items.all[id] else null
                if (it != null && it.type == IType.FOOD) g.eat(id!!) else if (it != null && it.type == IType.PLACE) { val i = g.hotbar().indexOf(id); if (i > 0) { g.p.sel = i; g.toast("Dipilih di hotbar: ${it.name}", 0xFF8BF6A8.toInt()) } } } }
            "act" -> {}
            else -> {
                if (id.startsWith("slot") && g != null) { val i = id.substring(4).toInt(); val h = g.hotbar()
                    if (g.p.sel == i && i > 0 && i < h.size) g.act() else g.p.sel = i }
                else if (id.startsWith("rec")) craftSel = id.substring(3).toInt()
                else if (id.startsWith("inv")) invSel = id.substring(3)
            }
        }
    }
    private fun openMap() { val g = game ?: return; mapCx = g.p.x; mapCy = g.p.y; selWp = null; scr = Scr.MAP }

    // ------------------------------------------------------------------ sentuhan
    override fun onTouchEvent(e: MotionEvent): Boolean { synchronized(lock) { handleTouch(e) }; return true }
    private fun hit(x: Float, y: Float): UBtn? = btns.lastOrNull { it.enabled && it.r.contains(x, y) }

    private fun handleTouch(e: MotionEvent) {
        val act = e.actionMasked; val idx = e.actionIndex
        val overlay = confirm != null || updOpen
        if (scr == Scr.PLAY && !overlay && game?.fainted != true) { touchPlay(e, act, idx); return }
        if (scr == Scr.MAP && !overlay) { touchMap(e, act, idx); return }
        if (scr == Scr.CRAFT && !overlay) { touchCraft(e, act, idx); return }
        when (act) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> pressedId = hit(e.getX(idx) * sx, e.getY(idx) * sx)?.id
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { val b = hit(e.getX(idx) * sx, e.getY(idx) * sx); val pid = pressedId; pressedId = null; if (b != null && b.id == pid) onButton(b.id) }
            MotionEvent.ACTION_CANCEL -> pressedId = null
        }
    }

    private fun touchPlay(e: MotionEvent, act: Int, idx: Int) {
        val pr = (56f + joySize * 12f) * dens
        when (act) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(idx) * sx; val y = e.getY(idx) * sx; val id = e.getPointerId(idx)
                val b = hit(x, y)
                if (b != null) {
                    if (b.id == "act") { val g = game; if (g != null && g.selectedId() == "hand") { actId = id; attackHeld = true; pressedId = "act" } else { g?.act(); pressedId = "act"; actId = id } }
                    else { pressedId = b.id; onButton(b.id); pressedId = null }
                } else if (x < W * .55f && joyId == -1) { joyId = id; joyBX = x; joyBY = y; joyX = 0f; joyY = 0f }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) if (e.getPointerId(i) == joyId) {
                    var dx = e.getX(i) * sx - joyBX; var dy = e.getY(i) * sx - joyBY; val l = hypot(dx, dy)
                    if (l > pr) { joyBX += dx / l * (l - pr); joyBY += dy / l * (l - pr); dx = e.getX(i) * sx - joyBX; dy = e.getY(i) * sx - joyBY }
                    joyX = (dx / pr).coerceIn(-1f, 1f); joyY = (dy / pr).coerceIn(-1f, 1f)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val id = e.getPointerId(idx)
                if (id == joyId || act == MotionEvent.ACTION_CANCEL) { joyId = -1; joyX = 0f; joyY = 0f }
                if (id == actId || act == MotionEvent.ACTION_CANCEL) { actId = -1; attackHeld = false; pressedId = null }
            }
        }
    }

    private fun touchCraft(e: MotionEvent, act: Int, idx: Int) {
        val x = e.getX(idx) * sx; val y = e.getY(idx) * sx
        when (act) {
            MotionEvent.ACTION_DOWN -> { pressedId = hit(x, y)?.id; craftDown = if (x in listLeft..listRight && y in listTop..listBottom) 1 else -1; craftMoved = 0f; craftLY = y }
            MotionEvent.ACTION_MOVE -> {
                if (craftDown == 1) { val dy = y - craftLY; craftMoved += abs(dy); craftLY = y; if (craftMoved > d(8f)) { pressedId = null; craftScroll = (craftScroll - dy).coerceIn(0f, listMax) } }
            }
            MotionEvent.ACTION_UP -> { val b = hit(x, y); val pid = pressedId; pressedId = null; craftDown = -1; if (b != null && b.id == pid) onButton(b.id) }
            MotionEvent.ACTION_CANCEL -> { pressedId = null; craftDown = -1 }
        }
    }

    private fun touchMap(e: MotionEvent, act: Int, idx: Int) {
        val g = game ?: return
        when (act) {
            MotionEvent.ACTION_DOWN -> {
                val x = e.getX(idx) * sx; val y = e.getY(idx) * sx; val b = hit(x, y)
                pressedId = b?.id; pinching = false
                if (b == null) { dragId = e.getPointerId(idx); dragLX = x; dragLY = y; dragMoved = 0f }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.pointerCount == 2) { pinching = true; dragId = -1; pressedId = null
                    pinchD0 = hypot(e.getX(0) * sx - e.getX(1) * sx, e.getY(0) * sx - e.getY(1) * sx).coerceAtLeast(1f); pinchS0 = mapScale }
            }
            MotionEvent.ACTION_MOVE -> {
                if (pinching && e.pointerCount >= 2) {
                    val dd = hypot(e.getX(0) * sx - e.getX(1) * sx, e.getY(0) * sx - e.getY(1) * sx); mapScale = (pinchS0 * dd / pinchD0).coerceIn(d(1.0f), d(16f))
                } else if (dragId != -1) {
                    for (i in 0 until e.pointerCount) if (e.getPointerId(i) == dragId) {
                        val x = e.getX(i) * sx; val y = e.getY(i) * sx
                        mapCx -= (x - dragLX) / mapScale; mapCy -= (y - dragLY) / mapScale
                        dragMoved += abs(x - dragLX) + abs(y - dragLY); dragLX = x; dragLY = y
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> { if (pinching && e.pointerCount <= 2) pinching = false; dragId = -1 }
            MotionEvent.ACTION_UP -> {
                val x = e.getX(idx) * sx; val y = e.getY(idx) * sx
                val b = hit(x, y); val pid = pressedId; pressedId = null
                if (!pinching && b != null && b.id == pid) onButton(b.id)
                else if (!pinching && dragId != -1 && dragMoved < d(12f)) {
                    var best: Waypoint? = null; var bd = d(22f)
                    for (w in g.waypoints) { val wx2 = ((w.x - mapCx) * mapScale + W / 2).toFloat(); val wy2 = ((w.y - mapCy) * mapScale + H / 2).toFloat(); val dd = hypot(wx2 - x, wy2 - y); if (dd < bd) { bd = dd; best = w } }
                    selWp = best
                }
                dragId = -1; pinching = false
            }
            MotionEvent.ACTION_CANCEL -> { pressedId = null; dragId = -1; pinching = false }
        }
    }

    // ------------------------------------------------------------------ render
    private fun render(c: Canvas) {
        val list = ArrayList<UBtn>()
        when (scr) {
            Scr.TITLE -> drawTitle(c, list)
            Scr.PLAY -> { val g = game; if (g != null) { drawScene(c, g.world, g, g.p.x, g.p.y, H / 11.5f, true); drawHud(c, g, list) } }
            Scr.MAP -> { game?.let { drawMap(c, it, list) } }
            Scr.PAUSE -> { val g = game; if (g != null) { drawScene(c, g.world, g, g.p.x, g.p.y, H / 11.5f, true); drawHud(c, g, ArrayList()); dim(c, 160); drawPause(c, list) } }
            Scr.SETTINGS -> { val g = game; if (prevScr == Scr.PAUSE && g != null) { drawScene(c, g.world, g, g.p.x, g.p.y, H / 11.5f, true); dim(c, 175) } else drawTitleBg(c); drawSettings(c, list) }
            Scr.CRAFT -> { game?.let { drawBackdrop(c); drawCraft(c, it, list) } }
            Scr.ONLINE -> { drawBackdrop(c); drawOnline(c, list) }
        }
        if (confirm != null) drawConfirm(c, list)
        if (updOpen) drawUpdate(c, list)
        btns = list
    }
    private fun dim(c: Canvas, a: Int) { pp.shader = null; pp.style = Paint.Style.FILL; pp.color = argb(a, 6, 8, 22); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp) }
    private fun pressed(id: String) = pressedId == id

    /** Latar menu penuh layar: gradien + garis kisi neon (lebih hemat daripada merender dunia di belakang menu). */
    private fun drawBackdrop(c: Canvas) {
        pp.style = Paint.Style.FILL; pp.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(Pal.BG2, Pal.BG1, Pal.BG0), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp); pp.shader = null
        pp.style = Paint.Style.STROKE; pp.strokeWidth = 1f; pp.color = argb(16, 120, 160, 255)
        val st = d(36f); var x = (ut * 6 % st).toFloat(); while (x < W) { c.drawLine(x, 0f, x, H.toFloat(), pp); x += st }
        var y = 0f; while (y < H) { c.drawLine(0f, y, W.toFloat(), y, pp); y += st }
        pp.style = Paint.Style.FILL
        pp.shader = RadialGradient(W * .8f, H * .1f, W * .6f, argb(60, 139, 92, 255), 0, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp)
        pp.shader = RadialGradient(W * .1f, H * .95f, W * .5f, argb(46, 39, 229, 255), 0, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp); pp.shader = null
    }

    private fun wrap(s: String, maxW: Float, size: Float): List<String> {
        val out = ArrayList<String>(); var cur = ""
        for (w in s.split(' ')) { val t = if (cur.isEmpty()) w else "$cur $w"; if (ui.textW(t, size, false) > maxW && cur.isNotEmpty()) { out.add(cur); cur = w } else cur = t }
        if (cur.isNotEmpty()) out.add(cur); return out
    }

    // ---------------------------------------------------------------- dunia
    private fun nightFactor(h: Double): Float = when { h >= 21 || h < 4 -> 1f; h >= 19 -> ((h - 19) / 2).toFloat(); h < 6 -> ((6 - h) / 2).toFloat(); else -> 0f }
    private fun gAt(tx: Int, ty: Int): Int = gA[(ty - gy0) * gw + (tx - gx0)].toInt()
    private fun oAt(tx: Int, ty: Int): Int = oA[(ty - gy0) * gw + (tx - gx0)].toInt()
    private fun glowAt(c: Canvas, x: Float, y: Float, r: Float, a: Int) { glowP.alpha = a.coerceIn(0, 255); rf.set(x - r, y - r, x + r, y + r); src.set(0, 0, 128, 128); c.drawBitmap(art.glow, src, rf, glowP) }

    private fun drawScene(c: Canvas, w: World, g: Game?, camX: Double, camY: Double, tp: Float, withFx: Boolean) {
        val hw = W / 2f; val hh = H / 2f
        val tx0 = floor(camX - hw / tp).toInt() - 1; val tx1 = floor(camX + hw / tp).toInt() + 1
        val ty0 = floor(camY - hh / tp).toInt() - 1; val ty1 = floor(camY + hh / tp).toInt() + 3
        val cols = tx1 - tx0 + 3; val rows = ty1 - ty0 + 3
        if (gA.size < cols * rows) { gA = ByteArray(cols * rows); oA = ByteArray(cols * rows) }
        gw = cols; gx0 = tx0 - 1; gy0 = ty0 - 1
        w.fill(gx0, gy0, cols, rows, gA, oA)
        val ox = (hw - camX * tp).toFloat(); val oy = (hh - camY * tp).toFloat()
        val tick = ut; val fx = fxLevel
        pp.style = Paint.Style.FILL; pp.shader = null
        // 1. tanah
        for (ty in ty0..ty1) for (tx in tx0..tx1) {
            val gr = gAt(tx, ty)
            val v = ((tx * 73856093) xor (ty * 19349663)).ushr(5) and 3
            val bm = art.ground[gr][v] ?: continue
            val l = floor(tx * tp + ox).toInt(); val t = floor(ty * tp + oy).toInt()
            dst.set(l, t, floor((tx + 1) * tp + ox).toInt() + 1, floor((ty + 1) * tp + oy).toInt() + 1); src.set(0, 0, bm.width, bm.height)
            c.drawBitmap(bm, src, dst, smooth)
            if (fx >= 1) {
                val wat = G.isWater(gr); val e = tp * .12f
                for (k in 0 until 4) {
                    val ng = gAt(tx + (if (k == 0) -1 else if (k == 1) 1 else 0), ty + (if (k == 2) -1 else if (k == 3) 1 else 0))
                    if (ng == gr) continue
                    if (wat && !G.isWater(ng)) { pp.color = argb((90 + 40 * sin(tick * 2 + tx + ty)).toInt(), 255, 255, 255); edge(c, dst, k, e * 1.2f) }
                    else if (!wat && G.isWater(ng)) { pp.color = argb(120, 190, 160, 96); edge(c, dst, k, e) }
                    else if (!wat && !G.isWater(ng) && ng > gr) {
                        val bl = art.blend[ng][k] ?: continue
                        val bw = if (k < 2) tp * .34f else tp; val bh = if (k < 2) tp else tp * .34f
                        val l2 = if (k == 0) dst.left.toFloat() else if (k == 1) dst.right - bw else dst.left.toFloat(); val t2 = if (k == 2) dst.top.toFloat() else if (k == 3) dst.bottom - bh else dst.top.toFloat()
                        rf.set(l2, t2, l2 + bw, t2 + bh); src.set(0, 0, bl.width, bl.height); c.drawBitmap(bl, src, rf, smooth)
                    }
                }
                if (wat && fx >= 2) {
                    val hs = ((tx * 31 + ty * 17) and 15) / 15f
                    pp.color = argb(55, 255, 255, 255)
                    val off = ((sin(tick * 1.4 + hs * 6.28) * .5 + .5) * tp * .5f).toFloat()
                    c.drawRect(dst.left + tp * .12f + off * .6f, dst.top + tp * (.3f + hs * .3f), dst.left + tp * .45f + off * .6f, dst.top + tp * (.3f + hs * .3f) + max(1f, tp * .03f), pp)
                }
            }
        }
        // 2. hiasan datar
        for (ty in ty0..ty1) for (tx in tx0..tx1) {
            val o = oAt(tx, ty); if (o == O.FLOWER || o == O.TALL || o == O.STUMP || O.isCrop(o)) drawObj(c, o, tx, ty, tx * tp + ox, ty * tp + oy, tp)
        }
        // 3. benda tinggi + makhluk, urut per baris (y)
        entBuf.clear()
        if (g != null) {
            entBuf.add(g.p)
            for (m in g.mobs) if (abs(m.x - camX) < hw / tp + 3 && abs(m.y - camY) < hh / tp + 3) entBuf.add(m)
            for (a in g.arrows) entBuf.add(a)
            entBuf.sortWith(entCmp)
        }
        var ei = 0
        for (ty in ty0..ty1) {
            for (tx in tx0..tx1) {
                val o = oAt(tx, ty); if (o == O.NONE || o == O.FLOWER || o == O.TALL || o == O.STUMP || O.isCrop(o)) continue
                drawObj(c, o, tx, ty, tx * tp + ox, ty * tp + oy, tp)
            }
            while (ei < entBuf.size) {
                val e = entBuf[ei]
                if (floor(entY(e)).toInt() > ty) break
                when (e) { is Player -> drawPlayerEnt(c, e, (e.x * tp + ox).toFloat(), (e.y * tp + oy).toFloat(), tp)
                    is Mob -> drawMobEnt(c, e, (e.x * tp + ox).toFloat(), (e.y * tp + oy).toFloat(), tp)
                    is Arrow -> { c.save(); c.translate((e.x * tp + ox).toFloat(), (e.y * tp + oy).toFloat()); val s = tp / 16f; c.scale(s, s); art.arrow(c, e.vx.toFloat(), e.vy.toFloat()); c.restore() } }
                ei++
            }
        }
        // 4. malam + cahaya (obor, kristal, pemain)
        if (g != null) {
            val n = nightFactor(g.timeMin / 60.0)
            if (n > 0f) {
                pp.shader = null; pp.color = argb((n * (if (fx >= 1) 150 else 120)).toInt(), 8, 8, 44); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp)
                if (fx >= 1) {
                    val px = ((g.p.x - camX) * tp + hw).toFloat(); val py = ((g.p.y - camY) * tp + hh - tp).toFloat()
                    glowAt(c, px, py, tp * 5.2f, (n * 150).toInt())
                    glowAt(c, ((0.5 - camX) * tp + hw).toFloat(), ((-3.0 - camY) * tp + hh - tp).toFloat(), tp * 6f, (n * 200).toInt())
                    for (k in g.torches) { val tkx = (k shr 32).toInt(); val tky = k.toInt(); val sxp = ((tkx + .5 - camX) * tp + hw).toFloat(); val syp = ((tky + .5 - camY) * tp + hh - tp * .4f).toFloat()
                        if (sxp > -tp * 5 && sxp < W + tp * 5 && syp > -tp * 5 && syp < H + tp * 5) glowAt(c, sxp, syp, tp * (4.2f + .15f * sin(tick * 9 + tkx).toFloat()), (n * 230).toInt()) }
                }
            }
            // 5. teks melayang & partikel
            if (withFx) { val step = if (fx == 0) 2 else 1; var i = 0
                for (f in g.fx) { i++; if (f.text == null && step == 2 && i % 2 == 0) continue
                    val fxp = ((f.x - camX) * tp + hw).toFloat(); val fyp = ((f.y - camY) * tp + hh).toFloat(); val a = (255 * min(1.0, f.life / (f.max * .6))).toInt().coerceIn(0, 255)
                    if (f.text != null) ui.text(c, f.text, fxp, fyp, tp * .42f, (f.color and 0xFFFFFF) or (a shl 24), Paint.Align.CENTER, shadow = fx >= 1)
                    else { pp.color = (f.color and 0xFFFFFF) or (a shl 24); c.drawCircle(fxp, fyp, tp * .07f, pp) } } }
        }
    }
    private fun edge(c: Canvas, r: Rect, k: Int, t: Float) {
        when (k) { 0 -> c.drawRect(r.left.toFloat(), r.top.toFloat(), r.left + t, r.bottom.toFloat(), pp); 1 -> c.drawRect(r.right - t, r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), pp)
            2 -> c.drawRect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.top + t, pp); else -> c.drawRect(r.left.toFloat(), r.bottom - t, r.right.toFloat(), r.bottom.toFloat(), pp) }
    }
    private fun drawObj(c: Canvas, o: Int, tx: Int, ty: Int, sxp: Float, syp: Float, tp: Float) {
        val cxp = sxp + tp / 2; val bot = syp + tp * .95f
        if (o == O.CRYSTAL) { c.save(); c.translate(cxp, bot); val s = tp / 16f * 1.7f; c.scale(s, s); art.crystal(c, ut); c.restore(); return }
        val arr = art.objs[o] ?: return
        val v = (((tx * 73856093) xor (ty * 19349663)).ushr(7) and 255) % arr.size
        val bm = arr[v] ?: return
        val wd = bm.width / Art.OBJ.toFloat() * tp; val ht = bm.height / Art.OBJ.toFloat() * tp
        rf.set(cxp - wd / 2, bot - ht, cxp + wd / 2, bot)
        src.set(0, 0, bm.width, bm.height); c.drawBitmap(bm, src, rf, smooth)
        if (o == O.TORCH) { c.save(); c.translate(cxp, bot - tp * .52f); val s = tp / 16f; c.scale(s, s); art.flame(c, ut + tx * .7, 1.1f); c.restore() }
        else if (o == O.FURNACE && fxLevel >= 1) glowAt(c, cxp, bot - tp * .22f, tp * .55f, (120 + 50 * sin(ut * 9)).toInt())
        else if (o == O.DIAMOND && fxLevel >= 1) { val ph = (sin(ut * 3 + tx * 1.7 + ty) * .5 + .5).toFloat(); pp.style = Paint.Style.FILL; pp.color = argb((ph * 230).toInt(), 255, 255, 255); val sz = tp * .09f * (.6f + ph); val px = cxp + tp * .12f; val py = bot - tp * .5f
            path.reset(); path.moveTo(px, py - sz * 2); path.lineTo(px + sz * .5f, py - sz * .5f); path.lineTo(px + sz * 2, py); path.lineTo(px + sz * .5f, py + sz * .5f); path.lineTo(px, py + sz * 2); path.lineTo(px - sz * .5f, py + sz * .5f); path.lineTo(px - sz * 2, py); path.lineTo(px - sz * .5f, py - sz * .5f); path.close(); c.drawPath(path, pp) }
    }
    private fun drawPlayerEnt(c: Canvas, p: Player, x: Float, y: Float, tp: Float) {
        if (p.ivt > 0 && ((ut * 18).toInt() % 2 == 0)) return
        val sw = if (p.swing > 0) (1f - (p.swing / .36).toFloat()).coerceIn(0f, 1f) else 0f
        c.save(); c.translate(x, y); val s = tp / 16f; c.scale(s, s)
        val armor = game?.toolTier("armor") ?: 0
        art.person(c, p.dir, p.walk, p.moving, if (p.swing > 0) max(.02f, sw) else 0f, 0xFF5A3620.toInt(), if (armor >= 2) 0xFF9AA6C4.toInt() else if (armor == 1) 0xFF9A6A40.toInt() else 0xFF4A86C8.toInt(), 0xFFF3C9A0.toInt())
        c.restore()
    }
    private fun drawMobEnt(c: Canvas, m: Mob, x: Float, y: Float, tp: Float) {
        val d = m.def
        if (m.st == "wind") {
            if (m.kind == com.feynjf.daxia.game.MobKind.GOLEM) { pp.style = Paint.Style.FILL; pp.color = argb((70 + 50 * sin(m.t * 30)).toInt(), 255, 60, 60); rf.set(x - tp * 1.8f, y - tp * .35f, x + tp * 1.8f, y + tp * .35f); c.drawOval(rf, pp) }
            else if (m.cx != 0.0 || m.cy != 0.0) { if (m.kind != com.feynjf.daxia.game.MobKind.SKELETON && m.kind != com.feynjf.daxia.game.MobKind.ZOMBIE) { pp.style = Paint.Style.STROKE; pp.strokeWidth = tp * .12f; pp.color = argb(150, 255, 70, 70); pp.pathEffect = android.graphics.DashPathEffect(floatArrayOf(tp * .2f, tp * .2f), 0f); c.drawLine(x, y - tp * .1f, x + (m.cx * tp * 3.4).toFloat(), y - tp * .1f + (m.cy * tp * 3.4).toFloat(), pp); pp.pathEffect = null; pp.style = Paint.Style.FILL } }
        }
        if (m.kind == com.feynjf.daxia.game.MobKind.BLASTER && m.st == "fuse") { pp.style = Paint.Style.FILL; pp.color = argb(60 + (40 * sin(m.t * 25)).toInt(), 255, 80, 60); val rr = tp * 3.2f; rf.set(x - rr, y - rr * .4f, x + rr, y + rr * .4f); c.drawOval(rf, pp) }
        if (fxLevel >= 1) { pp.style = Paint.Style.FILL; pp.color = argb(55, 0, 0, 0); val sr = (d.r * 1.3).toFloat() * tp; rf.set(x - sr, y - sr * .28f, x + sr, y + sr * .28f); c.drawOval(rf, pp) }
        c.save(); c.translate(x, y); val s = tp / 16f; c.scale(s, s)
        art.mob(c, m)
        if (m.flash > 0) { pp.style = Paint.Style.FILL; pp.color = argb((160 * m.flash / .12).toInt().coerceIn(0, 160), 255, 255, 255); rf.set(-d.r.toFloat() * 16, -d.hgt.toFloat() * 16, d.r.toFloat() * 16, 0f); c.drawOval(rf, pp) }
        c.restore()
        if (m.hp < m.max) {
            val bw = tp * .95f; val by = y - (d.hgt * tp).toFloat() - tp * .28f
            pp.style = Paint.Style.FILL
            rf.set(x - bw / 2 - 1, by - 1, x + bw / 2 + 1, by + tp * .14f + 1); pp.color = argb(220, 10, 6, 24); c.drawRoundRect(rf, 3f, 3f, pp)
            rf.set(x - bw / 2, by, x - bw / 2 + max(2f, bw * m.hp / m.max), by + tp * .14f); pp.color = if (m.hp.toFloat() / m.max < .35f) 0xFFFF8A3A.toInt() else 0xFFFF5A6A.toInt(); c.drawRoundRect(rf, 3f, 3f, pp)
        }
        if (m.st == "wind" || m.st == "fuse") ui.text(c, "!", x, y - (d.hgt * tp).toFloat() - tp * .5f, tp * .6f, 0xFFFF4455.toInt(), Paint.Align.CENTER, shadow = false)
    }

    // ---------------------------------------------------------------- layar judul
    private fun drawTitleBg(c: Canvas) {
        val tp = H / 8.2f
        val cx = 30.0 * sin(ut * .045); val cy = -3.0 + 16.0 * sin(ut * .031 + 1.0)
        drawScene(c, titleGame.world, null, cx, cy, tp, false)
        pp.style = Paint.Style.FILL
        pp.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(argb(150, 6, 8, 26), argb(26, 6, 8, 26), argb(40, 6, 8, 26), argb(170, 6, 8, 26)), floatArrayOf(0f, .3f, .6f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp); pp.shader = null
    }

    private fun drawLogo(c: Canvas) {
        val cx = W / 2f
        val size = min(H * .17f, W * .095f)
        val ty = H * .065f + size * 1.35f
        val p = ui.p
        p.letterSpacing = .06f; p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD); p.textSize = size
        val ww = p.measureText("DAXIA")
        for (side in intArrayOf(-1, 1)) { c.save(); c.translate(cx + side * (ww / 2f + size * .95f), ty - size * .1f); val gs = size / 38f; c.scale(gs, gs); art.crystal(c, ut + side); c.restore() }
        p.letterSpacing = 0f
        ui.text(c, "WORLD OF", cx, ty - size * .98f, size * .3f, 0xFFBFD6FF.toInt(), Paint.Align.CENTER, serif = true, spacing = .38f)
        p.letterSpacing = .06f; p.textAlign = Paint.Align.CENTER; p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD); p.textSize = size
        p.style = Paint.Style.STROKE; p.strokeWidth = size * .14f; p.strokeJoin = Paint.Join.ROUND; p.color = 0xFF1B1048.toInt(); p.shader = null; p.setShadowLayer(size * .12f, 0f, size * .1f, 0xCC000000.toInt())
        c.drawText("DAXIA", cx, ty, p); p.clearShadowLayer()
        p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, ty - size * .8f, 0f, ty, intArrayOf(0xFFFFF4C0.toInt(), 0xFFFFC84A.toInt(), 0xFFE0861A.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        c.drawText("DAXIA", cx, ty, p); p.shader = null; p.letterSpacing = 0f; p.typeface = android.graphics.Typeface.DEFAULT
        // garis neon di bawah logo
        pp.style = Paint.Style.FILL; pp.shader = LinearGradient(cx - ww / 2, 0f, cx + ww / 2, 0f, intArrayOf(0, Pal.CYAN, Pal.VIOLET, Pal.MAGENTA, 0), floatArrayOf(0f, .25f, .5f, .75f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(cx - ww / 2, ty + size * .12f, cx + ww / 2, ty + size * .12f + d(2.2f), pp); pp.shader = null
        var ssz = max(d(11f), size * .24f); val maxW = W * .3f; val tw = ui.textW(splash, ssz); if (tw > maxW) ssz *= maxW / tw
        val pulse = 1f + .06f * sin(ut * 4.0).toFloat()
        c.save(); c.translate(cx + ww / 2f - size * .25f, ty + size * .36f); c.rotate(-14f); c.scale(pulse, pulse)
        ui.text(c, splash, 0f, 0f, ssz, 0xFFFFE640.toInt(), Paint.Align.CENTER)
        c.restore()
    }

    private fun drawTitle(c: Canvas, list: ArrayList<UBtn>) {
        drawTitleBg(c)
        drawLogo(c)
        c.save(); c.translate(W * .14f, H * .86f); val cs = H / 62f; c.scale(cs, cs); art.crystal(c, ut); c.restore()
        c.save(); c.translate(W * .85f, H * .86f); val ps = H / 82f; c.scale(ps, ps)
        art.person(c, 0, ut * 5, false, 0f, 0xFF5A3620.toInt(), 0xFF4A86C8.toInt(), 0xFFF3C9A0.toInt()); c.restore()
        val tagW = ui.textW("Daxi", d(14f)) + d(22f); val tagY = H * .86f - H * 32f / 82f - d(14f)
        rf.set(W * .85f - tagW / 2, tagY - d(17f), W * .85f + tagW / 2, tagY + d(8f)); pp.style = Paint.Style.FILL; pp.color = argb(170, 8, 10, 30); c.drawRoundRect(rf, d(6f), d(6f), pp)
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1f); pp.color = argb(160, 39, 229, 255); c.drawRoundRect(rf, d(6f), d(6f), pp); pp.style = Paint.Style.FILL
        ui.text(c, "Daxi", W * .85f, tagY, d(14f), 0xFFFFFFFF.toInt(), Paint.Align.CENTER, shadow = false)
        val gap = d(8f); val bw = min(W * .4f, d(380f)); val bh = min(d(50f), (H * .56f - 3 * gap) / 4f)
        val x0 = (W - bw) / 2; var y = H * .4f
        fun row(id: String, label: String, style: Int) { val b = UBtn(id, label, RectF(x0, y, x0 + bw, y + bh), style); list.add(b); ui.button(c, b, pressed(id), bh * .36f); y += bh + gap }
        row("play", if (hasSave) "Lanjutkan Dunia" else "Mulai Main", Style.GOLD)
        row("new", "Dunia Baru", Style.GLASS)
        row("classic", "Cerita Desa (Klasik)", Style.PURPLE)
        val half = (bw - gap) / 2
        val b1 = UBtn("settings", "Pengaturan", RectF(x0, y, x0 + half, y + bh)); val b2 = UBtn("quit", "Keluar", RectF(x0 + half + gap, y, x0 + bw, y + bh), Style.RED)
        list.add(b1); list.add(b2); ui.button(c, b1, pressed("settings"), bh * .34f); ui.button(c, b2, pressed("quit"), bh * .34f)
        val ub = UBtn("update", "Perbarui", RectF(d(14f), H - d(14f) - bh, d(14f) + d(120f), H - d(14f)), Style.TEAL, badge = updAvail); list.add(ub); ui.button(c, ub, pressed("update"), bh * .34f)
        // chip Online Status (Coming Soon)
        val ow = d(150f); val oh = min(d(38f), bh * .8f); val ob = UBtn("online", "Online", RectF(W - d(14f) - ow, d(14f), W - d(14f), d(14f) + oh), Style.GLASS); list.add(ob); ui.button(c, ob, pressed("online"), oh * .38f)
        val pulse = (.5 + .5 * sin(ut * 3)).toFloat(); pp.style = Paint.Style.FILL; pp.color = argb((120 + 120 * pulse).toInt(), 255, 184, 74); c.drawCircle(ob.r.left + d(14f), ob.r.centerY(), d(4.5f), pp)
        ui.chip(c, "SEGERA", ob.r.right - d(2f), ob.r.top - d(2f), d(9f), Pal.MAGENTA, 0xFFFFFFFF.toInt())
        ui.text(c, "© FeynJf", d(14f), H - d(14f) - bh - d(8f), d(11f), argb(190, 255, 255, 255), shadow = false, bold = false)
        ui.text(c, "World of Daxia v${host.versionName()} • Native", W - d(14f), H - d(12f), d(12f), argb(230, 255, 255, 255), Paint.Align.RIGHT, shadow = false)
    }

    // ---------------------------------------------------------------- HUD
    private fun drawHud(c: Canvas, g: Game, list: ArrayList<UBtn>) {
        val m = d(10f); val p = g.p
        rf.set(m, m, m + d(250f), m + d(96f)); ui.panel(c, rf, d(14f), 215)
        val pr = d(24f); val pcx = m + d(14f) + pr; val pcy = m + d(40f)
        pp.style = Paint.Style.FILL; pp.shader = LinearGradient(pcx, pcy - pr, pcx, pcy + pr, 0xFF2A2F72.toInt(), 0xFF0E1226.toInt(), Shader.TileMode.CLAMP); c.drawCircle(pcx, pcy, pr, pp); pp.shader = null
        c.save(); path.reset(); path.addCircle(pcx, pcy, pr, Path.Direction.CW); c.clipPath(path); val ps = pr / 8.2f; c.translate(pcx, pcy + 24f * ps); c.scale(ps, ps)
        art.person(c, 0, 0.0, false, 0f, 0xFF5A3620.toInt(), 0xFF4A86C8.toInt(), 0xFFF3C9A0.toInt()); c.restore()
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(2f); pp.shader = LinearGradient(pcx - pr, pcy - pr, pcx + pr, pcy + pr, Pal.CYAN, Pal.MAGENTA, Shader.TileMode.CLAMP); c.drawCircle(pcx, pcy, pr, pp); pp.shader = null; pp.style = Paint.Style.FILL
        val tx = pcx + pr + d(10f)
        ui.text(c, p.name.uppercase(), tx, m + d(22f), d(13f), Pal.TEXT, spacing = .08f, shadow = false)
        ui.chip(c, "LV ${p.lvl}", tx + ui.textW(p.name.uppercase(), d(13f)) + d(30f), m + d(18f), d(10f), Pal.CYAN, 0xFF03101C.toInt())
        // HP
        rf.set(tx, m + d(30f), tx + d(160f), m + d(43f)); ui.bar(c, rf, (p.hp / p.maxHp()).toFloat(), 0xFFFF8AA0.toInt(), 0xFFE0304C.toInt(), 10)
        ui.icon(c, "heart", tx - d(2f), m + d(36.5f), d(5f), 0xFFFF4D6A.toInt()); ui.text(c, "${Math.ceil(p.hp).toInt()}/${p.maxHp()}", rf.centerX(), rf.centerY() + d(3.5f), d(9.5f), 0xFFFFFFFF.toInt(), Paint.Align.CENTER, shadow = false)
        // Lapar
        rf.set(tx, m + d(47f), tx + d(160f), m + d(58f)); ui.bar(c, rf, (p.food / 100.0).toFloat(), 0xFFFFD27A.toInt(), 0xFFFF9A2E.toInt(), 10)
        ui.icon(c, "food", tx - d(2f), m + d(52.5f), d(5f), 0xFFFFB84A.toInt())
        // XP
        rf.set(tx, m + d(62f), tx + d(160f), m + d(67f)); ui.bar(c, rf, p.xp.toFloat() / p.xpNeed(), 0xFF7BF0FF.toInt(), 0xFF27E5FF.toInt(), 1)
        ui.icon(c, "coin", tx + d(7f), m + d(82f), d(6.5f), 0); ui.text(c, "${p.coins}", tx + d(20f), m + d(87f), d(13f), 0xFFFFE08A.toInt(), shadow = false)
        // jam & koordinat
        val cw = d(210f); rf.set((W - cw) / 2, m, (W + cw) / 2, m + d(44f)); ui.panel(c, rf, d(10f), 205)
        val hh = g.hour; val mm = (g.timeMin % 60).toInt()
        ui.text(c, "HARI ${g.day}  •  %02d:%02d".format(hh, mm) + (if (g.isNight) "  ☾" else "  ☀"), W / 2f, m + d(19f), d(13f), Pal.TEXT, Paint.Align.CENTER, spacing = .06f, shadow = false)
        val gnd = g.world.groundAt(floor(p.x).toInt(), floor(p.y).toInt())
        ui.text(c, "X ${floor(p.x).toInt()}  Y ${floor(p.y).toInt()}  •  ${ui.biomeName(gnd)}", W / 2f, m + d(36f), d(10f), Pal.MUTED, Paint.Align.CENTER, bold = false, shadow = false)
        // minimap + tombol
        val ms = d(112f); val mr = RectF(W - m - ms, m, W - m, m + ms)
        drawMinimap(c, g, mr); list.add(UBtn("map", "", mr))
        val bs = d(44f); var bx = mr.left - d(8f)
        for ((id, ic) in listOf("pause" to "pause", "bag" to "bag", "map" to "map")) { val b = UBtn(id, "", RectF(bx - bs, m, bx, m + bs), Style.ROUND, ic); list.add(b); ui.button(c, b, false); bx -= bs + d(8f) }
        // toast
        var ty = m + d(54f)
        for (t in g.toasts) { val a = (255 * min(1.0, t.life / .6)).toInt().coerceIn(0, 255); val s = d(12.5f); val tw = min(W * .8f, ui.textW(t.text, s) + d(30f))
            rf.set((W - tw) / 2, ty, (W + tw) / 2, ty + d(27f)); pp.style = Paint.Style.FILL; pp.color = argb(a * 205 / 255, 8, 10, 30); c.drawRoundRect(rf, d(8f), d(8f), pp)
            pp.color = (t.color and 0xFFFFFF) or (a shl 24); c.drawRect(rf.left, rf.top + d(4f), rf.left + d(3f), rf.bottom - d(4f), pp)
            ui.text(c, t.text, W / 2f, ty + d(18f), s, (t.color and 0xFFFFFF) or (a shl 24), Paint.Align.CENTER, shadow = false); ty += d(31f) }
        // hotbar
        val hb = g.hotbar(); val n = hb.size; val gap = d(6f); val ss = min(d(46f), (W - d(330f) - gap * 7) / 8f).coerceAtLeast(d(34f)); val total = n * ss + (n - 1) * gap
        var hx = (W - total) / 2; val hy = H - m - ss
        for ((i, id) in hb.withIndex()) {
            rf.set(hx, hy, hx + ss, hy + ss); val it = Items.all[id]
            ui.slot(c, rf, g.p.sel == i, it?.rarity ?: 0, false)
            if (id == "hand") ui.icon(c, "hand", rf.centerX(), rf.centerY(), ss * .28f, 0xFFEAF0FF.toInt()) else ui.item(c, id, rf.centerX(), rf.centerY() - d(1f), ss * .27f)
            if (id != "hand") ui.text(c, "${g.p.count(id)}", rf.right - d(4f), rf.bottom - d(4f), d(10.5f), 0xFFFFFFFF.toInt(), Paint.Align.RIGHT, shadow = false)
            list.add(UBtn("slot$i", "", RectF(rf))); hx += ss + gap
        }
        val sel = g.selectedId(); if (sel != "hand") ui.text(c, Items.name(sel).uppercase(), W / 2f, hy - d(6f), d(10.5f), Pal.CYAN, Paint.Align.CENTER, spacing = .08f, shadow = false)
        // tombol aksi
        val ab = d(80f); val ar = RectF(W - m - ab - d(8f), H - m - ab - d(14f), W - m - d(8f), H - m - d(14f))
        val st = Items.all[sel]?.type; val actStyle = when (st) { IType.FOOD -> Style.TEAL; IType.PLACE -> Style.PURPLE; else -> Style.GOLD }
        val act = UBtn("act", "", ar, Style.ROUND.let { actStyle }, if (sel == "hand") "axe" else sel); list.add(act); ui.button(c, act, attackHeld || pressedId == "act")
        // joystick
        val jr = (56f + joySize * 12f) * dens
        val jx0 = if (joyId != -1) joyBX else d(24f) + jr + d(14f); val jy0 = if (joyId != -1) joyBY else H - d(24f) - jr - d(6f)
        pp.style = Paint.Style.FILL; pp.color = argb(if (joyId != -1) 60 else 30, 120, 180, 255); c.drawCircle(jx0, jy0, jr, pp)
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(2f); pp.color = argb(if (joyId != -1) 170 else 80, 39, 229, 255); c.drawCircle(jx0, jy0, jr, pp)
        pp.style = Paint.Style.FILL; pp.color = argb(if (joyId != -1) 235 else 120, 200, 240, 255); c.drawCircle(jx0 + joyX * jr * .7f, jy0 + joyY * jr * .7f, jr * .42f, pp)
        if (p.ivt > .5) { pp.shader = RadialGradient(W / 2f, H / 2f, max(W, H) * .95f, argb(0, 255, 40, 60), argb(((p.ivt - .5) * 600).toInt().coerceIn(0, 140), 255, 30, 50), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp); pp.shader = null }
        if ((p.hp < p.maxHp() * .3 || p.food <= 0) && !g.fainted) { val a = (36 + 28 * sin(ut * 5)).toInt(); pp.shader = RadialGradient(W / 2f, H / 2f, max(W, H) * .7f, 0, argb(a, 255, 30, 50), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), pp); pp.shader = null }
        if (g.fainted) {
            dim(c, 200); ui.text(c, "KAMU PINGSAN", W / 2f, H * .38f, min(H * .1f, d(34f)), Pal.RED, Paint.Align.CENTER, spacing = .12f)
            ui.text(c, "Kamu akan bangun kembali di titik terakhir yang aman.", W / 2f, H * .38f + d(30f), d(14f), Pal.TEXT, Paint.Align.CENTER, bold = false, shadow = false)
            val wb = UBtn("wake", "Bangun", RectF(W / 2f - d(130f), H * .55f, W / 2f + d(130f), H * .55f + d(50f)), Style.GOLD); list.add(wb); ui.button(c, wb, pressed("wake"))
        }
    }

    // ---------------------------------------------------------------- minimap & peta
    private fun cellBmp(w: World, cx: Int, cy: Int): Bitmap {
        val key = w.tileKey(cx, cy)
        cellCache[key]?.let { return it }
        if (cellCache.size > 3500) cellCache.clear()
        val bm = Bitmap.createBitmap(Game.MAP_CELL, Game.MAP_CELL, Bitmap.Config.ARGB_8888); val px = IntArray(Game.MAP_CELL * Game.MAP_CELL)
        for (y in 0 until Game.MAP_CELL) for (x in 0 until Game.MAP_CELL) px[y * Game.MAP_CELL + x] = w.mapColor(cx * Game.MAP_CELL + x, cy * Game.MAP_CELL + y)
        bm.setPixels(px, 0, Game.MAP_CELL, 0, 0, Game.MAP_CELL, Game.MAP_CELL); cellCache[key] = bm; return bm
    }
    private fun drawCells(c: Canvas, g: Game, cxw: Double, cyw: Double, s: Float, left: Float, top: Float, right: Float, bottom: Float) {
        val sxp = (left + right) / 2; val syp = (top + bottom) / 2
        val x0 = floor(cxw - (sxp - left) / s).toInt(); val x1 = floor(cxw + (right - sxp) / s).toInt()
        val y0 = floor(cyw - (syp - top) / s).toInt(); val y1 = floor(cyw + (bottom - syp) / s).toInt()
        val c0x = Math.floorDiv(x0, Game.MAP_CELL); val c1x = Math.floorDiv(x1, Game.MAP_CELL); val c0y = Math.floorDiv(y0, Game.MAP_CELL); val c1y = Math.floorDiv(y1, Game.MAP_CELL)
        for (cy in c0y..c1y) for (cx in c0x..c1x) {
            if (!g.explored.contains(g.cellKey(cx, cy))) continue
            val bm = cellBmp(g.world, cx, cy)
            val l = ((cx * Game.MAP_CELL - cxw) * s + sxp).toFloat(); val t = ((cy * Game.MAP_CELL - cyw) * s + syp).toFloat(); val sz = Game.MAP_CELL * s
            rf2.set(floor(l), floor(t), floor(l + sz) + 1f, floor(t + sz) + 1f); src.set(0, 0, bm.width, bm.height); c.drawBitmap(bm, src, rf2, nearest)
        }
    }
    private fun drawMinimap(c: Canvas, g: Game, r: RectF) {
        val rad = d(12f)
        pp.style = Paint.Style.FILL; pp.shader = null; pp.color = 0xFF080A1C.toInt(); c.drawRoundRect(r, rad, rad, pp)
        c.save(); path.reset(); path.addRoundRect(r, rad, rad, Path.Direction.CW); c.clipPath(path)
        val s = r.width() / 56f
        drawCells(c, g, g.p.x, g.p.y, s, r.left, r.top, r.right, r.bottom)
        val cx = r.centerX(); val cy = r.centerY()
        fun pos(x: Double, y: Double) = floatArrayOf(((x - g.p.x) * s + cx).toFloat(), ((y - g.p.y) * s + cy).toFloat())
        val h = pos(0.0, -3.0); pp.color = 0xFFFFD54F.toInt(); c.drawRect(h[0] - d(3f), h[1] - d(3f), h[0] + d(3f), h[1] + d(3f), pp)
        for (w in g.waypoints) { val q = pos(w.x, w.y); pp.color = w.color; c.drawCircle(q[0], q[1], d(3f), pp) }
        for (mb in g.mobs) { val q = pos(mb.x, mb.y); if (r.contains(q[0], q[1])) { pp.color = if (mb.def.passive) 0xFF8BF6A8.toInt() else 0xFFFF4D5E.toInt(); c.drawCircle(q[0], q[1], d(2.2f), pp) } }
        c.save(); c.translate(cx, cy); c.rotate(when (g.p.dir) { 0 -> 180f; 1 -> 270f; 2 -> 90f; else -> 0f })
        path.reset(); path.moveTo(0f, -d(6f)); path.lineTo(d(4.5f), d(4f)); path.lineTo(0f, d(2f)); path.lineTo(-d(4.5f), d(4f)); path.close(); pp.color = 0xFFFFFFFF.toInt(); c.drawPath(path, pp); pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1f); pp.color = 0xFF0E1226.toInt(); c.drawPath(path, pp); pp.style = Paint.Style.FILL
        c.restore(); c.restore()
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1.8f); pp.shader = LinearGradient(r.left, r.top, r.right, r.bottom, Pal.CYAN, Pal.MAGENTA, Shader.TileMode.CLAMP); c.drawRoundRect(r, rad, rad, pp); pp.shader = null; pp.style = Paint.Style.FILL
        ui.text(c, "U", r.centerX(), r.top + d(13f), d(10f), 0xFFFFFFFF.toInt(), Paint.Align.CENTER, shadow = false)
    }

    private fun drawMap(c: Canvas, g: Game, list: ArrayList<UBtn>) {
        drawBackdrop(c)
        val s = mapScale
        val step = if (s < d(2.2f)) 256 else 64
        pp.style = Paint.Style.STROKE; pp.strokeWidth = 1f; pp.color = argb(30, 39, 229, 255)
        val gx0m = floor((mapCx - W / 2 / s) / step).toInt(); val gx1m = floor((mapCx + W / 2 / s) / step).toInt() + 1
        for (gx in gx0m..gx1m) { val x = ((gx * step - mapCx) * s + W / 2).toFloat(); c.drawLine(x, 0f, x, H.toFloat(), pp) }
        val gy0m = floor((mapCy - H / 2 / s) / step).toInt(); val gy1m = floor((mapCy + H / 2 / s) / step).toInt() + 1
        for (gy in gy0m..gy1m) { val y = ((gy * step - mapCy) * s + H / 2).toFloat(); c.drawLine(0f, y, W.toFloat(), y, pp) }
        pp.style = Paint.Style.FILL
        drawCells(c, g, mapCx, mapCy, s, 0f, 0f, W.toFloat(), H.toFloat())
        fun msx(x: Double) = ((x - mapCx) * s + W / 2).toFloat()
        fun msy(y: Double) = ((y - mapCy) * s + H / 2).toFloat()
        val hx = msx(0.0); val hy = msy(-3.0); ui.icon(c, "star", hx, hy, d(9f), 0xFFFFD54F.toInt())
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1.5f); pp.color = argb(160, 77, 255, 166); pp.pathEffect = android.graphics.DashPathEffect(floatArrayOf(d(6f), d(5f)), 0f); c.drawCircle(hx, hy, (SAFE_RADIUS * s).toFloat(), pp); pp.pathEffect = null; pp.style = Paint.Style.FILL
        for (w in g.waypoints) {
            val x = msx(w.x); val y = msy(w.y); val sel = w === selWp
            pp.color = argb(200, 20, 10, 40); c.drawRect(x - d(1.2f), y - d(18f), x + d(1.2f), y, pp)
            path.reset(); path.moveTo(x + d(1.2f), y - d(18f)); path.lineTo(x + d(13f), y - d(13f)); path.lineTo(x + d(1.2f), y - d(8f)); path.close(); pp.color = w.color; c.drawPath(path, pp)
            if (sel) { pp.style = Paint.Style.STROKE; pp.strokeWidth = d(2f); pp.color = 0xFFFFFFFF.toInt(); c.drawCircle(x, y - d(8f), d(15f), pp); pp.style = Paint.Style.FILL }
            if (sel || s > d(5f)) ui.text(c, w.name, x + d(16f), y - d(10f), d(11f), 0xFFFFFFFF.toInt())
        }
        for (mb in g.mobs) { pp.color = if (mb.def.passive) 0xFF8BF6A8.toInt() else 0xFFFF4D5E.toInt(); c.drawCircle(msx(mb.x), msy(mb.y), d(2.6f), pp) }
        val px = msx(g.p.x); val py = msy(g.p.y)
        c.save(); c.translate(px, py); c.rotate(when (g.p.dir) { 0 -> 180f; 1 -> 270f; 2 -> 90f; else -> 0f })
        path.reset(); path.moveTo(0f, -d(10f)); path.lineTo(d(7f), d(7f)); path.lineTo(0f, d(3.5f)); path.lineTo(-d(7f), d(7f)); path.close(); pp.color = 0xFFFFFFFF.toInt(); c.drawPath(path, pp)
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1.6f); pp.color = 0xFF0E1226.toInt(); c.drawPath(path, pp); pp.style = Paint.Style.FILL; c.restore()
        rf.set(d(12f), d(10f), W - d(12f), d(52f)); ui.panel(c, rf, d(12f), 215)
        ui.text(c, "PETA DUNIA", d(28f), d(37f), d(17f), Pal.CYAN, spacing = .12f, shadow = false)
        ui.text(c, "Pusat: X ${mapCx.toInt()}  Y ${mapCy.toInt()}   •   Dijelajahi: ${g.explored.size} area   •   Dunia tanpa batas", W - d(28f), d(36f), d(11.5f), Pal.MUTED, Paint.Align.RIGHT, bold = false, shadow = false)
        val bh = d(44f); val by = H - d(12f) - bh; var bx = d(12f)
        fun add(id: String, label: String, w: Float, style: Int) { val b = UBtn(id, label, RectF(bx, by, bx + w, by + bh), style); list.add(b); ui.button(c, b, pressed(id), d(13f)); bx += w + d(8f) }
        add("mapclose", "Tutup", d(100f), Style.GOLD); add("mapcenter", "Pusat", d(92f), Style.GLASS); add("wphome", "Ke Kristal", d(112f), Style.GLASS); add("mapwp", "+ Penanda", d(118f), Style.TEAL)
        if (selWp != null) add("wpdel", "Hapus", d(92f), Style.RED)
        ui.text(c, "Geser untuk menggeser • cubit untuk zoom • ketuk bendera untuk memilih", W / 2f, d(70f), d(11f), argb(210, 200, 220, 255), Paint.Align.CENTER, bold = false, shadow = false)
    }

    // ---------------------------------------------------------------- menu
    private fun drawPause(c: Canvas, list: ArrayList<UBtn>) {
        val pw = min(W * .9f, d(430f)); val bh = d(46f); val gap = d(10f); val ph = d(66f) + 3 * bh + 2 * gap + d(24f)
        rf.set((W - pw) / 2, (H - ph) / 2, (W + pw) / 2, (H + ph) / 2); ui.panel(c, rf, d(16f))
        ui.text(c, "JEDA", W / 2f, rf.top + d(40f), d(22f), Pal.CYAN, Paint.Align.CENTER, spacing = .25f, shadow = false)
        val x0 = rf.left + d(20f); val colW = (pw - d(40f) - gap) / 2; var y = rf.top + d(58f)
        fun cell(i: Int, id: String, label: String, st: Int) { val col = i % 2; val row = i / 2; val b = UBtn(id, label, RectF(x0 + col * (colW + gap), y + row * (bh + gap), x0 + col * (colW + gap) + colW, y + row * (bh + gap) + bh), st); list.add(b); ui.button(c, b, pressed(id), d(14f)) }
        cell(0, "resume", "Lanjut Main", Style.GOLD); cell(1, "bag", "Tas & Kerajinan", Style.GLASS); cell(2, "map", "Peta", Style.GLASS); cell(3, "online", "Online", Style.GLASS); cell(4, "settings", "Pengaturan", Style.GLASS); cell(5, "totitle", "Simpan & Judul", Style.RED)
    }

    private fun drawSettings(c: Canvas, list: ArrayList<UBtn>) {
        val pw = min(W * .86f, d(500f)); val rh = min(d(42f), (H - d(130f)) / 7f); val ph = d(54f) + rh * 6 + d(54f)
        rf.set((W - pw) / 2, (H - ph) / 2, (W + pw) / 2, (H + ph) / 2); ui.panel(c, rf, d(16f))
        ui.text(c, "PENGATURAN", W / 2f, rf.top + d(36f), d(20f), Pal.CYAN, Paint.Align.CENTER, spacing = .2f, shadow = false)
        var y = rf.top + d(48f); val xl = rf.left + d(24f); val xr = rf.right - d(24f); val bw = d(136f); val bh = rh - d(8f)
        fun label(s: String) = ui.text(c, s, xl, y + rh / 2 + d(5f), d(14f), Pal.TEXT, shadow = false)
        fun ctl(id: String, txt: String, st: Int = Style.GLASS) { val b = UBtn(id, txt, RectF(xr - bw, y + d(4f), xr, y + d(4f) + bh), st); list.add(b); ui.button(c, b, pressed(id), d(12.5f)); y += rh }
        label("Suara"); ctl("snd", if (sound) "Nyala" else "Mati", if (sound) Style.TEAL else Style.GLASS)
        label("Kualitas grafis"); ctl("qual", arrayOf("Otomatis", "Tinggi", "Hemat")[quality])
        label("Efek visual"); ctl("fxm", arrayOf("Otomatis", "Tinggi", "Sedang", "Rendah")[fxMode])
        label("Batas FPS"); ctl("fps", arrayOf("Otomatis", "30", "60")[fpsPref])
        label("Ukuran joystick"); val sb = bh
        val bm = UBtn("joy-", "-", RectF(xr - bw, y + d(4f), xr - bw + sb, y + d(4f) + sb), Style.GLASS); val bp = UBtn("joy+", "+", RectF(xr - sb, y + d(4f), xr, y + d(4f) + sb), Style.GLASS)
        list.add(bm); list.add(bp); ui.button(c, bm, pressed("joy-"), d(18f)); ui.button(c, bp, pressed("joy+"), d(18f))
        ui.text(c, arrayOf("Kecil", "Sedang", "Besar")[joySize], (bm.r.right + bp.r.left) / 2, y + d(4f) + sb * .65f, d(12.5f), Pal.TEXT, Paint.Align.CENTER, shadow = false); y += rh
        label("Versi ${host.versionName()}"); val b = UBtn("checkupd", "Cek pembaruan", RectF(xr - bw - d(24f), y + d(4f), xr, y + d(4f) + bh), Style.TEAL, badge = updAvail); list.add(b); ui.button(c, b, pressed("checkupd"), d(12f)); y += rh
        val info = "Efek aktif sekarang: " + arrayOf("Rendah", "Sedang", "Tinggi")[fxLevel] + "  •  FPS maks " + (if (scr == Scr.PLAY) targetFps else min(targetFps, 30))
        ui.text(c, info, rf.left + d(24f), rf.bottom - d(20f), d(10f), Pal.MUTED, bold = false, shadow = false)
        val bk = UBtn("back", "Kembali", RectF(rf.right - d(24f) - d(130f), rf.bottom - d(46f), rf.right - d(24f), rf.bottom - d(10f)), Style.GOLD); list.add(bk); ui.button(c, bk, pressed("back"), d(13f))
    }

    // ---------------------------------------------------------------- tas & kerajinan
    private fun drawCraft(c: Canvas, g: Game, list: ArrayList<UBtn>) {
        val pw = min(W - d(20f), d(800f)); val ph = min(H - d(16f), d(360f)); val l = (W - pw) / 2; val t = (H - ph) / 2
        rf.set(l, t, l + pw, t + ph); ui.panel(c, rf, d(16f), 235)
        ui.text(c, "TAS & KERAJINAN", l + d(24f), t + d(34f), d(17f), Pal.CYAN, spacing = .16f, shadow = false)
        val cl = UBtn("craftclose", "Tutup", RectF(l + pw - d(24f) - d(96f), t + d(14f), l + pw - d(24f), t + d(14f) + d(34f)), Style.RED); list.add(cl); ui.button(c, cl, pressed("craftclose"), d(12f))
        val leftW = pw * .42f
        val tb0 = UBtn("tab0", "Kerajinan", RectF(l + d(24f), t + d(56f), l + d(24f) + leftW / 2 - d(4f), t + d(56f) + d(34f)), if (craftTab == 0) Style.GOLD else Style.GLASS)
        val tb1 = UBtn("tab1", "Tas", RectF(l + d(24f) + leftW / 2 + d(4f), t + d(56f), l + d(24f) + leftW, t + d(56f) + d(34f)), if (craftTab == 1) Style.GOLD else Style.GLASS)
        list.add(tb0); list.add(tb1); ui.button(c, tb0, pressed("tab0"), d(12f)); ui.button(c, tb1, pressed("tab1"), d(12f))
        listLeft = l + d(24f); listRight = l + d(24f) + leftW; listTop = t + d(100f); listBottom = t + ph - d(16f)
        val rowH = d(44f)
        val entries: List<String> = if (craftTab == 0) Items.recipes.indices.map { "rec$it" } else Items.all.keys.filter { g.p.count(it) > 0 }.map { "inv$it" }
        listMax = max(0f, entries.size * rowH - (listBottom - listTop))
        craftScroll = craftScroll.coerceIn(0f, listMax)
        c.save(); c.clipRect(listLeft - d(2f), listTop, listRight + d(2f), listBottom)
        for ((i, e) in entries.withIndex()) {
            val ry = listTop + i * rowH - craftScroll; if (ry + rowH < listTop || ry > listBottom) continue
            rf.set(listLeft, ry + d(2f), listRight, ry + rowH - d(2f))
            val isRec = e.startsWith("rec"); val rIdx = if (isRec) e.substring(3).toInt() else -1; val iid = if (isRec) Items.recipes[rIdx].out else e.substring(3)
            val sel = if (isRec) craftSel == rIdx else invSel == iid
            val ok = if (isRec) g.canCraft(Items.recipes[rIdx]) else true
            pp.style = Paint.Style.FILL; pp.color = if (sel) argb(210, 28, 60, 110) else argb(150, 14, 18, 44); c.drawRoundRect(rf, d(7f), d(7f), pp)
            pp.style = Paint.Style.STROKE; pp.strokeWidth = if (sel) d(1.8f) else d(1f); pp.color = if (sel) Pal.CYAN else argb(80, 140, 170, 255); c.drawRoundRect(rf, d(7f), d(7f), pp); pp.style = Paint.Style.FILL
            ui.item(c, iid, rf.left + d(22f), rf.centerY(), d(11f))
            ui.text(c, Items.name(iid), rf.left + d(42f), rf.centerY() + d(5f), d(13f), if (ok) Pal.TEXT else Pal.MUTED, shadow = false)
            if (isRec) { if (ok) { pp.color = Pal.GREEN; c.drawCircle(rf.right - d(12f), rf.centerY(), d(4f), pp) } else { val st = Items.recipes[rIdx].station; if (st > 0) ui.text(c, if (st == 1) "MEJA" else "TUNGKU", rf.right - d(8f), rf.centerY() + d(4f), d(9f), Pal.MUTED, Paint.Align.RIGHT, shadow = false) } }
            else ui.text(c, "x${g.p.count(iid)}", rf.right - d(10f), rf.centerY() + d(5f), d(13f), Pal.AMBER, Paint.Align.RIGHT, shadow = false)
            val vis = RectF(rf.left, max(rf.top, listTop), rf.right, min(rf.bottom, listBottom))
            if (vis.height() > 4f) list.add(UBtn(e, "", vis))
        }
        c.restore()
        if (entries.isEmpty()) ui.text(c, "Tas kosong. Tebang pohon & jelajahi!", (listLeft + listRight) / 2, listTop + d(40f), d(12f), Pal.MUTED, Paint.Align.CENTER, bold = false, shadow = false)
        // detail
        val dl = listRight + d(20f); val dr = l + pw - d(24f); val dtp = t + d(64f)
        pp.style = Paint.Style.FILL; pp.color = argb(70, 140, 170, 255); c.drawRect(dl - d(10f), dtp, dl - d(9f), t + ph - d(16f), pp)
        val showId: String? = if (craftTab == 0) Items.recipes.getOrNull(craftSel)?.out else invSel?.takeIf { g.p.count(it) > 0 }
        if (showId == null) { ui.text(c, "Pilih item di daftar.", (dl + dr) / 2, t + ph / 2, d(13f), Pal.MUTED, Paint.Align.CENTER, bold = false, shadow = false); return }
        val it = Items.all[showId]!!
        rf.set(dl, dtp, dl + d(56f), dtp + d(56f)); ui.slot(c, rf, false, it.rarity, false); ui.item(c, showId, rf.centerX(), rf.centerY(), d(15f))
        ui.text(c, it.name.uppercase(), dl + d(68f), dtp + d(22f), d(15f), Pal.TEXT, spacing = .05f, shadow = false)
        ui.text(c, arrayOf("BIASA", "LANGKA", "EPIK")[it.rarity], dl + d(68f), dtp + d(40f), d(10f), Pal.rarity[it.rarity], spacing = .12f, shadow = false)
        var yy = dtp + d(74f)
        val info = ArrayList<String>(); if (it.desc.isNotEmpty()) info.add(it.desc)
        when (it.type) { IType.TOOL, IType.WEAPON -> info.add("Tingkat: ${Items.tierName[it.tier.coerceIn(0, 4)]}" + (if (it.cat == "pick") " — " + (if (it.tier == 1) "bisa menambang batu & batu bara" else if (it.tier == 2) "bisa menambang bijih besi" else "bisa menambang emas & berlian") else ""))
            IType.FOOD -> info.add("Mengisi lapar +${it.food}"); IType.PLACE -> info.add("Bisa dipasang di depanmu."); else -> {} }
        for (ln in info) for (w in wrap(ln, dr - dl, d(11.5f))) { ui.text(c, w, dl, yy, d(11.5f), Pal.MUTED, bold = false, shadow = false); yy += d(15f) }
        if (craftTab == 0) {
            val r = Items.recipes[craftSel]; yy += d(6f); ui.text(c, "BAHAN", dl, yy, d(10f), Pal.CYAN, spacing = .15f, shadow = false); yy += d(8f)
            for ((id, need) in r.inputs) { val have = g.p.count(id); ui.item(c, id, dl + d(10f), yy + d(10f), d(8f)); ui.text(c, Items.name(id), dl + d(26f), yy + d(14f), d(12f), Pal.TEXT, shadow = false)
                ui.text(c, "$have / $need", dr, yy + d(14f), d(12f), if (have >= need) Pal.GREEN else Pal.RED, Paint.Align.RIGHT, shadow = false); yy += d(22f) }
            if (r.station > 0) { val near = if (r.station == 1) g.near(O.WORKBENCH) else g.near(O.FURNACE); ui.text(c, (if (r.station == 1) "Meja Kerja" else "Tungku") + (if (near) " — ada di dekatmu" else " — tidak di dekatmu"), dl, yy + d(12f), d(11.5f), if (near) Pal.GREEN else Pal.AMBER, shadow = false) }
            val mk = UBtn("craftdo", "Buat", RectF(dr - d(150f), t + ph - d(56f), dr, t + ph - d(16f)), Style.GOLD, enabled = g.canCraft(r)); list.add(mk); ui.button(c, mk, pressed("craftdo"), d(14f))
            ui.text(c, "Hasil: ${r.qty}x", dl, t + ph - d(30f), d(11.5f), Pal.MUTED, bold = false, shadow = false)
        } else if (it.type == IType.FOOD || it.type == IType.PLACE) {
            val b = UBtn("invuse", if (it.type == IType.FOOD) "Makan" else "Pilih di hotbar", RectF(dr - d(170f), t + ph - d(56f), dr, t + ph - d(16f)), if (it.type == IType.FOOD) Style.TEAL else Style.PURPLE); list.add(b); ui.button(c, b, pressed("invuse"), d(13f))
        }
    }

    // ---------------------------------------------------------------- online status (segera)
    private fun drawOnline(c: Canvas, list: ArrayList<UBtn>) {
        val pw = min(W - d(20f), d(780f)); val ph = min(H - d(16f), d(350f)); val l = (W - pw) / 2; val t = (H - ph) / 2
        rf.set(l, t, l + pw, t + ph); ui.panel(c, rf, d(16f), 235)
        ui.text(c, "ONLINE STATUS", l + d(24f), t + d(36f), d(18f), Pal.CYAN, spacing = .18f, shadow = false)
        ui.chip(c, "SEGERA HADIR", l + pw - d(100f), t + d(30f), d(11f), Pal.MAGENTA, 0xFFFFFFFF.toInt())
        // kartu server
        val sl = l + d(24f); val st = t + d(60f); val sw = pw * .36f; val sh = ph - d(60f) - d(66f)
        rf.set(sl, st, sl + sw, st + sh); ui.panel(c, rf, d(10f), 200)
        val pulse = (.5 + .5 * sin(ut * 3)).toFloat()
        pp.style = Paint.Style.FILL; pp.color = argb((90 + 150 * pulse).toInt(), 255, 184, 74); c.drawCircle(sl + d(24f), st + d(28f), d(6f), pp)
        pp.style = Paint.Style.STROKE; pp.strokeWidth = d(1.5f); pp.color = argb((120 * (1 - pulse)).toInt(), 255, 184, 74); c.drawCircle(sl + d(24f), st + d(28f), d(6f + 10f * pulse), pp); pp.style = Paint.Style.FILL
        ui.text(c, "SERVER DAXIA", sl + d(40f), st + d(32f), d(13f), Pal.TEXT, spacing = .1f, shadow = false)
        val rows = listOf("Status" to "OFFLINE", "Pemain online" to "—", "Ping" to "—", "Wilayah" to "—", "Versi" to host.versionName())
        var yy = st + d(56f)
        for ((k, v) in rows) { ui.text(c, k, sl + d(18f), yy, d(11.5f), Pal.MUTED, bold = false, shadow = false); ui.text(c, v, sl + sw - d(18f), yy, d(12f), if (k == "Status") Pal.AMBER else Pal.TEXT, Paint.Align.RIGHT, shadow = false); yy += d(22f) }
        val scan = ((ut * .6) % 1.0).toFloat(); pp.shader = LinearGradient(sl, 0f, sl + sw, 0f, intArrayOf(0, argb(70, 39, 229, 255), 0), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        c.save(); c.clipRect(sl, st, sl + sw, st + sh); val sy = st + sh * scan; c.drawRect(sl, sy, sl + sw, sy + d(18f), pp); c.restore(); pp.shader = null
        // kartu fitur
        val fl = sl + sw + d(16f); val fw = l + pw - d(24f) - fl; val fh = (sh - d(16f)) / 3f
        val feats = listOf(Triple("online", "Multiplayer Co-op", "Jelajahi dunia tanpa batas bersama teman."), Triple("star", "Teman & Party", "Undang teman dan bergabung ke dunia mereka."), Triple("craft", "Papan Peringkat", "Bandingkan progres, level, dan temuan langka."))
        for ((i, f) in feats.withIndex()) {
            val fy = st + i * (fh + d(8f)); rf.set(fl, fy, fl + fw, fy + fh); ui.panel(c, rf, d(8f), 190)
            ui.icon(c, f.first, fl + d(26f), rf.centerY(), d(11f), Pal.CYAN)
            ui.text(c, f.second.uppercase(), fl + d(50f), fy + fh * .42f, d(12.5f), Pal.TEXT, spacing = .06f, shadow = false)
            for ((li, w) in wrap(f.third, fw - d(130f), d(10.5f)).withIndex()) ui.text(c, w, fl + d(50f), fy + fh * .42f + d(15f) + li * d(13f), d(10.5f), Pal.MUTED, bold = false, shadow = false)
            ui.chip(c, "SEGERA", fl + fw - d(40f), rf.centerY(), d(9.5f), argb(220, 255, 79, 216), 0xFFFFFFFF.toInt())
        }
        val by = t + ph - d(60f)
        val nt = UBtn("notify", if (onlineNotify) "Pengingat: Nyala" else "Ingatkan saya", RectF(l + d(24f), by, l + d(24f) + d(190f), by + d(38f)), if (onlineNotify) Style.TEAL else Style.GLASS); list.add(nt); ui.button(c, nt, pressed("notify"), d(12.5f))
        val jn = UBtn("join", "Gabung Server", RectF(l + d(24f) + d(202f), by, l + d(24f) + d(202f) + d(170f), by + d(38f)), Style.PURPLE, enabled = false); list.add(jn); ui.button(c, jn, false, d(12.5f))
        val bk = UBtn("back", "Kembali", RectF(l + pw - d(24f) - d(130f), by, l + pw - d(24f), by + d(38f)), Style.GOLD); list.add(bk); ui.button(c, bk, pressed("back"), d(13f))
        ui.text(c, "Kamu bermain offline. Semua progres tersimpan di perangkat ini.", l + pw / 2, t + ph - d(11f), d(9.5f), Pal.MUTED, Paint.Align.CENTER, bold = false, shadow = false)
    }

    private fun drawConfirm(c: Canvas, list: ArrayList<UBtn>) {
        list.clear(); dim(c, 175)
        val pw = min(W * .8f, d(430f)); val ph = d(170f); rf.set((W - pw) / 2, (H - ph) / 2, (W + pw) / 2, (H + ph) / 2); ui.panel(c, rf, d(14f))
        ui.text(c, "MULAI DUNIA BARU?", W / 2f, rf.top + d(40f), d(18f), Pal.CYAN, Paint.Align.CENTER, spacing = .12f, shadow = false)
        ui.text(c, "Dunia yang tersimpan akan dihapus.", W / 2f, rf.top + d(68f), d(13f), Pal.TEXT, Paint.Align.CENTER, bold = false, shadow = false)
        val bw = (pw - d(60f)) / 2
        val no = UBtn("no", "Batal", RectF(rf.left + d(20f), rf.bottom - d(60f), rf.left + d(20f) + bw, rf.bottom - d(16f)), Style.GLASS); val yes = UBtn("yes", "Ya, hapus", RectF(rf.right - d(20f) - bw, rf.bottom - d(60f), rf.right - d(20f), rf.bottom - d(16f)), Style.RED)
        list.add(no); list.add(yes); ui.button(c, no, pressed("no")); ui.button(c, yes, pressed("yes"))
    }

    private fun drawUpdate(c: Canvas, list: ArrayList<UBtn>) {
        list.clear(); dim(c, 175)
        val pw = min(W * .86f, d(490f)); val tw = pw - d(44f)
        val msg = when (updPhase) {
            "checking" -> "Memeriksa versi terbaru..."
            "available" -> "Versi baru $updVersion tersedia" + (if (updSize > 0) " (${"%.1f".format(updSize / 1048576.0)} MB)" else "") + ". Dunia dan progresmu aman, tidak akan hilang."
            "downloading" -> "Mengunduh pembaruan... $updPct%"
            "downloaded" -> "Unduhan selesai. Ikuti layar pemasangan Android untuk menyelesaikan."
            "needperm" -> "Izinkan \"Install aplikasi tidak dikenal\" untuk World of Daxia, lalu kembali ke game. Pemasangan akan lanjut otomatis."
            "installing" -> "Membuka pemasang Android... ketuk Perbarui / Install."
            else -> updMsg
        }
        val lines = wrap(msg, tw, d(14f)); val notes = if (updPhase == "available" && updNotes.isNotBlank()) wrap(updNotes.take(220), tw, d(11f)).take(3) else emptyList()
        val ph = d(66f) + lines.size * d(20f) + notes.size * d(15f) + (if (updPhase == "downloading" || updPhase == "downloaded") d(26f) else 0f) + d(66f)
        rf.set((W - pw) / 2, (H - ph) / 2, (W + pw) / 2, (H + ph) / 2); ui.panel(c, rf, d(14f))
        ui.text(c, "PEMBARUAN", rf.left + d(22f), rf.top + d(38f), d(18f), Pal.CYAN, spacing = .15f, shadow = false)
        var y = rf.top + d(66f)
        for (l in lines) { ui.text(c, l, rf.left + d(22f), y, d(14f), Pal.TEXT, bold = false, shadow = false); y += d(20f) }
        for (l in notes) { ui.text(c, l, rf.left + d(22f), y, d(11f), Pal.MUTED, bold = false, shadow = false); y += d(15f) }
        if (updPhase == "downloading" || updPhase == "downloaded") { rf2.set(rf.left + d(22f), y + d(4f), rf.right - d(22f), y + d(16f)); ui.bar(c, rf2, updPct / 100f, 0xFF7BF0FF.toInt(), 0xFF27E5FF.toInt(), 20); y += d(26f) }
        val bh = d(42f); val by = rf.bottom - d(14f) - bh
        val canGo = updPhase == "available" || (updPhase == "error" && updAvail)
        if (canGo) { val go = UBtn("upd_go", "Perbarui sekarang", RectF(rf.right - d(22f) - d(190f), by, rf.right - d(22f), by + bh), Style.TEAL); list.add(go); ui.button(c, go, pressed("upd_go"), d(13f)) }
        val cl = UBtn("upd_close", if (updPhase == "downloading") "Batalkan" else if (canGo) "Nanti" else "Tutup", RectF(rf.left + d(22f), by, rf.left + d(22f) + d(110f), by + bh), Style.GLASS); list.add(cl); ui.button(c, cl, pressed("upd_close"), d(13f))
    }
}
