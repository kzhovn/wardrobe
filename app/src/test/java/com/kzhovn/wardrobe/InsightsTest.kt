package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.OutfitItem
import com.kzhovn.wardrobe.data.Wear
import com.kzhovn.wardrobe.model.costPerWear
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

    @Test fun interchangeableIsSameTypeAndColour() {
        fun jeans(id: String, group: String) = Item(id = id, name = id, type = "pants", colours = listOf(Colour(group)))
        val all = listOf(jeans("a", "Blue"), jeans("b", "Blue"), jeans("c", "Black"), jeans("d", "Blue").copy(retiredOn = "2025"))
        assertEquals(listOf("b"), likeThis(all[0], all).map { it.id })
    }
}
