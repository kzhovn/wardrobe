package com.kzhovn.wardrobe.model

import com.kzhovn.wardrobe.data.Colour
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Adding an item (docs/requirements.md, Adding an item): reading a typed name, suggesting one, and what the
// photo pipeline works out from the pixels (colours, tilt).

/** Words that name a type, beyond the types' own labels. Longest match wins, so "t-shirt" isn't "shirt". */
private val TYPE_WORDS = mapOf(
    "shirts" to "shirt shirts tee tees t-shirt t-shirts tshirt top tops blouse blouses tank camisole polo turtleneck bikini",
    "sweaters" to "sweater sweaters jumper pullover hoodie sweatshirt fleece",
    "cardigans" to "cardigan cardigans cardi",
    "jackets" to "jacket jackets blazer vest gilet windbreaker",
    "coats" to "coat coats parka trench raincoat overcoat",
    "pants" to "pants jeans trousers leggings joggers chinos slacks overalls",
    "skirts" to "skirt skirts petticoat",
    "shorts" to "shorts",
    "dresses" to "dress dresses jumpsuit romper tunic swimsuit",
    "shoes" to "shoes shoe sneakers trainers boots boot sandals heels flats loafers clogs slippers",
    "socks_tights" to "socks sock tights stockings",
    "necklaces" to "necklace necklaces pendant chain choker",
    "rings" to "ring rings",
    "bracelets" to "bracelet bracelets bangle bangles cuff watch",
    "jewellery_other" to "earrings earring brooch pin studs",
    "scarves" to "scarf scarves shawl bandana",
    "hair" to "scrunchie headband barrette clip",
    "hats" to "hat hats beanie cap beret",
    "bags" to "bag bags purse tote backpack handbag clutch",
    "belts" to "belt belts",
    "gloves" to "gloves glove mittens",
).flatMap { (type, words) -> words.split(' ').map { it to type } }.toMap()

class ParsedName(val brand: String?, val type: String?, val colour: String? = null)

/** Words naming a colour group, beyond the groups' own names. */
private val COLOUR_WORDS = mapOf("gray" to "Grey", "navy" to "Blue", "teal" to "Blue", "tan" to "Brown", "beige" to "Cream",
    "ivory" to "Cream", "maroon" to "Red", "burgundy" to "Red", "olive" to "Green", "khaki" to "Brown", "lavender" to "Purple",
    "multicolour" to MULTI, "multicolor" to MULTI) + COLOUR_GROUPS.associateBy { it.lowercase() }

/** "madewell jeans" → brand Madewell (as spelled on your other items), type pants; "orange jacket" → colour Orange. */
fun parseName(text: String, brands: Collection<String>): ParsedName {
    val lower = text.lowercase()
    val words = lower.split(Regex("[^a-z0-9-]+")).filter { it.isNotEmpty() }
    val type = words.firstNotNullOfOrNull { TYPE_WORDS[it] }
    val brand = brands.filter { it.isNotBlank() && Regex("\\b${Regex.escape(it.lowercase())}\\b").containsMatchIn(lower) }
        .maxByOrNull { it.length }
    return ParsedName(brand, type, words.firstNotNullOfOrNull { COLOUR_WORDS[it] })
}

/** "Blue shoes", from the main colour and the type; only what's known. */
fun suggestName(type: String?, colour: Colour?): String {
    val noun = when (type) {
        null -> "item"; "shirts" -> "top"; "pants" -> "pants"; "shorts" -> "shorts"; "shoes" -> "shoes"
        "socks_tights" -> "socks"; "gloves" -> "gloves"; "dresses" -> "dress"; "jewellery_other" -> "earrings"
        "hair" -> "hair clip"
        else -> Types[type]?.label?.lowercase()?.removeSuffix("s") ?: "item"
    }
    val c = colour?.let { it.shade ?: it.group }
    return listOfNotNull(c, noun).joinToString(" ").replaceFirstChar(Char::uppercase)
}

