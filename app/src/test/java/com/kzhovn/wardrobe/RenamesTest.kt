package com.kzhovn.wardrobe

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Shop
import com.kzhovn.wardrobe.data.WardrobeDb
import com.kzhovn.wardrobe.data.deleteGroup
import com.kzhovn.wardrobe.data.renameGroup
import com.kzhovn.wardrobe.data.renameShop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RenamesTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), WardrobeDb::class.java)
        .allowMainThreadQueries().build()

    @Test fun renamesAndDeletesReachTheItems() = runTest {
        val dao = db.dao()
        dao.insertGroups(listOf(Group("Main", 0), Group("Cozy", 1)))
        dao.insertShops(listOf(Shop("Goodwill", secondhand = true)))
        dao.insertItems(listOf(Item(id = "a", name = "a", type = "pants", groups = listOf("Main", "Cozy"), where = "Goodwill")))

        db.renameGroup(Group("Cozy", 1), "Comfy")
        db.renameShop(Shop("Goodwill", true), "Goodwill SF")
        assertEquals(listOf("Main", "Comfy"), dao.groups().first().map { it.name })
        assertEquals(listOf("Main", "Comfy"), dao.items().first().single().groups)
        assertEquals("Goodwill SF", dao.items().first().single().where)
        assertEquals(listOf(Shop("Goodwill SF", true)), dao.shops().first())

        db.deleteGroup(Group("Main", 0))
        assertEquals(listOf("Comfy"), dao.items().first().single().groups)
    }
}
