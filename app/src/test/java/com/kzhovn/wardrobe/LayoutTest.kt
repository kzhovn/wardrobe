package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.OutfitItem
import com.kzhovn.wardrobe.model.BANDS
import com.kzhovn.wardrobe.model.Metrics
import com.kzhovn.wardrobe.model.Placed
import com.kzhovn.wardrobe.model.Slot
import com.kzhovn.wardrobe.model.Types
import com.kzhovn.wardrobe.model.add
import com.kzhovn.wardrobe.model.coverage
import com.kzhovn.wardrobe.model.fitToFrame
import com.kzhovn.wardrobe.model.layoutOutfit
import com.kzhovn.wardrobe.model.slotFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hard rules on outfits like mockups 05–12's, with made-up photo shapes. */
class LayoutTest {
    private val shapes = mapOf("shirts" to 1.0f, "sweaters" to 0.95f, "cardigans" to 1.05f, "jackets" to 1.1f, "coats" to 1.5f,
        "pants" to 2.4f, "skirts" to 1.0f, "shorts" to 0.8f, "dresses" to 1.8f, "shoes" to 0.6f, "socks_tights" to 2.6f,
        "necklaces" to 1.0f, "rings" to 1.0f, "bracelets" to 0.8f, "jewellery_other" to 1.0f, "scarves" to 1.6f, "hair" to 0.6f,
        "hats" to 0.7f, "bags" to 1.1f, "belts" to 0.1f, "gloves" to 1.3f)

    private fun item(id: String, type: String, length: String? = null, name: String = id) = Item(id = id, name = name, type = type, length = length)

    // Tops reach furthest at the sleeves; everything else is a plain block.
    private fun metrics(i: Item) = Metrics(shapes.getValue(i.type), FloatArray(BANDS) { k ->
        if (Types[i.type]?.section?.name in setOf("TOPS", "OUTERWEAR") && k > 25) 0.75f else 1f })

    private fun outfit(vararg items: Item, slots: Map<String, Slot> = emptyMap(), styling: Map<String, Map<String, String>> = emptyMap()): Pair<Outfit, List<Placed>> {
        var o = Outfit("o")
        items.forEach { o = o.add(it, slots[it.id] ?: o.slotFor(it)) }
        o = o.copy(items = o.items.map { it.copy(styling = styling[it.itemId].orEmpty()) })
        val byId = items.associateBy { it.id }
        return o to layoutOutfit(o, byId, byId.mapValues { metrics(it.value) })
    }


    private val fixtures = listOf(
        outfit(item("tee", "shirts"), item("jeans", "pants"), item("sneakers", "shoes"), item("tote", "bags")),
        outfit(item("shirt", "shirts"), item("cardi", "cardigans"), item("coat", "coats", "Knee"), item("skirt", "skirts", "Midi"),
            item("tights", "socks_tights"), item("boots", "shoes"), item("bag", "bags"), item("chain", "necklaces"), item("scarf", "scarves"),
            slots = mapOf("tights" to Slot.LEGS)),
        outfit(item("dress", "dresses", "Knee"), item("leggings", "socks_tights"), item("sandals", "shoes"), item("belt", "belts"),
            item("sunhat", "hats", name = "Straw sun hat"), slots = mapOf("leggings" to Slot.LEGS)),
        outfit(item("tank", "shirts", "Crop"), item("shorts", "shorts"), item("socks", "socks_tights"), item("trainers", "shoes"),
            item("ring", "rings"), item("bangle", "bracelets"), item("clip", "hair")),
        outfit(item("tee", "shirts"), item("sweater", "sweaters"), item("jacket", "jackets"), item("coat", "coats", "Knee"),
            item("pants", "pants"), item("socks", "socks_tights"), item("boots", "shoes"), item("gloves", "gloves", name = "Wool gloves"),
            item("hat", "hats", name = "Beanie"), item("pin", "jewellery_other"), item("bag", "bags"), item("ring", "rings"),
            slots = mapOf("sweater" to Slot.TORSO_MID, "jacket" to Slot.TORSO_OUTER, "coat" to Slot.TORSO_OUTER, "pin" to Slot.PIN)),
        outfit(item("shirt", "shirts"), item("jeans", "pants"), item("loafers", "shoes"), item("belt", "belts"),
            styling = mapOf("jeans" to mapOf("tuck" to "1"))),
    )

    @Test fun everythingIsPlaced() = fixtures.forEach { (o, p) -> assertEquals(o.items.size, p.size) }

    @Test fun nothingMoreThan80PercentCovered() = fixtures.forEach { (_, placed) ->
        placed.forEach { assertTrue("${it.itemId} covered ${coverage(it, placed)}", coverage(it, placed) <= 0.8f) }
    }

    @Test fun bagsNeverAboveTheShoulders() = fixtures.forEach { (o, placed) ->
        o.items.filter { it.slot == "BAG" }.forEach { b -> assertTrue(placed.first { it.itemId == b.itemId }.y >= 0.2f * 40 - 0.01f) }
    }

    @Test fun shoesOverlapLongLegsButSitBelowShortOnes() {
        val (_, jeans) = fixtures[0]
        val legs = jeans.first { it.itemId == "jeans" }; val shoes = jeans.first { it.itemId == "sneakers" }
        assertTrue(shoes.y < legs.bottom && shoes.bottom > legs.bottom)
        val (_, shorts) = outfit(item("tee", "shirts"), item("shorts", "shorts"), item("shoes", "shoes"))
        assertTrue(shorts.first { it.itemId == "shoes" }.y > shorts.first { it.itemId == "shorts" }.bottom)
        val (_, noLegs) = outfit(item("tee", "shirts"), item("cardi", "cardigans"), item("shoes", "shoes"))
        assertTrue(noLegs.first { it.itemId == "shoes" }.y > noLegs.filter { it.itemId != "shoes" }.maxOf { it.bottom })
    }

    @Test fun tuckedPantsAreDrawnOverTheTop() {
        val (_, p) = fixtures[5]
        assertTrue(p.first { it.itemId == "jeans" }.z > p.first { it.itemId == "shirt" }.z)
        assertTrue(p.first { it.itemId == "belt" }.z > p.first { it.itemId == "jeans" }.z)
    }

    @Test fun fitsTheFrame() = fixtures.forEach { (_, placed) ->
        val r = fitToFrame(placed, 1.35f)
        assertTrue(r.all { it.left >= -0.001f && it.top >= -0.001f && it.left + it.width <= 1.001f && it.top + it.height <= 1.001f })
    }
}
