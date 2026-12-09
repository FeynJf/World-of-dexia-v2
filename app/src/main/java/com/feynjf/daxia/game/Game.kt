package com.feynjf.daxia.game

import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MobKind { SLIME, BOAR, WOLF, GOLEM, COW, PIG, SHEEP, CHICKEN, ZOMBIE, SKELETON, SPIDER, BLASTER }

class Drop(val item: String, val chance: Double, val min: Int, val max: Int)
class MobDef(
    val name: String, val hp: Int, val dmg: Int, val spd: Double, val aggro: Double,
    val xp: Int, val coinMin: Int, val coinMax: Int, val r: Double, val hgt: Double, val drops: List<Drop>,
    val passive: Boolean = false, val burns: Boolean = false,
)

object Defs {
    val mob = mapOf(
        MobKind.SLIME to MobDef("Slime", 7, 5, .95, 4.0, 7, 1, 4, .42, .8, listOf(Drop("gel", .75, 1, 2))),
        MobKind.BOAR to MobDef("Babi Hutan", 16, 9, 1.4, 4.9, 15, 3, 8, .55, 1.0, listOf(Drop("tusk", .55, 1, 1), Drop("raw_meat", .6, 1, 2))),
        MobKind.WOLF to MobDef("Serigala Malam", 20, 10, 2.25, 7.5, 24, 6, 14, .55, 1.3, listOf(Drop("pelt", .65, 1, 1))),
        MobKind.GOLEM to MobDef("Golem Batu", 38, 14, .75, 5.3, 40, 12, 28, .7, 1.9, listOf(Drop("core", .45, 1, 1), Drop("stone", 1.0, 2, 4), Drop("iron_ore", .3, 1, 2))),
        MobKind.COW to MobDef("Sapi", 10, 0, .9, 0.0, 3, 0, 1, .6, 1.2, listOf(Drop("raw_meat", 1.0, 1, 2), Drop("leather", .6, 1, 2)), passive = true),
        MobKind.PIG to MobDef("Babi", 8, 0, 1.0, 0.0, 3, 0, 1, .5, .9, listOf(Drop("raw_meat", 1.0, 1, 2)), passive = true),
        MobKind.SHEEP to MobDef("Domba", 8, 0, .95, 0.0, 3, 0, 1, .55, 1.0, listOf(Drop("wool", 1.0, 1, 2), Drop("raw_meat", .5, 1, 1)), passive = true),
        MobKind.CHICKEN to MobDef("Ayam", 4, 0, 1.2, 0.0, 2, 0, 1, .35, .7, listOf(Drop("feather", .8, 1, 2), Drop("raw_meat", .6, 1, 1)), passive = true),
        MobKind.ZOMBIE to MobDef("Zombi", 20, 7, 1.15, 8.0, 18, 3, 9, .5, 1.7, listOf(Drop("raw_meat", .45, 1, 1), Drop("iron_ore", .08, 1, 1)), burns = true),
        MobKind.SKELETON to MobDef("Kerangka Pemanah", 14, 6, 1.5, 11.0, 20, 4, 10, .5, 1.7, listOf(Drop("bone", .8, 1, 2)), burns = true),
        MobKind.SPIDER to MobDef("Laba-laba Gua", 12, 5, 2.6, 7.0, 16, 2, 7, .55, .9, listOf(Drop("string", .75, 1, 2))),
        MobKind.BLASTER to MobDef("Peledak Lumut", 12, 18, 1.5, 7.0, 22, 5, 12, .5, 1.4, listOf(Drop("gunpowder", .75, 1, 2))),
    )
}

class Player {
    var name = "Daxi"
    var x = 0.5; var y = 3.5; var dir = 0          // 0 bawah, 1 kiri, 2 kanan, 3 atas
    var walk = 0.0; var moving = false
    var hp = 100.0; var food = 100.0; var lvl = 1; var xp = 0; var coins = 0
    val inv = LinkedHashMap<String, Int>()
    var swing = 0.0; var cd = 0.0; var ivt = 0.0; var rt = 0.0; var swingHit = false
    var sel = 0; var spawnX = 0.5; var spawnY = 3.5
    fun maxHp() = 80 + lvl * 10
    fun xpNeed() = 30 + lvl * 25
    fun count(id: String) = inv[id] ?: 0
}

class Mob(val kind: MobKind, var x: Double, var y: Double) {
    val def = Defs.mob.getValue(kind)
    var hp = def.hp; var max = def.hp; var dmg = def.dmg
    var t = Math.random() * 6; var st = "idle"; var face = 1
    var cd = 1.0; var w = 0.0; var kx = 0.0; var ky = 0.0; var flash = 0.0; var stun = 0.0
    var hit = false; var hopv = 0.0; var cx = 0.0; var cy = 0.0; var panic = 0.0; var agg = false
    var homeX = x; var homeY = y; var wx = x; var wy = y; var wait = 1.0
}

class Arrow(var x: Double, var y: Double, val vx: Double, val vy: Double, val dmg: Int) { var life = 1.8 }
class Fx(var x: Double, var y: Double, val text: String?, val color: Int, var life: Double, val vx: Double = 0.0, var vy: Double = -1.2) { val max = life }
class Toast(val text: String, var life: Double, val color: Int)
class Death(val x: Double, val y: Double, val t: Double)
class Waypoint(val x: Double, val y: Double, var name: String, val color: Int)

