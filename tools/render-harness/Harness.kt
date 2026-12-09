import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import com.feynjf.daxia.game.*
import com.feynjf.daxia.ui.GameView
import com.feynjf.daxia.ui.Host
import org.json.JSONObject
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class Prefs : SharedPreferences { val m = HashMap<String, Any>()
    override fun getBoolean(k: String, d: Boolean) = (m[k] as? Boolean) ?: d; override fun getInt(k: String, d: Int) = (m[k] as? Int) ?: d
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor { override fun putBoolean(k: String, v: Boolean): SharedPreferences.Editor { m[k] = v; return this }; override fun putInt(k: String, v: Int): SharedPreferences.Editor { m[k] = v; return this }; override fun apply() {} } }
class FakeHost : Host { val saves = HashMap<String, String>(); val pr = Prefs()
    override fun launchClassic() {}; override fun quit() {}
    override fun readSave(key: String) = saves[key]; override fun writeSave(key: String, v: String) { saves[key] = v }; override fun deleteSave(key: String) { saves.remove(key) }
    override fun versionName() = "3.5.0"; override fun versionCode() = 3412; override fun checkUpdate() {}; override fun startUpdate() {}; override fun cancelUpdate() {}
    override fun prefs() = pr; override fun isLowRam() = false }

val cls = GameView::class.java
fun fld(o: Any, n: String) = cls.getDeclaredField(n).also { it.isAccessible = true }
fun setF(o: Any, n: String, v: Any?) = fld(o, n).set(o, v)
fun getF(o: Any, n: String) = fld(o, n).get(o)
fun call(o: Any, n: String, vararg a: Any?): Any? { val m = cls.declaredMethods.first { it.name == n && it.parameterCount == a.size }; m.isAccessible = true; return m.invoke(o, *a) }
fun scrVal(name: String): Any = Class.forName("com.feynjf.daxia.ui.GameView\$Scr").enumConstants.first { (it as Enum<*>).name == name }
fun setScr(o: Any, name: String) { setF(o, "scr", scrVal(name)) }
val WW = 2400; val HH = 1080

fun shot(gv: GameView, name: String) {
    setF(gv, "W", WW); setF(gv, "H", HH); setF(gv, "sx", 1f)
    val img = BufferedImage(WW, HH, BufferedImage.TYPE_INT_ARGB); val c = Canvas(img)
    call(gv, "render", c); ImageIO.write(img, "png", File("shots/n_$name.png")); println("  gambar: n_$name.png")
}
fun step(gv: GameView, g: Game, secs: Double, jx: Double, jy: Double, atk: Boolean = false) { var t = 0.0; while (t < secs) { g.update(.05, jx, jy, atk); t += .05; setF(gv, "ut", (getF(gv, "ut") as Double) + .05) } }

