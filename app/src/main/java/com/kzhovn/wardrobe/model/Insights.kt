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

/** The items that can stand in for [item]: the ones you've put in its "like this" group. */
fun likeThis(item: Item, all: List<Item>): List<Item> =
    if (item.swap == null) emptyList() else all.filter { it.id != item.id && !it.retired && it.swap == item.swap }

/** Only items that can go in the same slot can stand in for each other. */
fun canSwap(a: Item, b: Item): Boolean = a.id != b.id &&
    (Types[a.type]?.slots.orEmpty() intersect Types[b.type]?.slots.orEmpty().toSet()).isNotEmpty()

/** Adds [other] (and anything already like it) to [item]'s group; returns the items that changed. */
fun joinLikeThis(item: Item, other: Item, all: List<Item>, newId: () -> String): List<Item> {
    val id = item.swap ?: other.swap ?: newId()
    val members = listOf(item, other) + all.filter { other.swap != null && it.swap == other.swap }
    return members.distinctBy { it.id }.filter { it.swap != id }.map { it.copy(swap = id) }
}

/** Takes [other] out of its group; a group left with one item goes. Returns the items that changed. */
fun leaveLikeThis(other: Item, all: List<Item>): List<Item> {
    val rest = all.filter { it.id != other.id && other.swap != null && it.swap == other.swap }
    return listOf(other.copy(swap = null)) + if (rest.size == 1) listOf(rest.single().copy(swap = null)) else emptyList()
}
