package com.kairos.app.ui.workout

import androidx.compose.ui.graphics.Color

/**
 * Plate/bar config for the Weight calculator, ported from the web
 * (src/lib/workouts/plates.ts). Diameter/thickness in mm (approx real plates) so
 * the barbell drawing scales realistically. Colors per lb.
 */
data class Plate(
    val id: String,
    val weight: Double,
    val color: Color,
    val darkLabel: Boolean,
    val diameterMm: Int,
    val thicknessMm: Int,
)

data class BarOption(val weight: Double, val label: String, val type: String) // "straight" | "ez"

private val BLACK = Color(0xFF1F1F22)
private val GREEN = Color(0xFF2F9E44)
private val YELLOW = Color(0xFFF2C037)
private val BLUE = Color(0xFF1C7ED6)
private val RED = Color(0xFFE03131)
private val GREY = Color(0xFF6B7280)

val BUMPERS = listOf(
    Plate("b55", 55.0, RED, false, 450, 95),
    Plate("b45", 45.0, BLUE, false, 450, 78),
    Plate("b35", 35.0, YELLOW, true, 450, 62),
    Plate("b25", 25.0, GREEN, false, 450, 48),
    Plate(id = "b15", weight = 15.0, color = YELLOW, darkLabel = true, diameterMm = 450, thicknessMm = 34),
    Plate("b10", 10.0, BLACK, false, 450, 26),
)
val STEEL = listOf(
    // Iron plates (0.636): thinner than bumpers, the 35 and 25 smaller across.
    Plate(id = "i45", weight = 45.0, color = GREY, darkLabel = false, diameterMm = 450, thicknessMm = 38),
    Plate(id = "i35", weight = 35.0, color = GREY, darkLabel = false, diameterMm = 400, thicknessMm = 34),
    Plate(id = "i25", weight = 25.0, color = GREY, darkLabel = false, diameterMm = 330, thicknessMm = 30),
    Plate("s10", 10.0, GREY, false, 232, 25),
    Plate("s5", 5.0, GREY, false, 205, 20),
    Plate("s2_5", 2.5, GREY, false, 160, 16),
    Plate(id = "s1_25", weight = 1.25, color = GREY, darkLabel = false, diameterMm = 140, thicknessMm = 12),
)
val FRACTIONS = listOf(
    Plate("f1", 1.0, RED, false, 135, 13),
    Plate("f075", 0.75, BLUE, false, 125, 12),
    Plate("f05", 0.5, YELLOW, true, 115, 11),
    Plate("f025", 0.25, GREEN, false, 105, 10),
)
val ALL_PLATES = BUMPERS + STEEL + FRACTIONS
val PLATE_BY_ID = ALL_PLATES.associateBy { it.id }

val BARS = listOf(
    BarOption(45.0, "45", "straight"),
    BarOption(15.0, "15", "straight"),
    BarOption(19.0, "EZ", "ez"),
)

fun fmtWeight(lb: Double): String =
    if (lb == lb.toLong().toDouble()) lb.toLong().toString()
    else (Math.round(lb * 100) / 100.0).toString()

/**
 * The plates that make [total] on a bar of [barWeight], one id per pair,
 * heaviest first (the web's platesFor). Whatever can't be made is left off.
 */
fun platesFor(total: Double, barWeight: Double): List<String> {
    var perSide = (total - barWeight) / 2
    if (perSide <= 0) return emptyList()
    val order = listOf("b45", "b35", "b25", "b10", "s5", "s2_5", "f1", "f075", "f05", "f025")
    val out = mutableListOf<String>()
    for (id in order) {
        val w = PLATE_BY_ID[id]?.weight ?: continue
        while (perSide >= w - 1e-9) {
            out.add(id)
            perSide -= w
        }
    }
    return out
}


/*
 * The household's plates (0.636, server 0.867; the web's plates.ts), counted
 * in pairs. Fractional plates are for a max test only, never everyday loading.
 * With none entered, any plate goes (as before).
 */
