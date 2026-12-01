package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.OutfitItem
import com.kzhovn.wardrobe.data.Wear
import com.kzhovn.wardrobe.model.costPerWear
import com.kzhovn.wardrobe.model.canSwap
import com.kzhovn.wardrobe.model.joinLikeThis
import com.kzhovn.wardrobe.model.leaveLikeThis
import com.kzhovn.wardrobe.model.likeThis
import com.kzhovn.wardrobe.model.wornWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTest {
    private fun outfit(id: String, vararg items: String) = Outfit(id, items.map { OutfitItem(it, "TORSO_BASE") })

    @Test fun everydayShoesDontTopWornWith() {
        // The skirt is worn with the cardigan both times; the sneakers go with everything.
        val outfits = listOf(outfit("a", "skirt", "cardi", "sneakers"), outfit("b", "jeans", "sneakers"), outfit("c", "pants", "sneakers"))
        val wears = listOf("a", "a", "b", "b", "c", "c").mapIndexed { i, o -> Wear(outfitId = o, date = "2026-01-0${i + 1}") }
        assertEquals(listOf("cardi" to 2, "sneakers" to 2), wornWith("skirt", outfits, wears))
        assertEquals(emptyList<Pair<String, Int>>(), wornWith("skirt", outfits, wears.take(1)))
    }

    @Test fun costPerWear() {
        assertEquals(0.95, costPerWear(27.55, 29)!!, 0.01)
        assertNull(costPerWear(20.0, 0)); assertNull(costPerWear(null, 3))
    }

    @Test fun likeThisIsPickedByHand() {
        fun item(id: String, type: String = "pants") = Item(id = id, name = id, type = type)
        var all = listOf(item("a"), item("b"), item("c"), item("tee", "shirts"))
        fun apply(changed: List<Item>) { all = all.map { i -> changed.firstOrNull { it.id == i.id } ?: i } }
        assertEquals(false, canSwap(all[0], all[3]))
        apply(joinLikeThis(all[0], all[1], all) { "g" })
        apply(joinLikeThis(all[2], all[0], all) { "h" })      // c joins a's group
        assertEquals(listOf("b", "c"), likeThis(all[0], all).map { it.id })
        apply(leaveLikeThis(all[1], all))
        assertEquals(listOf("c"), likeThis(all[0], all).map { it.id })
        apply(leaveLikeThis(all[2], all))                     // a is alone, so its group goes too
        assertEquals(listOf(null, null, null), all.take(3).map { it.swap })
    }
}
