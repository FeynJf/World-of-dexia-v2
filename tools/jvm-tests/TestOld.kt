import com.feynjf.daxia.game.*
import kotlin.math.hypot

var fails = 0
fun check(name: String, ok: Boolean, extra: String = "") { println((if (ok) "  OK   " else "  GAGAL") + " " + name + (if (extra.isNotEmpty()) "  [" + extra + "]" else "")); if (!ok) fails++ }

fun findLand(g: Game, fromX: Int, fromY: Int, want: Int): Pair<Double, Double>? {
    for (r in 0 until 400 step 3) for (a in 0 until 360 step 15) {
        val x = fromX + (r * Math.cos(Math.toRadians(a.toDouble()))).toInt(); val y = fromY + (r * Math.sin(Math.toRadians(a.toDouble()))).toInt()
        if (g.world.groundAt(x, y) == want && g.world.canStand(x + .5, y + .5, .35)) return Pair(x + .5, y + .5)
    }
    return null
}

fun mainOld() {
    println("== 1. Terrain ==")
    val g = Game(12345L)
    val names = arrayOf("laut dalam", "laut dangkal", "pasir", "rumput", "hutan", "batu", "salju")
    for ((ox, oy) in listOf(0 to 0, 3000 to -2000, -50000 to 80000)) {
        val cnt = IntArray(7); var n = 0
        for (y in oy - 150 until oy + 150 step 2) for (x in ox - 150 until ox + 150 step 2) { cnt[g.world.groundAt(x, y)]++; n++ }
        println("  area ($ox,$oy): " + cnt.indices.joinToString("  ") { names[it] + " " + (100 * cnt[it] / n) + "%" })
    }
    check("titik awal (0,3.5) bisa diinjak", g.world.canStand(.5, 3.5, .24))
    var land = true; for (y in -10..10) for (x in -10..10) if (G.isWater(g.world.groundAt(x, y))) land = false
    check("area 21x21 di sekitar titik awal semuanya daratan", land)
    check("Kristal Daxia ada di (0,-3)", g.world.objAt(0, -3) == O.CRYSTAL)

    println("== 2. Determinisme & tanpa batas ==")
    val g2 = Game(12345L); val g3 = Game(999L)
    var same = true; var diff = 0
    for (i in 0 until 500) { val x = i * 7 - 1700; val y = i * 5 - 900; if (g.world.groundAt(x, y) != g2.world.groundAt(x, y)) same = false; if (g.world.groundAt(x, y) != g3.world.groundAt(x, y)) diff++ }
    check("seed sama -> dunia sama", same); check("seed beda -> dunia beda", diff > 50, "$diff/500 berbeda")
    var ok = true
    try { for (c in listOf(10_000_000, -10_000_000, 1_500_000_000)) { g.world.groundAt(c, -c / 2); g.world.objAt(-c, c); g.world.mapColor(c, c) } } catch (e: Throwable) { ok = false; println(e) }
    check("koordinat sangat jauh (hingga 1,5 miliar petak) tidak error", ok)
    val gg = Game(7L); gg.p.x = 100000.0; gg.p.y = 100000.0
    for (i in 0 until 200) gg.update(.05, 1.0, 0.0, false)
    check("kamera/pemain jauh dari asal tetap berjalan", gg.p.x > 100000.0, "x=" + gg.p.x)
    val before = gg.world.loadedChunks()
    gg.p.x = 5_000_000.0; gg.world.chunk(Math.floorDiv(5_000_000, 32), 0); gg.world.trim(Math.floorDiv(5_000_000, 32), 0, 7)
    check("chunk jauh dibuang agar memori terjaga", gg.world.loadedChunks() < 200, "chunk dimuat=" + gg.world.loadedChunks() + " sebelumnya=" + before)

    println("== 3. Pertarungan & loot ==")
    val c = Game(12345L)
    val m = Mob(MobKind.SLIME, c.p.x + 1.0, c.p.y); c.mobs.add(m); c.p.dir = 2
    var guard = 0
    while (c.mobs.contains(m) && guard++ < 2000) { m.x = c.p.x + 1.0; m.y = c.p.y; m.st = "idle"; m.wait = 99.0; c.update(.05, 0.0, 0.0, true) }
    check("slime bisa dikalahkan dengan serangan", !c.mobs.contains(m), "tebasan=" + guard)
    check("kematian tercatat untuk spawner", c.deaths.size == 1)
    check("koin bertambah", c.p.coins > 0, "koin=" + c.p.coins)
    // panen pohon
    val h = Game(12345L); var tx = 0; var ty = 0; var found = false
    loop@ for (y in 10..60) for (x in -40..40) if (h.world.objAt(x, y) == O.TREE && !G.isWater(h.world.groundAt(x, y)) && h.world.canStand(x + .5, y + 1.6, .24)) { tx = x; ty = y; found = true; break@loop }
    if (found) { h.p.x = tx + .5; h.p.y = ty + 1.55; h.p.dir = 3; var k = 0; while (h.world.objAt(tx, ty) == O.TREE && k++ < 80) { h.update(.05, 0.0, 0.0, true) }
        check("pohon bisa ditebang jadi kayu", (h.p.inv["wood"] ?: 0) >= 2 && h.world.objAt(tx, ty) == O.STUMP, "kayu=" + h.p.inv["wood"]) } else check("pohon ditemukan untuk uji", false)

    println("== 4. RESPAWN MOB (perbaikan) ==")
    val r = Game(2024L)
    val spot = findLand(r, 200, 200, G.GRASS)!!
    r.p.x = spot.first; r.p.y = spot.second
    // dewasa: pastikan siang
    r.timeMin = 10.0 * 60
    // 4a. tanpa kematian, mob bisa muncul tapi tidak pernah dekat pemain
    var minDist = 1e9; var spawned = 0
    for (i in 0 until 1200) { val before = r.mobs.size; r.p.x = spot.first; r.p.y = spot.second; r.p.hp = 9999.0; r.update(.05, 0.0, 0.0, false)
        if (r.mobs.size > before) { spawned++; val nm = r.mobs.last(); minDist = minOf(minDist, hypot(nm.x - r.p.x, nm.y - r.p.y)) }
        r.timeMin = 10.0 * 60 }
    check("mob muncul seiring waktu", spawned > 0, "muncul=" + spawned)
    check("mob tidak pernah muncul dalam radius 20 petak dari pemain (di luar layar)", minDist >= 19.9, "terdekat=" + "%.1f".format(minDist))
    // 4b. bunuh semua mob lalu amati
    val killedAt = ArrayList<Pair<Double, Double>>()
    for (mm in r.mobs.toList()) { killedAt.add(Pair(mm.x, mm.y)); r.hitMob(mm, 9999, r.p.x, r.p.y, false) }
    val t0 = r.clock
    check("semua mob dibunuh", r.mobs.isEmpty(), "dibunuh=" + killedAt.size)
    var spawnWithin25 = 0; var nearDeath = 0; var firstSpawnAt = -1.0
    for (i in 0 until (200 / .05).toInt()) {   // 200 detik
        val before = r.mobs.size; r.p.x = spot.first; r.p.y = spot.second; r.p.hp = 9999.0; r.timeMin = 10.0 * 60; r.update(.05, 0.0, 0.0, false)
        if (r.mobs.size > before) { val nm = r.mobs.last(); val el = r.clock - t0; if (firstSpawnAt < 0) firstSpawnAt = el
            if (el < 25.0) spawnWithin25++
            if (el < 180.0 && killedAt.any { hypot(it.first - nm.x, it.second - nm.y) < 30.0 }) nearDeath++ }
    }
    check("tidak ada mob baru dalam 25 detik setelah membunuh", spawnWithin25 == 0, "spawn<25s=" + spawnWithin25)
    check("tidak ada mob baru dalam 30 petak dari titik kematian selama 180 detik", nearDeath == 0, "dekat kematian=" + nearDeath)
    println("     spawn pertama setelah pembunuhan: " + (if (firstSpawnAt < 0) "belum ada dalam 200 dtk" else "%.0f dtk".format(firstSpawnAt)))

    println("== 5. Malam & kematian pemain ==")
    val n = Game(2024L); val sp2 = findLand(n, 200, 200, G.GRASS)!!; n.p.x = sp2.first; n.p.y = sp2.second
    n.timeMin = 22.0 * 60; var wolves = 0
    for (i in 0 until 1600) { n.p.hp = 9999.0; n.timeMin = 22.0 * 60; n.update(.05, 0.0, 0.0, false) }
    wolves = n.mobs.count { it.kind == MobKind.WOLF }; check("serigala muncul di malam hari", wolves > 0, "serigala=" + wolves)
    val dd = Game(1L); dd.p.x = 200.0; dd.p.y = 200.0; dd.p.coins = 100; dd.hurtP(500, null)
    check("HP habis -> pingsan, kehilangan 12% koin", dd.fainted && dd.p.coins == 88, "koin=" + dd.p.coins)
    dd.respawn(); check("respawn di Kristal Daxia dengan setengah HP", !dd.fainted && Math.abs(dd.p.x - .5) < .01 && dd.p.hp == (dd.p.maxHp() / 2).toDouble())
    val safe = Game(1L); safe.p.x = 0.5; safe.p.y = 3.5; safe.hurtP(50, null); check("zona aman: tidak terluka di dekat Kristal", safe.p.hp == 100.0)

    println("== 6. Peta ==")
    val mp = Game(55L); val before2 = mp.explored.size
    mp.p.x += 300.0; mp.reveal(); check("jelajah ke tempat baru menambah area peta", mp.explored.size > before2, "sel " + before2 + " -> " + mp.explored.size)
    val w = mp.addWaypoint(); check("penanda bisa ditambah", mp.waypoints.size == 1 && w.name.startsWith("Penanda"))
    check("warna peta valid (opaque)", (mp.world.mapColor(5, 5).toLong() and 0xFF000000L) == 0xFF000000L)

    println("== 7. Simpan & muat ==")
    val s = Game(777L); s.p.x = 123.4; s.p.y = -56.7; s.p.lvl = 4; s.p.xp = 20; s.p.coins = 321; s.p.hp = 77.0; s.p.inv["wood"] = 5; s.p.inv["berry"] = 2; s.timeMin = 1000.0; s.day = 3
    s.addWaypoint(); s.waypoints[0].name = "Rumah, utama:1;"; s.world.setObj(3, 4, O.STUMP); s.world.setObj(-9, -8, O.NONE); s.reveal(true)
    val txt = SaveCodec.encode(s); val l = SaveCodec.decode(txt)!!
    check("seed sama", l.seed == 777L); check("posisi & statistik sama", l.p.x == 123.4 && l.p.y == -56.7 && l.p.lvl == 4 && l.p.coins == 321 && l.p.hp == 77.0)
    check("inventaris sama", l.p.inv["wood"] == 5 && l.p.inv["berry"] == 2); check("waktu sama", l.timeMin == 1000.0 && l.day == 3)
    check("nama penanda dengan karakter khusus selamat", l.waypoints.size == 1 && l.waypoints[0].name == "Rumah, utama:1;")
    check("perubahan dunia (pohon ditebang) tersimpan", l.world.objAt(3, 4) == O.STUMP && l.world.objAt(-9, -8) == O.NONE)
    check("area peta tersimpan", l.explored.containsAll(s.explored) && l.explored.size >= s.explored.size)
    check("data rusak ditolak tanpa crash", SaveCodec.decode("sampah") == null)
    println(if (fails == 0) "\nSEMUA UJI LULUS" else "\n$fails UJI GAGAL")
    
}
