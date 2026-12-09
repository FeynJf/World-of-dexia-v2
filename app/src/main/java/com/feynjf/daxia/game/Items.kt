package com.feynjf.daxia.game

enum class IType { RES, TOOL, WEAPON, FOOD, PLACE, ARMOR }

/** rarity: 0 biasa, 1 langka, 2 epik (dipakai untuk warna bingkai slot). */
class Item(val id: String, val name: String, val type: IType, val tier: Int = 0, val cat: String = "", val food: Int = 0, val place: Int = 0, val rarity: Int = 0, val desc: String = "")

/** station: 0 = tanpa, 1 = Meja Kerja di dekat, 2 = Tungku di dekat (memakai 1 batu bara). */
class Recipe(val out: String, val qty: Int, val inputs: Map<String, Int>, val station: Int = 0)

object Items {
    val all = LinkedHashMap<String, Item>()
    private fun add(i: Item) { all[i.id] = i }
    fun name(id: String) = all[id]?.name ?: id
    val tierName = arrayOf("Tangan", "Kayu", "Batu", "Besi", "Berlian")

    init {
        // bahan
        add(Item("wood", "Kayu", IType.RES, desc = "Dari pohon. Dasar semua kerajinan."))
        add(Item("stone", "Batu", IType.RES, desc = "Dari bebatuan. Butuh beliung."))
        add(Item("coal", "Batu Bara", IType.RES, desc = "Bahan bakar tungku dan obor."))
        add(Item("iron_ore", "Bijih Besi", IType.RES, rarity = 1, desc = "Lebur di tungku jadi besi."))
        add(Item("gold_ore", "Bijih Emas", IType.RES, rarity = 1, desc = "Lebur di tungku jadi emas."))
        add(Item("iron", "Besi Batangan", IType.RES, rarity = 1, desc = "Untuk alat dan baju zirah besi."))
        add(Item("gold", "Emas Batangan", IType.RES, rarity = 2, desc = "Berharga. Bisa dijual."))
        add(Item("diamond", "Berlian", IType.RES, rarity = 2, desc = "Sangat langka. Untuk pedang berlian."))
        add(Item("string", "Benang", IType.RES, desc = "Jatuh dari laba-laba."))
        add(Item("bone", "Tulang", IType.RES, desc = "Jatuh dari kerangka."))
        add(Item("feather", "Bulu Ayam", IType.RES))
        add(Item("wool", "Wol", IType.RES, desc = "Dari domba. Untuk tempat tidur."))
        add(Item("leather", "Kulit", IType.RES, desc = "Dari sapi. Untuk zirah kulit."))
        add(Item("gunpowder", "Bubuk Mesiu", IType.RES, rarity = 1, desc = "Dari Peledak Lumut."))
        add(Item("gel", "Lendir Slime", IType.RES))
        add(Item("tusk", "Taring Babi Hutan", IType.RES))
        add(Item("pelt", "Bulu Serigala", IType.RES))
        add(Item("core", "Inti Golem", IType.RES, rarity = 2))
        add(Item("wheat", "Gandum", IType.RES, desc = "Hasil panen. Jadi roti."))
        // makanan
        add(Item("berry", "Beri", IType.FOOD, food = 10, desc = "Camilan manis dari semak."))
        add(Item("raw_meat", "Daging Mentah", IType.FOOD, food = 12, desc = "Lebih baik dipanggang di tungku."))
        add(Item("steak", "Daging Panggang", IType.FOOD, food = 38, rarity = 1, desc = "Mengenyangkan."))
        add(Item("bread", "Roti", IType.FOOD, food = 30, rarity = 1, desc = "Dari 3 gandum."))
        // benda yang bisa dipasang
        add(Item("workbench", "Meja Kerja", IType.PLACE, place = O.WORKBENCH, desc = "Dekati untuk membuat alat."))
        add(Item("furnace", "Tungku", IType.PLACE, place = O.FURNACE, desc = "Melebur bijih, memanggang daging."))
        add(Item("torch", "Obor", IType.PLACE, place = O.TORCH, desc = "Menerangi malam dan menahan mob."))
        add(Item("bed", "Tempat Tidur", IType.PLACE, place = O.BED, rarity = 1, desc = "Tidur malam hari, simpan titik kembali."))
        add(Item("wall", "Dinding Kayu", IType.PLACE, place = O.WALL, desc = "Bangun rumahmu."))
        add(Item("seed", "Benih", IType.PLACE, place = O.CROP0, desc = "Tanam di rumput. Matang jadi gandum."))
        // alat (cat: pick, axe, sword)
        for ((t, n) in listOf(1 to "Kayu", 2 to "Batu", 3 to "Besi")) {
            add(Item(when (t) { 1 -> "pick_wood"; 2 -> "pick_stone"; else -> "pick_iron" }, "Beliung $n", IType.TOOL, t, "pick", rarity = if (t == 3) 1 else 0))
            add(Item(when (t) { 1 -> "axe_wood"; 2 -> "axe_stone"; else -> "axe_iron" }, "Kapak $n", IType.TOOL, t, "axe", rarity = if (t == 3) 1 else 0))
            add(Item(when (t) { 1 -> "sword_wood"; 2 -> "sword_stone"; else -> "sword_iron" }, "Pedang $n", IType.WEAPON, t, "sword", rarity = if (t == 3) 1 else 0))
        }
        add(Item("sword_diamond", "Pedang Berlian", IType.WEAPON, 4, "sword", rarity = 2))
        add(Item("armor_leather", "Zirah Kulit", IType.ARMOR, 1, "armor", desc = "Kurangi damage 15%."))
        add(Item("armor_iron", "Zirah Besi", IType.ARMOR, 2, "armor", rarity = 1, desc = "Kurangi damage 35%."))
    }

    val recipes: List<Recipe> = listOf(
        Recipe("workbench", 1, mapOf("wood" to 4)),
        Recipe("torch", 4, mapOf("wood" to 1, "coal" to 1)),
        Recipe("bread", 1, mapOf("wheat" to 3)),
        Recipe("wall", 4, mapOf("wood" to 4), 1),
        Recipe("pick_wood", 1, mapOf("wood" to 5), 1), Recipe("axe_wood", 1, mapOf("wood" to 5), 1), Recipe("sword_wood", 1, mapOf("wood" to 4), 1),
        Recipe("furnace", 1, mapOf("stone" to 8), 1),
        Recipe("pick_stone", 1, mapOf("stone" to 6, "wood" to 2), 1), Recipe("axe_stone", 1, mapOf("stone" to 6, "wood" to 2), 1), Recipe("sword_stone", 1, mapOf("stone" to 4, "wood" to 2), 1),
        Recipe("bed", 1, mapOf("wood" to 6, "wool" to 3), 1),
        Recipe("armor_leather", 1, mapOf("leather" to 8), 1),
        Recipe("pick_iron", 1, mapOf("iron" to 4, "wood" to 2), 1), Recipe("axe_iron", 1, mapOf("iron" to 4, "wood" to 2), 1), Recipe("sword_iron", 1, mapOf("iron" to 3, "wood" to 2), 1),
        Recipe("armor_iron", 1, mapOf("iron" to 10), 1),
        Recipe("sword_diamond", 1, mapOf("diamond" to 2, "wood" to 1), 1),
        Recipe("iron", 1, mapOf("iron_ore" to 1, "coal" to 1), 2),
        Recipe("gold", 1, mapOf("gold_ore" to 1, "coal" to 1), 2),
        Recipe("steak", 1, mapOf("raw_meat" to 1, "coal" to 1), 2),
    )
}