class Game(val seed: Long) {
    val world = World(seed)
    val p = Player()
    val mobs = ArrayList<Mob>()
    val arrows = ArrayList<Arrow>()
    val fx = ArrayList<Fx>()
    val toasts = ArrayList<Toast>()
    val deaths = ArrayList<Death>()
    val explored = HashSet<Long>()
    val waypoints = ArrayList<Waypoint>()
    val events = ArrayList<String>()
    val crops = HashMap<Long, Double>()           // kunci petak -> waktu tanam (detik permainan)
    val torches = HashSet<Long>()
    var timeMin = 7.0 * 60; var day = 1
    var clock = 0.0
    var lastKillAt = -999.0
    private val rng = Random(seed xor 0x5DEECE66DL)
    private var spawnT = 3.0; private var revealT = 0.0; private var cropT = 1.0; private var lastTip = -9.0
    private val hits = HashMap<Long, DoubleArray>()
    var fainted = false

    companion object { const val MAP_CELL = 16; const val CROP_T1 = 70.0; const val CROP_T2 = 150.0 }

    init { reveal(true) }

    val hour get() = (timeMin / 60).toInt()
    val isNight get() = hour >= 19 || hour < 5
    fun inSafe(x: Double, y: Double) = hypot(x, y + 3.0) < SAFE_RADIUS
    fun cellKey(cx: Int, cy: Int) = world.tileKey(cx, cy)

    fun toast(s: String, color: Int = 0xFFFFFFFF.toInt()) { toasts.add(Toast(s, 3.2, color)); if (toasts.size > 4) toasts.removeAt(0) }
    private fun tip(s: String) { if (clock - lastTip > 1.5) { lastTip = clock; toast(s, 0xFFFFB074.toInt()) } }
    private fun ev(s: String) { events.add(s) }
    private fun text(x: Double, y: Double, s: String, c: Int) { fx.add(Fx(x, y, s, c, 1.0)) }
    fun burst(x: Double, y: Double, c: Int, n: Int) {
        for (i in 0 until n) { val a = rng.nextDouble() * 6.283; val sp = .6 + rng.nextDouble() * 1.8
            fx.add(Fx(x, y, null, c, .45 + rng.nextDouble() * .3, cos(a) * sp, sin(a) * sp - .8)) }
    }
    fun add(item: String, n: Int) { p.inv[item] = p.count(item) + n }
    private fun take(item: String, n: Int) { val c = p.count(item) - n; if (c <= 0) p.inv.remove(item) else p.inv[item] = c }

    // ---------------------------------------------------------------- perlengkapan
    fun toolTier(cat: String): Int { var t = 0; for ((id, n) in p.inv) if (n > 0) { val it = Items.all[id]; if (it != null && it.cat == cat) t = max(t, it.tier) }; return t }
    fun armorReduction(): Double = doubleArrayOf(0.0, .15, .35, .5)[min(3, toolTier("armor"))]
    fun hotbar(): List<String> {
        val l = ArrayList<String>(); l.add("hand")
        for ((id, it) in Items.all) if ((it.type == IType.FOOD || it.type == IType.PLACE) && p.count(id) > 0) l.add(id)
        return l.take(8)
    }
    fun selectedId(): String { val h = hotbar(); return h[p.sel.coerceIn(0, h.size - 1)] }
    fun near(o: Int, rad: Double = 3.2): Boolean {
        val x0 = Math.floor(p.x - rad).toInt(); val x1 = Math.floor(p.x + rad).toInt(); val y0 = Math.floor(p.y - rad).toInt(); val y1 = Math.floor(p.y + rad).toInt()
        for (ty in y0..y1) for (tx in x0..x1) if (world.objAt(tx, ty) == o && hypot(tx + .5 - p.x, ty + .5 - p.y) <= rad) return true
        return false
    }
    fun canCraft(r: Recipe): Boolean {
        for ((id, n) in r.inputs) if (p.count(id) < n) return false
        return when (r.station) { 1 -> near(O.WORKBENCH); 2 -> near(O.FURNACE); else -> true }
    }
    fun craft(r: Recipe): Boolean {
        if (!canCraft(r)) { if (r.station == 1) tip("Butuh Meja Kerja di dekatmu"); if (r.station == 2) tip("Butuh Tungku di dekatmu"); return false }
        for ((id, n) in r.inputs) take(id, n)
        add(r.out, r.qty); toast("Dibuat: ${r.qty}x ${Items.name(r.out)}", 0xFF8BF6A8.toInt()); ev("craft"); return true
    }

    // ---------------------------------------------------------------- pemain
    private fun movePlayer(dt: Double, jx: Double, jy: Double) {
        val len = hypot(jx, jy)
        p.moving = len > .12
        if (p.moving) {
            val sp = 4.4 * min(1.0, len)
            val dx = jx / len * sp * dt; val dy = jy / len * sp * dt
            if (p.swing <= 0) p.dir = if (abs(jx) > abs(jy)) (if (jx < 0) 1 else 2) else (if (jy < 0) 3 else 0)
            if (world.canStand(p.x + dx, p.y, .24)) p.x += dx
            if (world.canStand(p.x, p.y + dy, .24)) p.y += dy
            p.walk += dt * 9
        }
    }
    private fun dirVec(d: Int): DoubleArray = when (d) { 0 -> doubleArrayOf(0.0, 1.0); 1 -> doubleArrayOf(-1.0, 0.0); 2 -> doubleArrayOf(1.0, 0.0); else -> doubleArrayOf(0.0, -1.0) }

