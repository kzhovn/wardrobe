package com.kzhovn.wardrobe.model

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.OutfitItem

// Putting items into an outfit's slots (docs/requirements.md, Types and slots). Nothing is ever blocked: a second
// item in a one-item slot is allowed, it just shows two.

/** Inner first, for slots where the order means something; elsewhere items keep the order they were added in. */
private fun stackRank(slot: Slot, type: String): Int? = when (slot) {
    Slot.TORSO_MID -> mapOf("shirts" to 0, "sweaters" to 1, "cardigans" to 2, "scarves" to 3, "jackets" to 4)[type]
    Slot.LEGS -> if (type == "socks_tights") 0 else 1   // tights under the skirt
    else -> null
}

fun Outfit.inSlot(slot: Slot): List<OutfitItem> = items.filter { it.slot == slot.name }.sortedBy { it.order }

/** A one-item slot that already holds something. */
fun Outfit.isFull(slot: Slot) = !slot.stacks && inSlot(slot).isNotEmpty()

/** A dress fills torso base and covers legs, so "legs" counts as taken for picking purposes. */
fun Outfit.coversLegs(byId: Map<String, Item>) = items.any { o -> Types[byId[o.itemId]?.type ?: ""]?.wholeBody == true }

/** Where an item goes when added without a slot: its first allowed slot that's open, else its first. */
fun Outfit.slotFor(item: Item): Slot {
    val slots = Types[item.type]?.slots ?: return Slot.TORSO_BASE
    return slots.firstOrNull { !isFull(it) } ?: slots.first()
}

fun Outfit.hasOpenSlot(item: Item) = Types[item.type]?.slots?.any { !isFull(it) } ?: false

fun Outfit.add(item: Item, slot: Slot = slotFor(item)): Outfit {
    if (items.any { it.itemId == item.id }) return this
    val order = stackRank(slot, item.type) ?: ((inSlot(slot).maxOfOrNull { it.order } ?: -1) + 1)
    return copy(items = items + OutfitItem(item.id, slot.name, order))
}

/** Swaps [oldId] for [item] in the same place (its slot, if the new item can go there). */
fun Outfit.replace(oldId: String, item: Item): Outfit {
    val old = items.firstOrNull { it.itemId == oldId } ?: return add(item)
    val slot = Slot.valueOf(old.slot).takeIf { it in (Types[item.type]?.slots ?: emptyList()) } ?: slotFor(item)
    return remove(oldId).add(item, slot)
}

fun Outfit.remove(itemId: String) = copy(items = items.filterNot { it.itemId == itemId })

/** Drag to another slot: any slot is allowed, the item just goes to the end (or its place in a stack). */
fun Outfit.move(itemId: String, slot: Slot, byId: Map<String, Item>): Outfit {
    val item = byId[itemId] ?: return this
    return remove(itemId).add(item, slot)
}
