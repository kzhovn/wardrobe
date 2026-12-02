package com.kzhovn.wardrobe

import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.model.dominantColours
import com.kzhovn.wardrobe.model.hueGroup
import com.kzhovn.wardrobe.model.parseName
import com.kzhovn.wardrobe.model.suggestName
import com.kzhovn.wardrobe.model.tilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class AddingTest {
    @Test fun parsesBrandAndType() {
        val p = parseName("madewell jeans", listOf("Madewell", "Old Navy"))
        assertEquals("Madewell", p.brand); assertEquals("pants", p.type)
        assertEquals("shirts", parseName("Striped t-shirt", emptyList()).type)
        assertEquals("Orange", parseName("Orange jacket", emptyList()).colour)
        assertEquals("Blue", parseName("navy wool skirt", emptyList()).colour)
        assertNull(parseName("something", listOf("Navy")).brand)
        assertEquals("Old Navy", parseName("old navy fleece", listOf("Navy", "Old Navy")).brand)
    }

    @Test fun suggestsAName() {
        assertEquals("Blue shoes", suggestName("shoes", Colour("Blue", null, "2e5fa8")))
        assertEquals("Teal coat", suggestName("coats", Colour("Blue", "Teal", null)))
        assertEquals("Item", suggestName(null, null))
    }

    @Test fun groupsColours() {
        assertEquals("Blue", hueGroup(0x1f2a4a)); assertEquals("Black", hueGroup(0x111111))
        assertEquals("Brown", hueGroup(0x7a5232)); assertEquals("White", hueGroup(0xfafafa))
    }

    @Test fun findsTheMainColours() {
        val px = IntArray(1000) { if (it < 700) 0x2e5fa8 else if (it < 950) 0xfafafa else 0xc0392b }
        assertEquals(listOf("Blue", "White"), dominantColours(px).map { it.group })
    }

    @Test fun straightensATiltedBlock() {
        val w = 200; val h = 200; val a = Math.toRadians(8.0)
        // A tall block turned 8° clockwise (y down).
        val mask = FloatArray(w * h) { i ->
            val x = i % w - 100.0; val y = i / w - 100.0
            val u = x * cos(a) + y * sin(a); val v = -x * sin(a) + y * cos(a)
            if (kotlin.math.abs(u) < 25 && kotlin.math.abs(v) < 70) 1f else 0f
        }
        assertEquals(-8.0, tilt(mask, w, h), 0.5)
        assertTrue(tilt(FloatArray(w * h) { 1f }, w, h) == 0.0)
    }
}