    /** Tombol aksi: tergantung slot terpilih (pasang benda / makan / tebas & panen). */
    fun act() {
        if (p.cd > 0 || fainted) return
        val id = selectedId(); val it = Items.all[id]
        when (it?.type) { IType.FOOD -> eat(id); IType.PLACE -> place(id); else -> attack() }
    }
    fun attack() { if (p.cd > 0 || fainted) return; p.cd = .45; p.swing = .36; p.swingHit = false; ev("swing") }
    private fun updateSwing(dt: Double) {
        if (p.swing > 0) { p.swing -= dt; if (!p.swingHit && p.swing <= .18) { p.swingHit = true; applyHit() } }
    }
    private fun playerDamage(): Pair<Int, Boolean> {
        val sw = toolTier("sword"); val bonus = max(intArrayOf(0, 3, 5, 8, 12)[min(4, sw)], toolTier("axe") * 2)
        var d = 3 + p.lvl / 2 + bonus; val crit = rng.nextDouble() < .12; if (crit) d = (d * 1.6).toInt(); return Pair(d, crit)
    }
    private fun applyHit() {
        val v = dirVec(p.dir)
        var best: Mob? = null; var bd = 1e9
        for (m in mobs) {
            val dx = m.x - p.x; val dy = (m.y - .3) - (p.y - .35); val d = hypot(dx, dy)
            if (d > 1.35 + m.def.r) continue
            val dot = if (d < .45) 1.0 else (dx * v[0] + dy * v[1]) / d
            if (dot < .2) continue
            if (d < bd) { bd = d; best = m }
        }
        if (best != null) { val r = playerDamage(); hitMob(best, r.first, p.x, p.y, r.second); return }
        for (dist in doubleArrayOf(.7, 1.2)) {
            val tx = Math.floor(p.x + v[0] * dist).toInt(); val ty = Math.floor(p.y - .2 + v[1] * dist).toInt()
            if (interact(tx, ty, world.objAt(tx, ty))) return
        }
    }

    private fun hitsNeeded(o: Int, tier: Int): Int = when (o) {
        O.TREE, O.PINE -> max(1, 4 - tier); O.ROCK -> max(1, 5 - tier); O.COAL -> max(1, 5 - tier); O.IRON -> max(1, 6 - tier); O.GOLD -> max(1, 7 - tier); O.DIAMOND -> max(2, 9 - tier * 2)
        O.WORKBENCH, O.FURNACE -> 3; O.WALL, O.BED -> 2; else -> 1
    }
    private fun interact(tx: Int, ty: Int, o: Int): Boolean {
        val pick = toolTier("pick"); val axe = toolTier("axe")
        val tier = when (o) { O.TREE, O.PINE -> axe; O.ROCK, O.COAL, O.IRON, O.GOLD, O.DIAMOND -> pick; else -> 0 }
        val need = when (o) { O.ROCK, O.COAL -> 1; O.IRON -> 2; O.GOLD, O.DIAMOND -> 3; else -> 0 }
        when (o) {
            O.TREE, O.PINE, O.ROCK, O.COAL, O.IRON, O.GOLD, O.DIAMOND, O.BUSH, O.WORKBENCH, O.FURNACE, O.WALL, O.BED, O.TORCH, O.TALL -> {}
            O.CROP2 -> { world.setObj(tx, ty, O.NONE); crops.remove(world.tileKey(tx, ty)); val n = 1 + rng.nextInt(2); add("wheat", n); add("seed", 1); text(tx + .5, ty.toDouble(), "+$n Gandum", 0xFFE8D27A.toInt()); ev("pick"); addXp(2); return true }
            O.CROP0, O.CROP1 -> { tip("Tanaman belum matang"); return true }
            O.CRYSTAL -> { tip("Kristal Daxia memulihkan HP di dekatnya"); return true }
            else -> return false
        }
        if (o == O.BED && isNight) { sleep(tx, ty); return true }
        if (tier < need) { tip("Butuh ${if (need == 1) "beliung kayu" else if (need == 2) "beliung batu" else "beliung besi"}"); ev("err"); return true }
        val k = world.tileKey(tx, ty)
        val rec = hits.getOrPut(k) { doubleArrayOf(0.0, clock) }
        if (clock - rec[1] > 6) rec[0] = 0.0
        rec[0] += 1; rec[1] = clock
        ev(if (o == O.ROCK || o == O.COAL || o == O.IRON || o == O.GOLD || o == O.DIAMOND) "mine" else "chop")
        burst(tx + .5, ty + .5, when (o) { O.ROCK -> 0xFFB5BAD0.toInt(); O.COAL -> 0xFF30323C.toInt(); O.IRON -> 0xFFE0B090.toInt(); O.GOLD -> 0xFFFFD54F.toInt(); O.DIAMOND -> 0xFF6FF0FF.toInt(); O.BUSH -> 0xFFE0506A.toInt(); else -> 0xFF8BC34A.toInt() }, 5)
        if (rec[0] >= hitsNeeded(o, tier)) {
            hits.remove(k)
            fun give(id: String, n: Int, col: Int) { add(id, n); text(tx + .5, ty.toDouble(), "+$n ${Items.name(id)}", col) }
            when (o) {
                O.TREE, O.PINE -> { give("wood", 2 + rng.nextInt(2), 0xFFE8C48A.toInt()); world.setObj(tx, ty, O.STUMP) }
                O.ROCK -> { give("stone", 2 + rng.nextInt(2), 0xFFC8CCDC.toInt()); world.setObj(tx, ty, O.NONE) }
                O.COAL -> { give("coal", 1 + rng.nextInt(2), 0xFFB0B4C8.toInt()); world.setObj(tx, ty, O.NONE); addXp(2) }
                O.IRON -> { give("iron_ore", 1, 0xFFE8C0A0.toInt()); world.setObj(tx, ty, O.NONE); addXp(4) }
                O.GOLD -> { give("gold_ore", 1, 0xFFFFD54F.toInt()); world.setObj(tx, ty, O.NONE); addXp(8) }
                O.DIAMOND -> { give("diamond", 1, 0xFF6FF0FF.toInt()); world.setObj(tx, ty, O.NONE); addXp(25); toast("Berlian! Temuan langka!", 0xFF6FF0FF.toInt()) }
                O.BUSH -> { give("berry", 1 + rng.nextInt(3), 0xFFFF8AA0.toInt()); world.setObj(tx, ty, O.NONE) }
                O.TALL -> { world.setObj(tx, ty, O.NONE); if (rng.nextDouble() < .3) give("seed", 1, 0xFFE8D27A.toInt()) }
                O.WORKBENCH -> { give("workbench", 1, 0xFFE8C48A.toInt()); world.setObj(tx, ty, O.NONE) }
                O.FURNACE -> { give("furnace", 1, 0xFFC8CCDC.toInt()); world.setObj(tx, ty, O.NONE) }
                O.WALL -> { give("wall", 1, 0xFFE8C48A.toInt()); world.setObj(tx, ty, O.NONE) }
                O.BED -> { give("bed", 1, 0xFFFF8AA0.toInt()); world.setObj(tx, ty, O.NONE) }
                O.TORCH -> { give("torch", 1, 0xFFFFB84A.toInt()); world.setObj(tx, ty, O.NONE); torches.remove(k) }
            }
            ev("pick")
        }
        return true
    }