fun findGrass(g: Game, fx: Int, fy: Int): Pair<Double, Double> {
    for (r in 0 until 600 step 3) for (a in 0 until 360 step 12) {
        val x = fx + (r * Math.cos(Math.toRadians(a.toDouble()))).toInt(); val y = fy + (r * Math.sin(Math.toRadians(a.toDouble()))).toInt()
        if (Math.hypot(x.toDouble(), y + 3.0) < 30) continue
        var ok = true; for (dy in -8..8) for (dx in -9..9) if (g.world.groundAt(x + dx, y + dy) != G.GRASS) ok = false
        if (ok) return Pair(x + .5, y + .5)
    }
    return Pair(80.5, 80.5)
}
fun main() {
    File("shots").mkdirs()
    val host = FakeHost(); val gv = GameView(Context(), host)
    val art = getF(gv, "art"); art.javaClass.getMethod("build").invoke(art)
    setF(gv, "W", WW); setF(gv, "H", HH)
    setF(gv, "ut", 12.0); setF(gv, "updAvail", true)
    shot(gv, "1_title")
    val g = Game(4242L); setF(gv, "game", g); setScr(gv, "PLAY")
    val sp = findGrass(g, 70, 70); g.p.x = sp.first; g.p.y = sp.second; g.timeMin = 11.0 * 60
    for (y in -9..9) for (x in -10..10) g.world.setObj(Math.floor(sp.first).toInt() + x, Math.floor(sp.second).toInt() + y, O.NONE)
    val bx = Math.floor(sp.first).toInt(); val by = Math.floor(sp.second).toInt()
    fun put(dx: Int, dy: Int, o: Int) { g.world.setObj(bx + dx, by + dy, o); if (o == O.TORCH) g.torches.add(g.world.tileKey(bx + dx, by + dy)) }
    put(-4, -4, O.COAL); put(-3, -4, O.IRON); put(-2, -4, O.GOLD); put(-1, -4, O.DIAMOND); put(0, -4, O.ROCK)
    put(2, -4, O.WORKBENCH); put(3, -4, O.FURNACE); put(5, -4, O.BED); put(1, -4, O.TORCH); put(4, -4, O.TORCH)
    for (k in -3..0) put(7, -4 + k + 3, O.WALL); put(7, -1, O.WALL)
    put(-5, -2, O.CROP0); put(-4, -2, O.CROP1); put(-3, -2, O.CROP2); put(-2, -2, O.CROP2); put(-6, -2, O.FLOWER); put(-6, -3, O.TREE); put(8, -3, O.TREE); put(8, 1, O.PINE); put(-7, 2, O.BUSH)
    g.p.hp = 71.0; g.p.food = 62.0; g.p.coins = 214; g.p.lvl = 3; g.p.xp = 40
    for ((k, n) in listOf("wood" to 12, "stone" to 9, "coal" to 5, "iron_ore" to 2, "iron" to 3, "wheat" to 4, "raw_meat" to 3, "steak" to 2, "torch" to 6, "seed" to 3, "bread" to 1, "workbench" to 1, "bed" to 1, "pick_stone" to 1, "sword_wood" to 1, "feather" to 2, "wool" to 3, "bone" to 1, "string" to 2, "diamond" to 1)) g.add(k, n)
    g.p.sel = 2; g.p.dir = 2
    fun mob(k: MobKind, dx: Double, dy: Double, st: String = "idle"): Mob { val m = Mob(k, sp.first + dx, sp.second + dy); m.st = st; m.wait = 99.0; m.face = if (dx < 0) 1 else -1; g.mobs.add(m); return m }
    mob(MobKind.COW, -5.0, 1.8); mob(MobKind.PIG, -3.0, 2.6); mob(MobKind.SHEEP, -1.0, 1.8); mob(MobKind.CHICKEN, -2.0, 4.0); mob(MobKind.CHICKEN, -4.2, 3.9)
    mob(MobKind.ZOMBIE, 3.0, 2.0, "chase"); mob(MobKind.SKELETON, 5.4, 1.6, "wind").w = .3; mob(MobKind.SPIDER, 2.0, 4.4, "chase"); mob(MobKind.BLASTER, 4.6, 4.2, "fuse").w = .9
    mob(MobKind.SLIME, 0.5, 4.5); mob(MobKind.BOAR, -6.5, 4.2); mob(MobKind.WOLF, 6.8, 3.8); mob(MobKind.GOLEM, 8.8, -1.5)
    g.mobs.last().hp = 20; g.mobs[5].hp = 11
    g.arrows.add(com.feynjf.daxia.game.Arrow(sp.first + 4.2, sp.second + .6, 9.0, -.2, 6))
    g.fx.add(Fx(sp.first + 1.0, sp.second - 1.0, "-9", 0xFFFFFFFF.toInt(), 1.0)); g.toast("Dibuat: 1x Beliung Batu", 0xFF8BF6A8.toInt()); g.toast("Dapat 2 Wol", 0xFF8BF6A8.toInt())
    g.reveal(true)
    shot(gv, "2_play_day")
    g.timeMin = 22.0 * 60; g.p.ivt = 0.0; g.p.sel = 1
    shot(gv, "3_play_night")
    setF(gv, "fxLevel", 0); shot(gv, "3b_play_night_fx0"); setF(gv, "fxLevel", 2)
    g.timeMin = 12.0 * 60
    g.p.x = sp.first + 2.5; g.p.y = sp.second - 2.2
    setScr(gv, "CRAFT"); setF(gv, "craftTab", 0); setF(gv, "craftSel", 4); shot(gv, "4_craft")
    setF(gv, "craftTab", 1); setF(gv, "invSel", "steak"); shot(gv, "5_bag")
    setScr(gv, "ONLINE"); shot(gv, "6_online")
    setScr(gv, "PAUSE"); shot(gv, "7_pause")
    setF(gv, "prevScr", scrVal("PAUSE")); setScr(gv, "SETTINGS"); shot(gv, "8_settings")
    g.p.x = sp.first; g.p.y = sp.second
    setScr(gv, "MAP"); setF(gv, "mapCx", g.p.x); setF(gv, "mapCy", g.p.y); setF(gv, "mapScale", 5.2f * 2.75f); shot(gv, "9_map")
    setScr(gv, "PLAY"); g.p.hp = 0.0; g.fainted = true; shot(gv, "10_faint")
}
