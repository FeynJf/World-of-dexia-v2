import com.feynjf.daxia.game.*
import kotlin.math.hypot

fun findTile(g: Game, from: Pair<Int, Int>, ground: Int, minFromOrigin: Double = 0.0): Pair<Double, Double>? {
    for (r in 0 until 600 step 3) for (a in 0 until 360 step 12) {
        val x = from.first + (r * Math.cos(Math.toRadians(a.toDouble()))).toInt(); val y = from.second + (r * Math.sin(Math.toRadians(a.toDouble()))).toInt()
        if (hypot(x.toDouble(), y + 3.0) < minFromOrigin) continue
        if (g.world.groundAt(x, y) == ground && g.world.canStand(x + .5, y + .5, .4)) return Pair(x + .5, y + .5)
    }
    return null
}
fun step35(g: Game, secs: Double, jx: Double = 0.0, jy: Double = 0.0, atk: Boolean = false) { var t = 0.0; while (t < secs) { g.update(.05, jx, jy, atk); t += .05 } }
fun clearArea(g: Game, cx: Double, cy: Double, r: Int) { for (y in cy.toInt() - r..cy.toInt() + r) for (x in cx.toInt() - r..cx.toInt() + r) if (g.world.objAt(x, y) != O.NONE) g.world.setObj(x, y, O.NONE) }