    private fun placeTarget(): IntArray { val v = dirVec(p.dir); return intArrayOf(Math.floor(p.x + v[0] * 1.0).toInt(), Math.floor(p.y - .25 + v[1] * 1.0).toInt()) }
    fun place(id: String) {
        val it = Items.all[id] ?: return; if (it.type != IType.PLACE || p.count(id) <= 0) return
        val t = placeTarget(); val tx = t[0]; val ty = t[1]
        val g = world.groundAt(tx, ty); val o = world.objAt(tx, ty)
        if (G.isWater(g)) { tip("Tidak bisa dipasang di air"); return }
        val free = o == O.NONE || o == O.FLOWER || o == O.TALL || o == O.STUMP
        if (!free) { tip("Tempat itu sudah terisi"); return }
        if (it.place == O.CROP0 && g != G.GRASS && g != G.FOREST) { tip("Benih hanya bisa ditanam di rumput"); return }
        if (O.solid(it.place)) {
            if (Math.floor(p.x).toInt() == tx && Math.floor(p.y - .1).toInt() == ty) { tip("Tidak bisa dipasang di tempatmu berdiri"); return }
            if (mobs.any { Math.floor(it.x).toInt() == tx && Math.floor(it.y - .1).toInt() == ty }) return
        }
        world.setObj(tx, ty, it.place); take(id, 1); p.cd = .3; ev("place")
        val k = world.tileKey(tx, ty)
        if (it.place == O.TORCH) torches.add(k)
        if (it.place == O.CROP0) crops[k] = clock
        p.sel = p.sel.coerceIn(0, hotbar().size - 1)
    }
    fun eat(id: String) {
        val it = Items.all[id] ?: return; if (it.type != IType.FOOD || p.count(id) <= 0) return
        if (p.food >= 99.5) { tip("Kamu masih kenyang"); return }
        take(id, 1); p.food = min(100.0, p.food + it.food); heal(3.0); p.cd = .4; ev("eat"); text(p.x, p.y - 1.5, "+${it.food} lapar", 0xFFFFB84A.toInt())
        p.sel = p.sel.coerceIn(0, hotbar().size - 1)
    }
    fun heal(n: Double) {
        val b = p.hp; p.hp = min(p.maxHp().toDouble(), p.hp + n)
        if (p.hp > b + .5) text(p.x, p.y - 1.3, "+" + Math.round(p.hp - b), 0xFF8BF6A8.toInt())
    }
    private fun sleep(tx: Int, ty: Int) {
        p.spawnX = tx + .5; p.spawnY = ty + 1.5
        val to = 6 * 60.0
        if (timeMin >= to) day++
        timeMin = to; p.hp = p.maxHp().toDouble(); p.food = max(0.0, p.food - 10)
        mobs.removeAll { !it.def.passive && hypot(it.x - p.x, it.y - p.y) < 40 }
        toast("Kamu tidur nyenyak. Titik kembali disimpan di sini.", 0xFFB6A6FF.toInt()); ev("sleep")
    }
    private fun addXp(n: Int) {
        p.xp += n
        while (p.xp >= p.xpNeed()) { p.xp -= p.xpNeed(); p.lvl++; p.hp = p.maxHp().toDouble(); toast("Naik ke level ${p.lvl}!", 0xFFFFE08A.toInt()); ev("level"); burst(p.x, p.y - .6, 0xFFFFE08A.toInt(), 16) }
    }

    fun hurtP(dmg0: Int, from: Mob?) {
        if (p.hp <= 0 || p.ivt > 0 || fainted) return
        if (inSafe(p.x, p.y)) return
        val red = min(.3, (p.lvl - 1) * .02) + armorReduction()
        val dmg = max(1, Math.round(dmg0 * (1 - min(.75, red))).toInt())
        p.hp -= dmg; p.ivt = .8; p.rt = 8.0
        text(p.x, p.y - 1.3, "-$dmg", 0xFFFF6B7A.toInt()); ev("hurt"); burst(p.x, p.y - .6, 0xFFFF5A6A.toInt(), 8)
        if (from != null) {
            val dx = p.x - from.x; val dy = p.y - from.y; val dd = hypot(dx, dy).coerceAtLeast(.001)
            for (i in 0 until 6) { val nx = p.x + dx / dd * .14; val ny = p.y + dy / dd * .14
                if (world.canStand(nx, p.y, .24)) p.x = nx; if (world.canStand(p.x, ny, .24)) p.y = ny }
        }
        p.swing = 0.0
        if (p.hp <= 0) faint()
    }
    private fun faint() {
        p.hp = 0.0; fainted = true
        val lost = (p.coins * .12).toInt(); p.coins -= lost
        toast("Kamu pingsan..." + (if (lost > 0) " (-$lost koin)" else ""), 0xFFFF8A8A.toInt()); ev("faint")
    }
    fun respawn() {
        p.x = p.spawnX; p.y = p.spawnY; p.dir = 0; p.hp = (p.maxHp() / 2).toDouble(); p.food = max(p.food, 40.0); p.ivt = 3.0; fainted = false
        mobs.removeAll { hypot(it.x - p.x, it.y - p.y) < 30 && !it.def.passive }
        arrows.clear()
    }

