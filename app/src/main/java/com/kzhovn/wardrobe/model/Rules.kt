package com.kzhovn.wardrobe.model

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.NOT_APPLICABLE
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear

/** The fields an item needs to count as complete (never required to save), then the optional ones fill-in asks about. */
enum class Missing { COLOUR, LENGTH, PHOTO, BRAND, MATERIAL }

fun Item.missing(): List<Missing> = buildList {
    if (colours.isEmpty()) add(Missing.COLOUR)
    if (effectiveLength == null && Types[type]?.lengths?.isNotEmpty() == true) add(Missing.LENGTH)
    if (photos.isEmpty() || photos.first().removeBackground) add(Missing.PHOTO)
}

/** Optional fields still empty: fill-in asks for these once nothing is missing anywhere. */
fun Item.optionalMissing(): List<Missing> = buildList {
    if (brand == null) add(Missing.BRAND)
    if (materials.isEmpty()) add(Missing.MATERIAL)
}

val Item.retired get() = retiredOn != null

/** Its length, or its type's default (shirts: hip, pants: ankle). */
val Item.effectiveLength get() = length ?: Types[type]?.defaultLength

/** "Details: none": deliberately no embellishments. */
const val NONE = "None"

/** Material "N/A": deliberately none known. */
val Item.materialNa get() = materials.singleOrNull()?.name == NOT_APPLICABLE

/** Each item's wear dates (newest first), from the outfits it was in. */
fun wearDates(outfits: List<Outfit>, wears: List<Wear>): Map<String, List<String>> {
    val itemsOf = outfits.associate { o -> o.id to o.items.map { it.itemId }.toSet() }
    val out = HashMap<String, MutableList<String>>()
    for (w in wears) itemsOf[w.outfitId]?.forEach { out.getOrPut(it) { mutableListOf() } += w.date }
    return out.mapValues { (_, v) -> v.sortedDescending() }
}

/**
 * The search box: words must each match something on the item (name, brand, type, colours, materials, tags…);
 * `key:value` filters a field; `retired`, `todo` and `incomplete` are flags. Retired items only show with `retired`.
 */
class Search(text: String) {
    private val words = mutableListOf<String>()
    private val filters = mutableListOf<Pair<String, String>>()
    private val flags = mutableSetOf<String>()

    init {
        for (token in text.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val key = token.substringBefore(':', "")
            when {
                key in FILTER_KEYS && token.length > key.length + 1 -> filters += key to token.substringAfter(':')
                token in FLAGS -> flags += token
                else -> words += token
            }
        }
    }

    fun matches(item: Item): Boolean {
        if (item.retired != ("retired" in flags)) return false
        if ("todo" in flags && !item.todo) return false
        if ("incomplete" in flags && item.missing().isEmpty()) return false
        if (filters.any { (k, v) -> fieldValues(item, k).none { it.lowercase().contains(v) } }) return false
        val all = FILTER_KEYS.flatMap { fieldValues(item, it) } + item.name + item.notes + item.size.orEmpty()
        val haystack = all.map { it.lowercase() }
        return words.all { w -> haystack.any { it.contains(w) } }
    }

    private fun fieldValues(item: Item, key: String): List<String> = when (key) {
        "brand" -> listOfNotNull(item.brand)
        "group" -> item.groups
        "tag" -> item.tags
        "colour", "color" -> item.colours.flatMap { listOfNotNull(it.group, it.shade) }
        "material" -> item.materials.map { it.name }
        "type" -> Types[item.type]?.let { listOf(it.label, it.section.label) } ?: listOf(item.type)
        "where" -> listOfNotNull(item.where, item.whereDetail)
        "pockets" -> listOfNotNull(item.pockets)
        "weather" -> listOfNotNull(item.weather)
        "pattern" -> listOfNotNull(item.pattern)
        "length" -> listOfNotNull(item.length)
        "detail" -> item.details.values.flatten()
        else -> emptyList()
    }

    companion object {
        private val FILTER_KEYS = listOf("brand", "group", "tag", "colour", "color", "material", "type", "where",
            "pockets", "weather", "pattern", "length", "detail")
        private val FLAGS = setOf("retired", "todo", "incomplete")
    }
}

private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

/**
 * "When" as typed: "2024-09-24", "24 Sep 2024", "Sep 2024", "2024-09", "2024", or a range of years "2014–2018".
 * Returns (from, to) as partial ISO dates, or null if it can't read it.
 */
fun parseWhen(text: String): Pair<String, String?>? {
    val t = text.trim().lowercase()
    Regex("""^(\d{4})\s*(?:–|-|to)\s*(\d{4})$""").find(t)?.let { return it.groupValues[1] to it.groupValues[2] }
    Regex("""^\d{4}(-\d{2}(-\d{2})?)?$""").find(t)?.let { return it.value to null }
    val parts = t.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
    val year = parts.lastOrNull()?.takeIf { it.matches(Regex("\\d{4}")) } ?: return null
    val month = parts.firstNotNullOfOrNull { p -> MONTHS.indexOfFirst { p.startsWith(it) }.takeIf { it >= 0 } } ?: return null
    val day = parts.firstOrNull { it.matches(Regex("\\d{1,2}")) }?.toInt()
    val ym = "$year-%02d".format(month + 1)
    return (if (day != null) "$ym-%02d".format(day) else ym) to null
}

/** The other way round: "24 Sep 2024", "Sep 2024", "2024", "2014–2018". */
fun formatWhen(from: String?, to: String?): String? {
    from ?: return null
    if (to != null) return "$from–$to"
    val p = from.split('-')
    val month = p.getOrNull(1)?.toIntOrNull()?.let { MONTHS[it - 1].replaceFirstChar(Char::uppercase) }
    return listOfNotNull(p.getOrNull(2)?.toIntOrNull()?.toString(), month, p[0]).joinToString(" ")
}
