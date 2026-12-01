package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.model.Slot
import com.kzhovn.wardrobe.model.add
import com.kzhovn.wardrobe.model.hasOpenSlot
import com.kzhovn.wardrobe.model.inSlot
import com.kzhovn.wardrobe.model.move
import com.kzhovn.wardrobe.model.replace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfitsTest {
    private fun item(id: String, type: String) = Item(id, id, type)
    private val tee = item("tee", "shirts")
    private val flannel = item("flannel", "shirts")
    private val cardigan = item("cardi", "cardigans")
    private val skirt = item("skirt", "skirts")
    private val tights = item("tights", "socks_tights")
    private val byId = listOf(tee, flannel, cardigan, skirt, tights).associateBy { it.id }

    @Test fun aSecondShirtGoesOverTheFirst() {
        val o = Outfit("o").add(tee).add(flannel)
        assertEquals(listOf("tee"), o.inSlot(Slot.TORSO_BASE).map { it.itemId })
        assertEquals(listOf("flannel"), o.inSlot(Slot.TORSO_MID).map { it.itemId })
    }

    @Test fun stacksKeepInnerFirst() {
        val o = Outfit("o").add(tee).add(cardigan).add(flannel)   // flannel added last but sits under the cardigan
        assertEquals(listOf("flannel", "cardi"), o.inSlot(Slot.TORSO_MID).map { it.itemId })
        val legs = Outfit("o").add(skirt).add(tights, Slot.LEGS)
        assertEquals(listOf("tights", "skirt"), legs.inSlot(Slot.LEGS).map { it.itemId })
    }

    @Test fun replaceKeepsThePlace() {
        val o = Outfit("o").add(tee).add(flannel).replace("flannel", cardigan)
        assertEquals(listOf("cardi"), o.inSlot(Slot.TORSO_MID).map { it.itemId })
    }

    @Test fun nothingIsBlocked() {
        val o = Outfit("o").add(tee).add(item("tee2", "shirts"), Slot.TORSO_BASE)
        assertEquals(2, o.inSlot(Slot.TORSO_BASE).size)
        assertTrue(Outfit("o").add(tee).hasOpenSlot(flannel))          // mid is still open
        assertFalse(Outfit("o").add(item("s1", "shoes")).hasOpenSlot(item("s2", "shoes")))
    }

    @Test fun dragMovesToAnySlot() {
        val o = Outfit("o").add(tee).add(flannel).move("flannel", Slot.TORSO_BASE, byId)
        assertEquals(listOf("tee", "flannel"), o.inSlot(Slot.TORSO_BASE).map { it.itemId })
    }
}