    // ---------------------------------------------------------------- mob
    private fun stepMob(m: Mob, dx: Double, dy: Double) {
        val hw = m.def.r * .6
        fun ok(nx: Double, ny: Double): Boolean {
            if (!world.canStand(nx, ny, hw)) return false
            val d1 = hypot(nx, ny + 3.0); if (!m.def.passive && d1 < SAFE_RADIUS && d1 < hypot(m.x, m.y + 3.0)) return false
            return true
        }
        if (dx != 0.0 && ok(m.x + dx, m.y)) m.x += dx
        if (dy != 0.0 && ok(m.x, m.y + dy)) m.y += dy
    }
    private fun mobMove(m: Mob, tx: Double, ty: Double, sp: Double, dt: Double) {
        val dx = tx - m.x; val dy = ty - m.y; val d = hypot(dx, dy); if (d < .03) return
        if (abs(dx) > .08) m.face = if (dx < 0) -1 else 1
        stepMob(m, dx / d * sp * dt, dy / d * sp * dt)
    }
    private fun mobIdle(m: Mob, dt: Double, f: Double) {
        m.wait -= dt
        if (m.wait <= 0) { m.wx = m.homeX + (rng.nextDouble() - .5) * 8; m.wy = m.homeY + (rng.nextDouble() - .5) * 6; m.wait = 2 + rng.nextDouble() * 4 }
        if (hypot(m.wx - m.x, m.wy - m.y) > .2) mobMove(m, m.wx, m.wy, m.def.spd * .45 * f, dt)
    }
    private fun clearLine(x0: Double, y0: Double, x1: Double, y1: Double): Boolean {
        val n = max(2, (hypot(x1 - x0, y1 - y0) * 2).toInt())
        for (i in 1 until n) { val t = i.toDouble() / n; val x = x0 + (x1 - x0) * t; val y = y0 + (y1 - y0) * t; if (O.solid(world.objAt(Math.floor(x).toInt(), Math.floor(y).toInt()))) return false }
        return true
    }
    private fun mobAI(m: Mob, dx: Double, dy: Double, dist: Double, dt: Double) {
        val d = m.def
        if (d.passive) {
            if (m.panic > 0) { m.panic -= dt; mobMove(m, m.x - dx, m.y - dy, d.spd * 2.4, dt) } else mobIdle(m, dt, 1.0)
            return
        }
        val aggro = if (m.kind == MobKind.SPIDER && !isNight && !m.agg) 0.0 else d.aggro
        val see = !inSafe(p.x, p.y) && dist < aggro && !fainted
        if (m.st == "idle" && see) m.st = "chase"
        if (m.st == "chase" && !see && m.kind != MobKind.BLASTER) m.st = "idle"
        when (m.kind) {
            MobKind.SLIME -> {
                val ph = m.t % 1.1; m.hopv = if (ph > .55) sin((ph - .55) / .55 * Math.PI) else 0.0
                val f = if (ph > .55) 2.4 else 0.0
                if (m.st == "idle") mobIdle(m, dt, f * .6)
                else { mobMove(m, p.x, p.y, d.spd * f, dt); if (dist < .7 && m.cd <= 0 && ph > .55) { hurtP(m.dmg, m); m.cd = 1.3 } }
            }
            MobKind.BOAR -> when (m.st) {
                "idle" -> mobIdle(m, dt, 1.0)
                "chase" -> { mobMove(m, p.x, p.y, d.spd, dt)
                    if (dist < 4.9 && dist > 1.0 && m.cd <= 0) { m.st = "wind"; m.w = .55; m.cx = dx / dist; m.cy = dy / dist }
                    else if (dist < .8 && m.cd <= 0) { hurtP((m.dmg * .6).toInt(), m); m.cd = 1.2 } }
                "wind" -> { m.w -= dt; m.face = if (dx < 0) -1 else 1; if (m.w <= 0) { m.st = "charge"; m.w = .5; m.hit = false } }
                "charge" -> { stepMob(m, m.cx * 6.2 * dt, m.cy * 6.2 * dt); if (!m.hit && dist < .8) { hurtP(m.dmg, m); m.hit = true }
                    m.w -= dt; if (m.w <= 0) { m.st = "chase"; m.cd = 1.9 } }
            }
            MobKind.WOLF -> when (m.st) {
                "idle" -> mobIdle(m, dt, .8)
                "chase" -> { mobMove(m, p.x, p.y, d.spd, dt); if (dist < 1.0 && m.cd <= 0) { m.st = "wind"; m.w = .32; m.cx = dx / dist.coerceAtLeast(.01); m.cy = dy / dist.coerceAtLeast(.01) } }
                "wind" -> { m.w -= dt; m.face = if (dx < 0) -1 else 1; if (m.w <= 0) { m.st = "lunge"; m.w = .22; m.hit = false } }
                "lunge" -> { stepMob(m, m.cx * 7.2 * dt, m.cy * 7.2 * dt); if (!m.hit && dist < .75) { hurtP(m.dmg, m); m.hit = true }
                    m.w -= dt; if (m.w <= 0) { m.st = "chase"; m.cd = 1.3 } }
            }
            MobKind.GOLEM -> when (m.st) {
                "idle" -> mobIdle(m, dt, .6)
                "chase" -> { if (dist > 1.3) mobMove(m, p.x, p.y, d.spd, dt) else if (m.cd <= 0) { m.st = "wind"; m.w = .95 }; m.face = if (dx < 0) -1 else 1 }
                "wind" -> { m.w -= dt; m.face = if (dx < 0) -1 else 1
                    if (m.w <= 0) { if (dist < 1.8) hurtP(m.dmg, m); burst(m.x, m.y, 0xFFC8CCDC.toInt(), 12); ev("slam"); m.st = "chase"; m.cd = 1.9 } }
            }
            MobKind.ZOMBIE -> when (m.st) {
                "idle" -> mobIdle(m, dt, .7)
                "chase" -> { mobMove(m, p.x, p.y, d.spd, dt); if (dist < 1.15 && m.cd <= 0) { m.st = "wind"; m.w = .42 } }
                "wind" -> { m.w -= dt; m.face = if (dx < 0) -1 else 1; if (m.w <= 0) { if (dist < 1.5) hurtP(m.dmg, m); m.st = "chase"; m.cd = 1.2 } }
            }
            MobKind.SKELETON -> when (m.st) {
                "idle" -> mobIdle(m, dt, .7)
                "chase" -> {
                    m.face = if (dx < 0) -1 else 1
                    if (dist < 4.0) mobMove(m, m.x - dx, m.y - dy, d.spd, dt)
                    else if (dist > 8.0) mobMove(m, p.x, p.y, d.spd, dt)
                    else { val s = if ((m.t.toInt() / 2) % 2 == 0) 1.0 else -1.0; mobMove(m, m.x - dy / dist * s, m.y + dx / dist * s, d.spd * .6, dt) }
                    if (dist < 10.0 && m.cd <= 0 && clearLine(m.x, m.y - .8, p.x, p.y - .8)) { m.st = "wind"; m.w = .6 }
                }
                "wind" -> { m.w -= dt; m.face = if (dx < 0) -1 else 1
                    if (m.w <= 0) { val l = dist.coerceAtLeast(.1); arrows.add(Arrow(m.x, m.y - .8, dx / l * 9.0, (dy - .4) / l * 9.0, m.dmg)); ev("arrow"); m.st = "chase"; m.cd = 2.0 } }
            }
            MobKind.SPIDER -> when (m.st) {
                "idle" -> mobIdle(m, dt, .8)
                "chase" -> { mobMove(m, p.x, p.y, d.spd, dt); if (dist < 2.6 && m.cd <= 0) { m.st = "wind"; m.w = .28; m.cx = dx / dist.coerceAtLeast(.01); m.cy = dy / dist.coerceAtLeast(.01) } }
                "wind" -> { m.w -= dt; if (m.w <= 0) { m.st = "lunge"; m.w = .26; m.hit = false } }
                "lunge" -> { stepMob(m, m.cx * 8.0 * dt, m.cy * 8.0 * dt); if (!m.hit && dist < .8) { hurtP(m.dmg, m); m.hit = true }
                    m.w -= dt; if (m.w <= 0) { m.st = "chase"; m.cd = 1.1 } }
            }
            MobKind.BLASTER -> when (m.st) {
                "idle" -> mobIdle(m, dt, .7)
                "chase" -> { mobMove(m, p.x, p.y, d.spd, dt); if (dist < 2.3 && m.cd <= 0) { m.st = "fuse"; m.w = 1.4; ev("fuse") } }
                "fuse" -> { m.w -= dt; if (dist > 5.0) { m.st = "chase"; m.cd = 1.5 } else if (m.w <= 0) explode(m) }
            }
            else -> {}
        }
    }
    private fun explode(m: Mob) {
        mobs.remove(m); ev("boom"); burst(m.x, m.y - .5, 0xFFFFB84A.toInt(), 26); burst(m.x, m.y - .5, 0xFF555566.toInt(), 14)
        val dist = hypot(p.x - m.x, p.y - m.y)
        if (dist < 3.4) hurtP(max(4, (m.dmg * (1 - dist / 3.6)).toInt()), m)
        for (o in mobs.toList()) if (o !== m && hypot(o.x - m.x, o.y - m.y) < 3.0) hitMob(o, 10, m.x, m.y, false, 7.0)
        val r = 2
        for (ty in Math.floor(m.y).toInt() - r..Math.floor(m.y).toInt() + r) for (tx in Math.floor(m.x).toInt() - r..Math.floor(m.x).toInt() + r) {
            if (hypot(tx + .5 - m.x, ty + .5 - m.y) > 2.3) continue
            val ob = world.objAt(tx, ty)
            if (ob == O.TALL || ob == O.FLOWER || O.isCrop(ob) || ob == O.TORCH) { world.setObj(tx, ty, O.NONE); val k = world.tileKey(tx, ty); crops.remove(k); torches.remove(k) }
        }
    }
    fun hitMob(m: Mob, dmg: Int, fx0: Double, fy0: Double, crit: Boolean, kb: Double = 5.2) {
        if (m.hp <= 0) return
        m.hp -= dmg; m.flash = .12; m.stun = max(m.stun, .22); p.rt = 8.0; m.agg = true
        if (m.def.passive) m.panic = 3.5
        if (m.st == "wind" || m.st == "charge" || m.st == "lunge") { m.st = "chase"; m.cd = max(m.cd, .9) }
        if (m.st == "idle" && !m.def.passive) m.st = "chase"
        val dx = m.x - fx0; val dy = m.y - fy0; val dd = hypot(dx, dy).coerceAtLeast(.001)
        val k = if (m.kind == MobKind.GOLEM) kb * .5 else kb
        m.kx = dx / dd * k; m.ky = dy / dd * k
        text(m.x, m.y - m.def.hgt - .2, (if (crit) "Kritis " else "") + "-$dmg", if (crit) 0xFFFFD54F.toInt() else 0xFFFFFFFF.toInt())
        burst(m.x, m.y - .4, 0xFFFF8A8A.toInt(), 6); ev("hit")
        if (m.hp <= 0) killMob(m)
    }
    private fun killMob(m: Mob) {
        mobs.remove(m); val d = m.def
        val c = d.coinMin + rng.nextInt(d.coinMax - d.coinMin + 1); if (c > 0) { p.coins += c; text(m.x, m.y - d.hgt - .5, "+$c koin", 0xFFFFD54F.toInt()) }
        for (dr in d.drops) if (rng.nextDouble() < dr.chance) { val n = dr.min + rng.nextInt(dr.max - dr.min + 1); add(dr.item, n); toast("Dapat $n ${Items.name(dr.item)}", 0xFF8BF6A8.toInt()) }
        addXp(d.xp); burst(m.x, m.y - .4, 0xFFFFE08A.toInt(), 14); ev("kill")
        // PERBAIKAN respawn: catat kematian agar spawner tidak memunculkan mob baru di dekat titik ini / langsung setelahnya.
        deaths.add(Death(m.x, m.y, clock)); lastKillAt = clock
    }
    private fun updateMobs(dt: Double) {
        val night = isNight
        for (i in mobs.indices.reversed()) {
            val m = mobs[i]
            m.t += dt; m.flash = max(0.0, m.flash - dt); m.cd = max(0.0, m.cd - dt)
            val dx = p.x - m.x; val dy = p.y - m.y; val dist = hypot(dx, dy)
            val g = world.groundAt(Math.floor(m.x).toInt(), Math.floor(m.y).toInt())
            val nocturnal = m.kind == MobKind.WOLF || m.kind == MobKind.ZOMBIE || m.kind == MobKind.SKELETON || m.kind == MobKind.BLASTER
            if (dist > 56 || (nocturnal && !night && g != G.SNOW && dist > 26 && !m.def.burns) || (m.kind == MobKind.BOAR && night && dist > 26)) { mobs.removeAt(i); continue }
            if (m.def.burns && !night) { m.hp -= (2.0 * dt).toInt().coerceAtLeast(0); m.flash = if ((m.t * 8).toInt() % 2 == 0) .1 else 0.0; if (rng.nextDouble() < dt * 6) burst(m.x, m.y - 1.0, 0xFFFF9A3C.toInt(), 1)
                m.max = m.max; if (rng.nextDouble() < dt * 1.6) { m.hp -= 1 }; if (m.hp <= 0) { mobs.removeAt(i); burst(m.x, m.y - .8, 0xFFFFB84A.toInt(), 10); continue } }
            if (m.kx != 0.0 || m.ky != 0.0) {
                stepMob(m, m.kx * dt, m.ky * dt); val f = Math.pow(.02, dt); m.kx *= f; m.ky *= f
                if (abs(m.kx) + abs(m.ky) < .25) { m.kx = 0.0; m.ky = 0.0 }
            }
            if (m.stun > 0) { m.stun -= dt; continue }
            mobAI(m, dx, dy, dist, dt)
        }
        for (i in mobs.indices) for (j in i + 1 until mobs.size) {
            val a = mobs[i]; val b = mobs[j]; val ddx = b.x - a.x; val ddy = b.y - a.y; val dd = hypot(ddx, ddy)
            if (dd > 0 && dd < .6) { val q = (.6 - dd) * .25; stepMob(a, -ddx / dd * q, -ddy / dd * q); stepMob(b, ddx / dd * q, ddy / dd * q) }
        }
        for (i in arrows.indices.reversed()) {
            val a = arrows[i]; a.life -= dt; a.x += a.vx * dt; a.y += a.vy * dt
            val hitWall = O.solid(world.objAt(Math.floor(a.x).toInt(), Math.floor(a.y + .8).toInt()))
            if (a.life <= 0 || hitWall) { arrows.removeAt(i); continue }
            if (hypot(a.x - p.x, a.y - (p.y - .8)) < .45) { hurtP(a.dmg, null); arrows.removeAt(i) }
        }
    }

