package com.kzhovn.wardrobe.model

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear

/**
 * What [itemId] is worn with, by lift: how much more often two things are worn together than chance says, so
 * everyday shoes don't top every list. Pairs seen together only once are left out as noise. (id, times together).
 */
fun wornWith(itemId: String, outfits: List<Outfit>, wears: List<Wear>): List<Pair<String, Int>> {
    val itemsOf = outfits.associate { o -> o.id to o.items.map { it.itemId }.toSet() }
    val days = wears.mapNotNull { itemsOf[it.outfitId] }
    val mine = days.filter { itemId in it }
    if (mine.isEmpty()) return emptyList()
    val worn = days.flatten().groupingBy { it }.eachCount()
    val together = mine.flatten().filter { it != itemId }.groupingBy { it }.eachCount().filterValues { it >= 2 }
    return together.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { (id, n) -> n.toDouble() / worn.getValue(id) }
        .thenByDescending { it.value }).map { it.key to it.value }
}

/** The price spread over the times worn, once it's been worn. */
fun costPerWear(price: Double?, timesWorn: Int): Double? = if (price == null || timesWorn == 0) null else price / timesWorn

/** Interchangeable with [item]: the same type in the same main colour group ("any of my 4 blue jeans"). */
fun likeThis(item: Item, all: List<Item>): List<Item> = all.filter {
    it.id != item.id && !it.retired && it.type == item.type && it.colours.firstOrNull()?.group == item.colours.firstOrNull()?.group
}
