package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Material
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.OutfitItem
import com.kzhovn.wardrobe.data.Photo
import com.kzhovn.wardrobe.data.Wear
import com.kzhovn.wardrobe.model.Missing
import com.kzhovn.wardrobe.model.Search
import com.kzhovn.wardrobe.model.missing
import com.kzhovn.wardrobe.model.optionalMissing
import com.kzhovn.wardrobe.model.effectiveLength
import com.kzhovn.wardrobe.model.wearDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val skirt = Item(
        id = "s", name = "Navy wool skirt", type = "skirts", brand = "xialozi",
        colours = listOf(Colour("Blue", "Navy", "1f2a4a")), materials = listOf(Material("Wool")),
        groups = listOf("Main"), tags = listOf("high school"), pockets = "good", photos = listOf(Photo("s-0")),
    )

    @Test fun completeness() {
        assertEquals(listOf(Missing.LENGTH), skirt.missing())
        assertEquals(emptyList<Missing>(), skirt.copy(length = "Knee").missing())
        // A type with no length never asks for one; brand and material are optional.
        assertEquals(emptyList<Missing>(), skirt.copy(type = "shoes", brand = null, materials = emptyList()).missing())
        assertEquals(listOf(Missing.COLOUR, Missing.PHOTO),
            skirt.copy(type = "shoes", colours = emptyList(), photos = listOf(Photo("x", removeBackground = true))).missing())
    }

    @Test fun optionalGapsComeAfter() {
        assertEquals(emptyList<Missing>(), skirt.optionalMissing())
        assertEquals(listOf(Missing.BRAND, Missing.MATERIAL), skirt.copy(brand = null, materials = emptyList()).optionalMissing())
    }

    @Test fun shirtsAndPantsHaveADefaultLength() {
        val shirt = skirt.copy(type = "shirts")
        assertEquals(emptyList<Missing>(), shirt.missing())
        assertEquals("Hip", shirt.effectiveLength)
        assertEquals("Cropped", shirt.copy(type = "pants", length = "Cropped").effectiveLength)
    }

    @Test fun searchWordsMatchAnyField() {
        assertTrue(Search("blue skirt").matches(skirt))      // colour group + type
        assertTrue(Search("navy wool").matches(skirt))        // name
        assertFalse(Search("blue shirt").matches(skirt))
        assertTrue(Search("").matches(skirt))
    }

    @Test fun searchFiltersAndFlags() {
        assertTrue(Search("group:main pockets:good").matches(skirt))
        assertFalse(Search("group:cozy").matches(skirt))
        assertTrue(Search("type:bottoms").matches(skirt))
        assertTrue(Search("incomplete").matches(skirt))
        assertFalse(Search("todo").matches(skirt))
        // Retired items only show when asked for.
        val retired = skirt.copy(retiredOn = "2025-12")
        assertFalse(Search("").matches(retired))
        assertTrue(Search("retired skirt").matches(retired))
    }

    @Test fun wearDatesComeFromOutfits() {
        val outfits = listOf(Outfit("o1", listOf(OutfitItem("s", "LEGS"))), Outfit("o2", listOf(OutfitItem("x", "FEET"))))
        val wears = listOf(Wear(outfitId = "o1", date = "2026-01-02"), Wear(outfitId = "o1", date = "2026-02-01"),
            Wear(outfitId = "o2", date = "2026-01-05"))
        assertEquals(listOf("2026-02-01", "2026-01-02"), wearDates(outfits, wears)["s"])
    }
}

class WhenTest {
    @Test fun parsesWhatYouType() {
        assertEquals("2024-09-24" to null, com.kzhovn.wardrobe.model.parseWhen("2024-09-24"))
        assertEquals("2024-09-24" to null, com.kzhovn.wardrobe.model.parseWhen("24 Sep 2024"))
        assertEquals("2024-09" to null, com.kzhovn.wardrobe.model.parseWhen("september 2024"))
        assertEquals("2024" to null, com.kzhovn.wardrobe.model.parseWhen("2024"))
        assertEquals("2014" to "2018", com.kzhovn.wardrobe.model.parseWhen("2014–2018"))
        assertEquals("2014" to "2018", com.kzhovn.wardrobe.model.parseWhen("2014 - 2018"))
        assertEquals(null, com.kzhovn.wardrobe.model.parseWhen("last year"))
    }

    @Test fun formatsBack() {
        assertEquals("24 Sep 2024", com.kzhovn.wardrobe.model.formatWhen("2024-09-24", null))
        assertEquals("Sep 2024", com.kzhovn.wardrobe.model.formatWhen("2024-09", null))
        assertEquals("2014–2018", com.kzhovn.wardrobe.model.formatWhen("2014", "2018"))
    }
}