    // ---------------------------------------------------------------- spawner
    val killLockSec = 25.0; val deathZoneTiles = 30.0; val deathZoneSec = 180.0; val spawnMinDist = 20.0; val spawnMaxDist = 32.0

    private fun countNear(k: MobKind, r: Double) = mobs.count { it.kind == k && hypot(it.x - p.x, it.y - p.y) < r }
    private fun nearTorch(x: Double, y: Double): Boolean {
        if (torches.isEmpty()) return false
        val tx = Math.floor(x).toInt(); val ty = Math.floor(y).toInt()
        for (k in torches) { val kx = (k shr 32).toInt(); val ky = k.toInt(); if (abs(kx - tx) < 9 && abs(ky - ty) < 9 && hypot(kx + .5 - x, ky + .5 - y) < 9.0) return true }
        return false
    }

    fun trySpawn(): Mob? {
        if (clock - lastKillAt < killLockSec) return null
        for (i in 0 until 24) {
            val ang = rng.nextDouble() * 6.2832; val dist = spawnMinDist + rng.nextDouble() * (spawnMaxDist - spawnMinDist)
            val x = p.x + cos(ang) * dist; val y = p.y + sin(ang) * dist
            if (hypot(x, y + 3.0) < SAFE_RADIUS + 4) continue
            if (deaths.any { clock - it.t < deathZoneSec && hypot(it.x - x, it.y - y) < deathZoneTiles }) continue
            val tx = Math.floor(x).toInt(); val ty = Math.floor(y).toInt()
            val g = world.groundAt(tx, ty)
            if (G.isWater(g) || !world.canStand(x, y, .35)) continue
            val night = isNight; val cand = ArrayList<Pair<MobKind, Int>>()
            fun opt(k: MobKind, cap: Int, w: Int) { if (countNear(k, 40.0) < cap) cand.add(Pair(k, w)) }
            val dark = !nearTorch(x, y)
            val grassy = g == G.GRASS || g == G.FOREST
            if (grassy) { opt(MobKind.COW, 2, 3); opt(MobKind.PIG, 2, 3); opt(MobKind.SHEEP, 2, 3); opt(MobKind.CHICKEN, 3, 3) }
            if (!night) {
                if (g == G.GRASS) { opt(MobKind.SLIME, 3, 4) }
                if (grassy) opt(MobKind.BOAR, 2, 2)
            } else if (dark) {
                if (grassy || g == G.SAND) { opt(MobKind.ZOMBIE, 4, 5); opt(MobKind.SKELETON, 2, 3); opt(MobKind.BLASTER, 1, 2) }
                if (grassy) { opt(MobKind.WOLF, 2, 3); opt(MobKind.SLIME, 2, 2) }
                if (g == G.FOREST) opt(MobKind.SPIDER, 2, 3)
            }
            if (dark) {
                if (g == G.SNOW) { opt(MobKind.WOLF, 2, 3); opt(MobKind.GOLEM, 1, 1) }
                if (g == G.ROCK) { opt(MobKind.GOLEM, 2, 2); opt(MobKind.SPIDER, 2, 3); opt(MobKind.SKELETON, 1, 2) }
            }
            if (cand.isEmpty()) continue
            var tot = 0; for (c in cand) tot += c.second
            var r = rng.nextInt(tot); var kind = cand[0].first
            for (c in cand) { if (r < c.second) { kind = c.first; break }; r -= c.second }
            val m = Mob(kind, x, y); val sc = 1 + (p.lvl - 1) * .06
            if (!m.def.passive) { m.max = Math.round(m.def.hp * sc).toInt(); m.hp = m.max; m.dmg = Math.round(m.def.dmg * (1 + (p.lvl - 1) * .05)).toInt() }
            m.face = if (rng.nextBoolean()) 1 else -1
            mobs.add(m); return m
        }
        return null
    }