fun main() {
    mainOld()
    println("\n===== UPDATE 3.5 =====")
    println("== A. Data item & resep ==")
    var bad = ""
    for (r in Items.recipes) { if (!Items.all.containsKey(r.out)) bad += r.out + " "; for (k in r.inputs.keys) if (!Items.all.containsKey(k)) bad += k + " " }
    check("semua resep memakai item yang terdaftar", bad.isEmpty(), bad)
    for (m in MobKind.values()) if (!Defs.mob.containsKey(m)) check("definisi mob " + m, false)
    check("12 jenis mob terdefinisi (4 lama + 8 baru)", Defs.mob.size == 12)
    for (m in Defs.mob.values) for (d in m.drops) if (!Items.all.containsKey(d.item)) bad += d.item
    check("semua drop mob terdaftar sebagai item", bad.isEmpty(), bad)

    println("== B. Kerajinan dari nol ==")
    val g = Game(4242L); val gs = findTile(g, Pair(80, 80), G.GRASS, 30.0)!!
    g.p.x = gs.first; g.p.y = gs.second; clearArea(g, g.p.x, g.p.y, 6)
    g.timeMin = 10.0 * 60
    // taruh pohon di depan, tebang dengan tangan
    val tx = Math.floor(g.p.x).toInt() + 1; val ty = Math.floor(g.p.y - .2).toInt(); g.world.setObj(tx, ty, O.TREE); g.p.dir = 2
    var guard = 0; while (g.world.objAt(tx, ty) == O.TREE && guard++ < 400) step35(g, .05, 0.0, 0.0, true)
    check("pohon bisa ditebang dengan tangan kosong", g.world.objAt(tx, ty) == O.STUMP && g.p.count("wood") >= 2, "kayu=" + g.p.count("wood"))
    check("tidak bisa membuat kapak tanpa Meja Kerja", !g.craft(Items.recipes.first { it.out == "axe_wood" }))
    g.add("wood", 20)
    check("Meja Kerja bisa dibuat tanpa stasiun", g.craft(Items.recipes.first { it.out == "workbench" }))
    g.p.sel = g.hotbar().indexOf("workbench"); check("Meja Kerja muncul di hotbar", g.p.sel > 0)
    step35(g, .6); g.act(); check("Meja Kerja terpasang di depan pemain", g.world.objAt(Math.floor(g.p.x + 1.0).toInt(), Math.floor(g.p.y - .25).toInt()) == O.WORKBENCH)
    check("dekat Meja Kerja terdeteksi", g.near(O.WORKBENCH))
    check("Beliung Kayu bisa dibuat di dekat Meja Kerja", g.craft(Items.recipes.first { it.out == "pick_wood" }) && g.toolTier("pick") == 1)
    g.add("wood", 20); g.add("stone", 30)
    check("Beliung Batu", g.craft(Items.recipes.first { it.out == "pick_stone" }) && g.toolTier("pick") == 2)
    val far = Game(4242L); far.p.x = gs.first + 20; far.p.y = gs.second; far.add("wood", 10)
    check("jauh dari Meja Kerja resep stasiun gagal", !far.craft(Items.recipes.first { it.out == "pick_wood" }))

    println("== C. Tier alat & ore ==")
    fun mineTest(o: Int, tier: Int): Int {
        val m = Game(11L); val sp = findTile(m, Pair(90, 90), G.GRASS, 30.0)!!; m.p.x = sp.first; m.p.y = sp.second; clearArea(m, m.p.x, m.p.y, 4); m.p.dir = 2
        if (tier >= 1) m.add("pick_wood", 1); if (tier >= 2) m.add("pick_stone", 1); if (tier >= 3) m.add("pick_iron", 1)
        val x = Math.floor(m.p.x).toInt() + 1; val y = Math.floor(m.p.y - .2).toInt(); m.world.setObj(x, y, o)
        var k = 0; while (m.world.objAt(x, y) == o && k++ < 600) step35(m, .05, 0.0, 0.0, true); return if (m.world.objAt(x, y) == o) 0 else 1
    }
    check("batu tidak bisa ditambang tanpa beliung", mineTest(O.ROCK, 0) == 0)
    check("batu bisa ditambang dengan Beliung Kayu", mineTest(O.ROCK, 1) == 1)
    check("bijih besi butuh Beliung Batu", mineTest(O.IRON, 1) == 0 && mineTest(O.IRON, 2) == 1)
    check("emas & berlian butuh Beliung Besi", mineTest(O.GOLD, 2) == 0 && mineTest(O.GOLD, 3) == 1 && mineTest(O.DIAMOND, 2) == 0 && mineTest(O.DIAMOND, 3) == 1)
    var ores = IntArray(4)
    for (y in 1000 until 1400 step 1) for (x in 1000 until 1400 step 1) { when (g.world.objAt(x, y)) { O.COAL -> ores[0]++; O.IRON -> ores[1]++; O.GOLD -> ores[2]++; O.DIAMOND -> ores[3]++ } }
    var ores2 = IntArray(4)
    for (y in -3000 until -2600 step 1) for (x in 2000 until 2400 step 1) { when (g.world.objAt(x, y)) { O.COAL -> ores2[0]++; O.IRON -> ores2[1]++; O.GOLD -> ores2[2]++; O.DIAMOND -> ores2[3]++ } }
    check("bijih ada di dunia (batu bara/besi/emas)", (ores[0] + ores2[0]) > 0 && (ores[1] + ores2[1]) > 0 && (ores[2] + ores2[2]) > 0, "batubara=" + (ores[0] + ores2[0]) + " besi=" + (ores[1] + ores2[1]) + " emas=" + (ores[2] + ores2[2]) + " berlian=" + (ores[3] + ores2[3]))

    println("== D. Tungku & obor ==")
    val f = Game(5L); val fs = findTile(f, Pair(60, 60), G.GRASS, 30.0)!!; f.p.x = fs.first; f.p.y = fs.second; clearArea(f, f.p.x, f.p.y, 6)
    f.add("iron_ore", 2); f.add("coal", 3); f.add("raw_meat", 1); f.add("stone", 8); f.add("furnace", 0)
    check("tanpa Tungku tidak bisa melebur", !f.craft(Items.recipes.first { it.out == "iron" }))
    f.world.setObj(Math.floor(f.p.x).toInt() + 1, Math.floor(f.p.y).toInt(), O.FURNACE)
    check("dengan Tungku: bijih besi -> besi", f.craft(Items.recipes.first { it.out == "iron" }) && f.p.count("iron") == 1 && f.p.count("iron_ore") == 1 && f.p.count("coal") == 2)
    check("daging mentah -> daging panggang", f.craft(Items.recipes.first { it.out == "steak" }) && f.p.count("steak") == 1)
    f.add("torch", 1); f.p.sel = f.hotbar().indexOf("torch"); f.p.dir = 0; f.act()
    check("obor terpasang & tercatat", f.torches.size == 1)

    println("== E. Lapar & makan ==")
    val h = Game(6L); h.p.x = 300.0; h.p.y = 300.0; h.p.food = 50.0; h.p.hp = 9999.0
    step35(h, 20.0); check("lapar menurun seiring waktu", h.p.food < 50.0, "lapar=%.1f".format(h.p.food))
    h.p.food = 0.0; h.p.hp = 60.0; step35(h, 200.0); check("kelaparan menguras HP tapi tidak membunuh (min 1)", h.p.hp >= 1.0 && h.p.hp < 60.0 && !h.fainted, "hp=%.1f".format(h.p.hp))
    h.add("steak", 1); h.p.sel = h.hotbar().indexOf("steak"); h.p.cd = 0.0; h.act(); check("makan daging panggang mengisi lapar", h.p.food >= 37.0, "lapar=%.0f".format(h.p.food))
    h.p.food = 100.0; h.add("bread", 1); h.p.cd = 0.0; h.eat("bread"); check("tidak makan saat sudah kenyang", h.p.count("bread") == 1)

    println("== F. Pertanian ==")
    val c = Game(7L); val cs = findTile(c, Pair(70, 70), G.GRASS, 30.0)!!; c.p.x = cs.first; c.p.y = cs.second; clearArea(c, c.p.x, c.p.y, 6); c.p.dir = 2
    c.add("seed", 2); c.p.sel = c.hotbar().indexOf("seed"); c.act()
    val kx = Math.floor(c.p.x + 1.0).toInt(); val ky = Math.floor(c.p.y - .25).toInt()
    check("benih tertanam di rumput", c.world.objAt(kx, ky) == O.CROP0)
    step35(c, Game.CROP_T1 + 4); check("tanaman tumbuh ke tahap 2", c.world.objAt(kx, ky) == O.CROP1)
    c.p.cd = 0.0; c.p.sel = 0; c.attack(); step35(c, .6); check("memanen tanaman belum matang tidak memberi gandum", c.p.count("wheat") == 0)
    step35(c, Game.CROP_T2); check("tanaman matang", c.world.objAt(kx, ky) == O.CROP2)
    c.p.cd = 0.0; c.p.dir = 2; c.attack(); step35(c, .6); check("panen matang -> gandum + benih", c.p.count("wheat") >= 1 && c.p.count("seed") >= 1 && c.world.objAt(kx, ky) == O.NONE, "gandum=" + c.p.count("wheat"))
    c.add("wheat", 3); check("roti dari 3 gandum", c.craft(Items.recipes.first { it.out == "bread" }))

    println("== G. Tempat tidur ==")
    val b = Game(8L); val bs = findTile(b, Pair(75, 75), G.GRASS, 30.0)!!; b.p.x = bs.first; b.p.y = bs.second; clearArea(b, b.p.x, b.p.y, 6); b.p.dir = 2
    b.add("bed", 1); b.p.sel = b.hotbar().indexOf("bed"); b.act(); val bx = Math.floor(b.p.x + 1.0).toInt(); val by = Math.floor(b.p.y - .25).toInt()
    check("tempat tidur terpasang", b.world.objAt(bx, by) == O.BED)
    b.timeMin = 12 * 60.0; b.p.sel = 0; run { var k = 0; while (b.world.objAt(bx, by) == O.BED && k++ < 6) { b.p.cd = 0.0; b.p.dir = 2; b.attack(); step35(b, .6) } }; check("siang hari: tempat tidur dibongkar, bukan dipakai tidur", b.world.objAt(bx, by) == O.NONE && b.p.count("bed") == 1)
    b.p.sel = b.hotbar().indexOf("bed"); b.p.cd = 0.0; b.act(); b.timeMin = 22 * 60.0; b.p.sel = 0; b.p.hp = 20.0; b.p.cd = 0.0; b.attack(); step35(b, .5)
    check("malam hari: tidur melompat ke pagi, HP penuh, titik kembali disimpan", b.hour == 6 && b.p.hp >= b.p.maxHp() - 3 && Math.abs(b.p.spawnX - (bx + .5)) < .01, "jam=" + b.hour + " hp=" + b.p.hp)
    b.hurtP(9999, null); b.respawn(); check("pingsan -> bangun di dekat tempat tidur", hypot(b.p.x - (bx + .5), b.p.y - (by + 1.5)) < .01)

    println("== H. Mob baru ==")
    fun arena(seed: Long, night: Boolean): Game { val a = Game(seed); val sp = findTile(a, Pair(120, 120), G.GRASS, 40.0)!!; a.p.x = sp.first; a.p.y = sp.second; clearArea(a, a.p.x, a.p.y, 14); a.timeMin = if (night) 23 * 60.0 else 11 * 60.0; a.p.hp = 9999.0; return a }
    // sapi: pasif, kabur saat dipukul, drop
    run { val a = arena(21L, false); val cow = Mob(MobKind.COW, a.p.x + 3, a.p.y); a.mobs.add(cow); step35(a, 2.0); check("sapi tidak menyerang", a.p.hp == 9999.0)
        val d0 = hypot(cow.x - a.p.x, cow.y - a.p.y); a.hitMob(cow, 1, a.p.x, a.p.y, false); step35(a, 1.5); check("sapi kabur saat dipukul", hypot(cow.x - a.p.x, cow.y - a.p.y) > d0 + 1.0)
        a.hitMob(cow, 99, a.p.x, a.p.y, false); check("sapi mati -> daging/kulit", a.p.count("raw_meat") + a.p.count("leather") > 0, "daging=" + a.p.count("raw_meat")) }
    run { val a = arena(22L, false); a.hitMob(Mob(MobKind.SHEEP, a.p.x + 2, a.p.y).also { a.mobs.add(it) }, 99, a.p.x, a.p.y, false); check("domba -> wol", a.p.count("wool") >= 1) }
    run { val a = arena(23L, false); a.hitMob(Mob(MobKind.CHICKEN, a.p.x + 2, a.p.y).also { a.mobs.add(it) }, 99, a.p.x, a.p.y, false); a.hitMob(Mob(MobKind.PIG, a.p.x + 2, a.p.y).also { a.mobs.add(it) }, 99, a.p.x, a.p.y, false); check("ayam & babi memberi bahan", a.p.count("raw_meat") >= 1) }
    // zombi
    run { val a = arena(24L, true); val z = Mob(MobKind.ZOMBIE, a.p.x + 4, a.p.y); a.mobs.add(z); a.p.hp = 100.0; step35(a, 8.0); check("zombi mengejar dan melukai pemain", a.p.hp < 100.0, "hp=%.0f".format(a.p.hp)) }
    run { val a = arena(25L, false); val z = Mob(MobKind.ZOMBIE, a.p.x + 18, a.p.y); a.mobs.add(z); val c0 = a.p.coins; step35(a, 25.0); check("zombi terbakar di siang hari tanpa drop", !a.mobs.contains(z) && a.p.coins == c0) }
    // kerangka
    run { val a = arena(26L, true); val sk = Mob(MobKind.SKELETON, a.p.x + 7, a.p.y); a.mobs.add(sk); a.p.hp = 100.0; var shot = false; var t = 0.0; while (t < 12) { a.update(.05, 0.0, 0.0, false); if (a.arrows.isNotEmpty()) shot = true; t += .05 }
        check("kerangka menembak panah", shot); check("panah melukai pemain", a.p.hp < 100.0, "hp=%.0f".format(a.p.hp)) }
    run { val a = arena(27L, true); val sk = Mob(MobKind.SKELETON, a.p.x + 7, a.p.y); a.mobs.add(sk); for (yy in -3..3) a.world.setObj(Math.floor(a.p.x).toInt() + 3, Math.floor(a.p.y).toInt() + yy, O.WALL); a.p.hp = 100.0
        var t = 0.0; var shot = 0; while (t < 8) { a.update(.05, 0.0, 0.0, false); t += .05; if (a.arrows.isNotEmpty()) shot++ }
        check("dinding kayu menghalangi pandangan & panah", a.p.hp == 100.0, "hp=%.0f tembakan=%d".format(a.p.hp, shot)) }
    // laba-laba
    run { val a = arena(28L, false); val sp = Mob(MobKind.SPIDER, a.p.x + 4, a.p.y); a.mobs.add(sp); a.p.hp = 100.0; step35(a, 5.0); check("laba-laba netral di siang hari", a.p.hp == 100.0)
        a.hitMob(sp, 1, a.p.x, a.p.y, false); step35(a, 6.0); check("laba-laba menyerang setelah dipukul", a.p.hp < 100.0, "hp=%.0f".format(a.p.hp)) }
    run { val a = arena(29L, true); a.mobs.add(Mob(MobKind.SPIDER, a.p.x + 5, a.p.y)); a.p.hp = 100.0; step35(a, 6.0); check("laba-laba agresif di malam hari", a.p.hp < 100.0) }
    // peledak lumut
    run { val a = arena(30L, true); val bl = Mob(MobKind.BLASTER, a.p.x + 3, a.p.y); a.mobs.add(bl); val fx = Math.floor(a.p.x).toInt() + 1; val fy = Math.floor(a.p.y).toInt(); a.world.setObj(fx, fy, O.FLOWER); a.world.setObj(fx, fy + 1, O.TORCH); a.torches.add(a.world.tileKey(fx, fy + 1)); a.p.hp = 100.0
        var boom = false; var t = 0.0; while (t < 8) { a.update(.05, 0.0, 0.0, false); if (a.events.contains("boom")) boom = true; a.events.clear(); t += .05 }
        check("peledak lumut meledak dan melukai pemain", boom && a.p.hp < 100.0, "hp=%.0f".format(a.p.hp)); check("ledakan merusak bunga & obor di sekitarnya", a.world.objAt(fx, fy) == O.NONE && a.world.objAt(fx, fy + 1) == O.NONE) }
    run { val a = arena(31L, true); val bl = Mob(MobKind.BLASTER, a.p.x + 2, a.p.y); a.mobs.add(bl); a.p.hp = 100.0; var t = 0.0; while (t < 1.0) { a.update(.05, 0.0, 0.0, false); t += .05 }
        t = 0.0; while (t < 4.0) { a.update(.05, -1.0, 0.0, false); t += .05 }; check("kabur dari peledak lumut membatalkan sumbunya", a.p.hp == 100.0 && a.mobs.contains(bl)) }
    run { val a = arena(32L, true); a.p.x = 0.5; a.p.y = 3.5; val bl = Mob(MobKind.BLASTER, 0.5, 5.0); a.mobs.add(bl); bl.st = "fuse"; bl.w = .1; a.p.hp = 100.0; step35(a, 1.0); check("ledakan tidak melukai pemain di zona aman", a.p.hp == 100.0) }

    println("== I. Spawner untuk mob baru ==")
    run { val a = arena(40L, true); val kinds = HashSet<MobKind>(); for (i in 0 until 4000) { a.p.hp = 9999.0; a.timeMin = 23 * 60.0; a.update(.05, 0.0, 0.0, false); a.mobs.forEach { kinds.add(it.kind) }; if (a.mobs.size > 6) a.mobs.clear() }
        check("malam: zombi/kerangka/peledak muncul di padang", kinds.contains(MobKind.ZOMBIE) && (kinds.contains(MobKind.SKELETON) || kinds.contains(MobKind.BLASTER)), kinds.toString()) }
    run { val a = arena(41L, false); val kinds = HashSet<MobKind>(); for (i in 0 until 4000) { a.p.hp = 9999.0; a.timeMin = 11 * 60.0; a.update(.05, 0.0, 0.0, false); a.mobs.forEach { kinds.add(it.kind) }; if (a.mobs.size > 6) a.mobs.clear() }
        check("siang: hewan ternak muncul (sapi/babi/domba/ayam)", kinds.count { Defs.mob.getValue(it).passive } >= 2, kinds.toString()); check("siang: tidak ada zombi", !kinds.contains(MobKind.ZOMBIE)) }
    run { val a = arena(42L, true); val tc = Math.floor(a.p.x).toInt(); val ty = Math.floor(a.p.y).toInt(); var n = 0
        for (dx in -34..34 step 6) for (dy in -34..34 step 6) { val k = a.world.tileKey(tc + dx, ty + dy); a.world.setObj(tc + dx, ty + dy, O.TORCH); a.torches.add(k) }
        for (i in 0 until 4000) { a.p.hp = 9999.0; a.timeMin = 23 * 60.0; a.update(.05, 0.0, 0.0, false); n += a.mobs.count { !it.def.passive }; a.mobs.removeAll { true } }
        check("obor menahan spawn mob musuh", n == 0, "musuh=" + n) }
    run { val a = arena(43L, false); for (i in 0 until 1500) { a.p.hp = 9999.0; a.update(.05, 0.0, 0.0, false) }; val victims = a.mobs.toList(); for (m in victims) a.hitMob(m, 9999, a.p.x, a.p.y, false)
        val spots = victims.map { Pair(it.x, it.y) }; val t0 = a.clock; var early = 0; var near = 0
        for (i in 0 until 4000) { val bf = a.mobs.size; a.p.hp = 9999.0; a.update(.05, 0.0, 0.0, false); if (a.mobs.size > bf) { val nm = a.mobs.last(); val el = a.clock - t0; if (el < 25) early++; if (el < 180 && spots.any { hypot(it.first - nm.x, it.second - nm.y) < 30 }) near++ } }
        check("aturan respawn tetap berlaku untuk semua jenis mob (tidak ada <25 dtk / dekat titik mati)", victims.isNotEmpty() && early == 0 && near == 0, "korban=" + victims.size + " cepat=" + early + " dekat=" + near) }

    println("== J. Simpan & muat fitur baru ==")
    val sv = Game(99L); sv.p.food = 61.5; sv.p.spawnX = 12.5; sv.p.spawnY = 8.5; sv.add("iron", 3); sv.add("torch", 2)
    val sp9 = findTile(sv, Pair(60, 60), G.GRASS, 30.0)!!; sv.p.x = sp9.first; sv.p.y = sp9.second; clearArea(sv, sv.p.x, sv.p.y, 5); sv.p.dir = 2
    sv.add("seed", 1); sv.p.sel = sv.hotbar().indexOf("seed"); sv.act(); sv.p.cd = 0.0; sv.p.sel = sv.hotbar().indexOf("torch"); sv.p.dir = 0; sv.act()
    step35(sv, 80.0); val l2 = SaveCodec.decode(SaveCodec.encode(sv))!!
    check("lapar & titik kembali tersimpan", Math.abs(l2.p.food - sv.p.food) < .01 && l2.p.spawnX == 12.5 && l2.p.spawnY == 8.5)
    check("tanaman tersimpan beserta usianya", l2.crops.size == 1 && l2.cropStage(l2.crops.keys.first()) == sv.cropStage(sv.crops.keys.first()))
    check("obor tersimpan", l2.torches.size == sv.torches.size && sv.torches.size == 1)
    check("inventaris baru tersimpan", l2.p.count("iron") == 3)
    val old = "v=1\nseed=5\np=1.0;2.0;0;50.0;2;10;33;Lama\ntime=600.0;2\ninv=wood:2\nexplored=\nwp=\nmods=\n"
    val lo = SaveCodec.decode(old); check("data simpan v3.4 (format lama) tetap bisa dimuat", lo != null && lo.p.food == 100.0 && lo.p.coins == 33 && lo.p.name == "Lama")
    println(if (fails == 0) "\nSEMUA UJI LULUS" else "\n$fails UJI GAGAL")
    System.exit(if (fails == 0) 0 else 1)
}