data class OwnedPlate(val id: String, val pairs: Int)

/** The drawing for a plate on hand. */
fun plateIdFor(kind: String, weight: Double): String? {
    val w = fmtWeight(weight).replace(".", "_")
    return when {
        kind == "bumper" -> "b$w".takeIf { PLATE_BY_ID.containsKey(it) }
        kind == "fractional" -> FRACTIONS.firstOrNull { it.weight == weight }?.id
        weight >= 25 -> "i$w".takeIf { PLATE_BY_ID.containsKey(it) }
        else -> "s$w".takeIf { PLATE_BY_ID.containsKey(it) }
    }
}

/** Plates on hand as drawings with pairs, heaviest first; fractional only when asked. */
fun ownedPlates(stock: List<com.kairos.app.data.remote.dto.PlateStockDto>?, fractions: Boolean = false): List<OwnedPlate>? {
    if (stock.isNullOrEmpty()) return null
    val out = linkedMapOf<String, Int>()
    for (s in stock) {
        if (s.pairs <= 0 || (s.kind == "fractional" && !fractions)) continue
        val id = plateIdFor(kind = s.kind, weight = s.weight) ?: continue
        out[id] = (out[id] ?: 0) + s.pairs
    }
    return out.map { (id, n) -> OwnedPlate(id = id, pairs = n) }
        .sortedByDescending { PLATE_BY_ID[it.id]?.weight ?: 0.0 }
}

/**
 * The plates for [total] from what's owned (one id per pair, heaviest first):
 * the closest load at or under it, heaviest plates first (the web's platesFromOwned).
 */
fun platesFromOwned(total: Double, barWeight: Double, owned: List<OwnedPlate>): List<String> {
    // 0.643.2 (server 0.876.6): loaded as people load a bar, the heaviest
    // plates that still make the weight, then the rest: 60 a side is
    // 45 + 10 + 5, not 35 + 25 (fewer plates, but the 45 just put on would
    // come off again).
    val target = kotlin.math.floor((total - barWeight) / 2 * 4 + 1e-6).toInt()
    if (target <= 0) return emptyList()
    data class Group(val id: String, val u: Int, val n: Int)
    val groups = owned
        .map { o -> Group(id = o.id, u = Math.round((PLATE_BY_ID[o.id]?.weight ?: 0.0) * 4).toInt(), n = o.pairs) }
        .filter { it.u > 0 && it.n > 0 }
        .sortedWith(compareByDescending<Group> { it.u }.thenByDescending { PLATE_BY_ID[it.id]?.diameterMm ?: 0 })
    // reach[g][u]: u quarter pounds can be made from groups g onward.
    val reach = Array(groups.size + 1) { BooleanArray(target + 1) }
    reach[groups.size][0] = true
    for (g in groups.indices.reversed()) {
        val w = groups[g].u
        for (u in 0..target) {
            var c = 0
            while (c <= groups[g].n && c * w <= u) {
                if (reach[g + 1][u - c * w]) {
                    reach[g][u] = true
                    break
                }
                c++
            }
        }
    }
    var rem = target
    while (rem > 0 && !reach[0][rem]) rem--
    val out = mutableListOf<String>()
    groups.forEachIndexed { g, gr ->
        var c = minOf(gr.n, rem / gr.u)
        while (c >= 0) {
            if (reach[g + 1][rem - c * gr.u]) {
                repeat(c) { out.add(gr.id) }
                rem -= c * gr.u
                break
            }
            c--
        }
    }
    return out
}

/** The plates for [total]: from what's owned when entered, else any. */
fun platesForStock(total: Double, barWeight: Double, owned: List<OwnedPlate>?): List<String> =
    if (owned != null) platesFromOwned(total = total, barWeight = barWeight, owned = owned) else platesFor(total = total, barWeight = barWeight)