    // ---------------------------------------------------------------- peta
    fun reveal(force: Boolean = false) {
        val r = 26.0
        val c0x = Math.floorDiv(Math.floor(p.x - r).toInt(), MAP_CELL); val c1x = Math.floorDiv(Math.floor(p.x + r).toInt(), MAP_CELL)
        val c0y = Math.floorDiv(Math.floor(p.y - r).toInt(), MAP_CELL); val c1y = Math.floorDiv(Math.floor(p.y + r).toInt(), MAP_CELL)
        for (cy in c0y..c1y) for (cx in c0x..c1x) {
            val mx = cx * MAP_CELL + MAP_CELL / 2.0; val my = cy * MAP_CELL + MAP_CELL / 2.0
            if (hypot(mx - p.x, my - p.y) < r + 8) explored.add(cellKey(cx, cy))
        }
    }
    fun addWaypoint(): Waypoint {
        val cols = intArrayOf(0xFFFF5A6A.toInt(), 0xFF3DDBC0.toInt(), 0xFFFFD54F.toInt(), 0xFFB07AFF.toInt(), 0xFFFF9A3C.toInt())
        val w = Waypoint(p.x, p.y, "Penanda ${waypoints.size + 1}", cols[waypoints.size % cols.size]); waypoints.add(w); return w
    }

