package com.feynjf.daxia.game

/** Format simpan data berbasis teks (tanpa JSON agar bisa diuji di JVM biasa). Tahan terhadap data versi lama. */
object SaveCodec {
    private fun enc(s: String) = s.replace("%", "%25").replace(",", "%2C").replace(":", "%3A").replace(";", "%3B").replace("\n", "%0A")
    private fun dec(s: String) = s.replace("%0A", "\n").replace("%3B", ";").replace("%3A", ":").replace("%2C", ",").replace("%25", "%")

    fun encode(g: Game): String {
        val sb = StringBuilder()
        sb.append("v=1\nseed=").append(g.seed).append('\n')
        val p = g.p
        sb.append("p=").append(p.x).append(';').append(p.y).append(';').append(p.dir).append(';').append(p.hp).append(';')
            .append(p.lvl).append(';').append(p.xp).append(';').append(p.coins).append(';').append(enc(p.name)).append(';')
            .append(p.food).append(';').append(p.spawnX).append(';').append(p.spawnY).append('\n')
        sb.append("time=").append(g.timeMin).append(';').append(g.day).append('\n')
        sb.append("inv=").append(p.inv.entries.filter { it.value > 0 }.joinToString(",") { it.key + ":" + it.value }).append('\n')
        sb.append("explored=").append(g.explored.joinToString(",") { ((it shr 32).toInt()).toString() + ":" + (it.toInt()).toString() }).append('\n')
        sb.append("wp=").append(g.waypoints.joinToString(",") { it.x.toString() + ":" + it.y + ":" + enc(it.name) + ":" + it.color }).append('\n')
        sb.append("mods=").append(g.world.modsView().entries.joinToString(",") { ((it.key shr 32).toInt()).toString() + ":" + (it.key.toInt()) + ":" + it.value }).append('\n')
        sb.append("crops=").append(g.crops.entries.joinToString(",") { ((it.key shr 32).toInt()).toString() + ":" + (it.key.toInt()) + ":" + (g.clock - it.value) }).append('\n')
        return sb.toString()
    }

    fun decode(s: String): Game? = try {
        val m = HashMap<String, String>()
        for (line in s.split('\n')) { val i = line.indexOf('='); if (i > 0) m[line.substring(0, i)] = line.substring(i + 1) }
        if (m["v"] != "1") null else {
            val g = Game(m.getValue("seed").toLong())
            val a = m.getValue("p").split(';'); val p = g.p
            p.x = a[0].toDouble(); p.y = a[1].toDouble(); p.dir = a[2].toInt(); p.hp = a[3].toDouble()
            p.lvl = a[4].toInt(); p.xp = a[5].toInt(); p.coins = a[6].toInt(); p.name = dec(a[7])
            if (a.size > 8) p.food = a[8].toDouble()
            if (a.size > 10) { p.spawnX = a[9].toDouble(); p.spawnY = a[10].toDouble() }
            val t = m.getValue("time").split(';'); g.timeMin = t[0].toDouble(); g.day = t[1].toInt()
            m["inv"]?.takeIf { it.isNotEmpty() }?.split(',')?.forEach { val kv = it.split(':'); p.inv[kv[0]] = kv[1].toInt() }
            m["explored"]?.takeIf { it.isNotEmpty() }?.split(',')?.forEach { val kv = it.split(':'); g.explored.add(g.cellKey(kv[0].toInt(), kv[1].toInt())) }
            m["wp"]?.takeIf { it.isNotEmpty() }?.split(',')?.forEach { val kv = it.split(':'); g.waypoints.add(Waypoint(kv[0].toDouble(), kv[1].toDouble(), dec(kv[2]), kv[3].toInt())) }
            m["mods"]?.takeIf { it.isNotEmpty() }?.split(',')?.forEach {
                val kv = it.split(':'); val key = g.world.tileKey(kv[0].toInt(), kv[1].toInt()); val id = kv[2].toInt()
                g.world.putMod(key, id); if (id == O.TORCH) g.torches.add(key)
            }
            m["crops"]?.takeIf { it.isNotEmpty() }?.split(',')?.forEach { val kv = it.split(':'); g.crops[g.world.tileKey(kv[0].toInt(), kv[1].toInt())] = g.clock - kv[2].toDouble() }
            g.reveal(true)
            g
        }
    } catch (e: Exception) { null }
}