/** The colour group for a hex colour found in a photo. Same rules as tools/openwardrobe_to_bundle.py. */
fun hueGroup(rgb: Int): String {
    val r = (rgb shr 16 and 255) / 255f; val g = (rgb shr 8 and 255) / 255f; val b = (rgb and 255) / 255f
    val v = max(r, max(g, b)); val mn = min(r, min(g, b))
    val s = if (v == 0f) 0f else (v - mn) / v
    val h = when {
        v == mn -> 0f
        v == r -> (60 * ((g - b) / (v - mn)) + 360) % 360
        v == g -> 60 * ((b - r) / (v - mn)) + 120
        else -> 60 * ((r - g) / (v - mn)) + 240
    }
    return when {
        v < 0.2f -> "Black"
        s < 0.15f -> when { v > 0.92f -> "White"; v > 0.75f && r > b + 0.03f -> "Cream"; v < 0.3f -> "Black"; else -> "Grey" }
        h in 20f..50f && s < 0.35f && v > 0.75f -> "Cream"
        h in 10f..50f && v < 0.6f -> "Brown"
        h < 12 || h >= 345 -> "Red"
        h < 40 -> "Orange"
        h < 65 -> if (v > 0.55f) "Yellow" else "Green"
        h < 180 -> "Green"
        h < 255 -> "Blue"
        h < 290 -> "Purple"
        else -> "Pink"
    }
}

/**
 * The garment's main colours: k-means over its pixels (RGB ints), biggest cluster first, keeping clusters
 * with at least [minShare] of the pixels and one per colour group.
 */
fun dominantColours(pixels: IntArray, k: Int = 4, minShare: Float = 0.15f): List<Colour> {
    if (pixels.isEmpty()) return emptyList()
    val step = max(1, pixels.size / 4000)
    val sample = pixels.filterIndexed { i, _ -> i % step == 0 }
    fun ch(p: Int, c: Int) = (p shr (16 - 8 * c) and 255).toFloat()
    // Start from evenly spaced samples sorted by brightness, so the result doesn't depend on chance.
    val sorted = sample.sortedBy { ch(it, 0) + ch(it, 1) + ch(it, 2) }
    val centres = Array(min(k, sorted.size)) { i -> FloatArray(3) { c -> ch(sorted[(i * 2 + 1) * sorted.size / (2 * k)], c) } }
    val assign = IntArray(sample.size)
    repeat(12) {
        for ((i, p) in sample.withIndex()) assign[i] = centres.indices.minBy { j -> (0..2).sumOf { c -> (ch(p, c) - centres[j][c]).let { (it * it).toDouble() } } }
        for (j in centres.indices) {
            val mine = sample.filterIndexed { i, _ -> assign[i] == j }
            if (mine.isNotEmpty()) for (c in 0..2) centres[j][c] = mine.map { ch(it, c) }.average().toFloat()
        }
    }
    val counts = centres.indices.map { j -> assign.count { it == j } }
    return centres.indices.sortedByDescending { counts[it] }.filter { counts[it] >= minShare * sample.size }
        .map { j -> centres[j].let { (it[0].roundToInt() shl 16) or (it[1].roundToInt() shl 8) or it[2].roundToInt() } }
        .map { Colour(hueGroup(it), null, "%06x".format(it)) }
        .distinctBy { it.group }
}

/**
 * How far to turn a garment (degrees, clockwise positive) so it sits square: the mask's main axis, taken to the
 * nearest upright or level, if it's off by no more than [limit]. Rotate-only straightening.
 */
fun tilt(mask: FloatArray, width: Int, height: Int, limit: Double = 15.0): Double {
    var n = 0.0; var sx = 0.0; var sy = 0.0
    for (y in 0 until height) for (x in 0 until width) if (mask[y * width + x] > 0.5f) { n++; sx += x; sy += y }
    if (n < 50) return 0.0
    val cx = sx / n; val cy = sy / n
    var xx = 0.0; var yy = 0.0; var xy = 0.0
    for (y in 0 until height) for (x in 0 until width) if (mask[y * width + x] > 0.5f) {
        val dx = x - cx; val dy = y - cy; xx += dx * dx; yy += dy * dy; xy += dx * dy
    }
    // A near-round shape has no main axis to trust.
    if (abs(xx - yy) < 0.1 * (xx + yy) && abs(xy) < 0.1 * (xx + yy)) return 0.0
    val axis = Math.toDegrees(0.5 * atan2(2 * xy, xx - yy))   // from horizontal, y down
    val off = ((axis % 90) + 135) % 90 - 45                   // to the nearest multiple of 90
    return if (abs(off) <= limit) -off else 0.0
}