    /** Tahap tumbuh 0..2 menurut waktu tanam. */
    fun cropStage(k: Long): Int { val t = crops[k] ?: return 2; val e = clock - t; return if (e < CROP_T1) 0 else if (e < CROP_T2) 1 else 2 }
    private fun growCrops() {
        for ((k, _) in crops) {
            val tx = (k shr 32).toInt(); val ty = k.toInt(); val o = world.objAt(tx, ty)
            if (!O.isCrop(o)) continue
            val want = O.CROP0 + cropStage(k); if (want != o) world.setObj(tx, ty, want)
        }
    }

    // ---------------------------------------------------------------- loop utama
    fun update(dt0: Double, jx: Double, jy: Double, attackHeld: Boolean) {
        val dt = min(dt0, .05)
        clock += dt; timeMin += dt * 1.2; if (timeMin >= 1440) { timeMin -= 1440; day++ }
        for (i in fx.indices.reversed()) { val f = fx[i]; f.life -= dt; f.x += f.vx * dt; f.y += f.vy * dt; if (f.text == null) f.vy += 3.5 * dt; if (f.life <= 0) fx.removeAt(i) }
        for (i in toasts.indices.reversed()) { toasts[i].life -= dt; if (toasts[i].life <= 0) toasts.removeAt(i) }
        if (fainted) return
        p.ivt = max(0.0, p.ivt - dt); p.cd = max(0.0, p.cd - dt); p.rt -= dt
        movePlayer(dt, jx, jy)
        if (attackHeld) act()
        updateSwing(dt)
        updateMobs(dt)
        spawnT -= dt
        if (spawnT <= 0) { spawnT = 4.0; trySpawn() }
        cropT -= dt; if (cropT <= 0) { cropT = 2.0; growCrops() }
        // lapar & pemulihan
        p.food = max(0.0, p.food - dt * (if (p.moving) .16 else .09))
        val mh = p.maxHp().toDouble()
        if (p.food <= 0.0) { if (p.hp > 1.0) p.hp = max(1.0, p.hp - dt * .6); if ((clock * 2).toInt() % 14 == 0) tip("Kamu kelaparan! Makan sesuatu.") }
        else if (p.hp < mh && p.rt <= 0 && p.food > 30) p.hp = min(mh, p.hp + dt * (if (p.food > 80) 2.0 else 1.2))
        if (hypot(p.x, p.y + 3.0) < 5.0 && p.hp < mh) p.hp = min(mh, p.hp + dt * 6)
        revealT -= dt; if (revealT <= 0) { revealT = .5; reveal() }
        if ((clock * 2).toInt() % 40 == 0) world.trim(Math.floorDiv(Math.floor(p.x).toInt(), World.CS), Math.floorDiv(Math.floor(p.y).toInt(), World.CS), 7)
    }
}
