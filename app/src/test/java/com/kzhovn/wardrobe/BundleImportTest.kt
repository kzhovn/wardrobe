package com.kzhovn.wardrobe

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kzhovn.wardrobe.data.ImportException
import com.kzhovn.wardrobe.data.WardrobeDb
import com.kzhovn.wardrobe.data.importBundle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class BundleImportTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, WardrobeDb::class.java).allowMainThreadQueries().build()
    private val photos = File(context.filesDir, "photos")

    private fun zip(json: String, vararg photoNames: String): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("bundle.json")); z.write(json.toByteArray())
            photoNames.forEach { z.putNextEntry(ZipEntry("photos/$it")); z.write(byteArrayOf(1, 2, 3)) }
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    private val sample = """
        {"version": 1,
         "groups": [{"name": "Main", "position": 0}],
         "shops": [{"name": "Goodwill", "secondhand": true, "locations": ["Main St"]}],
         "items": [{"id": "i1", "name": "Blue sneakers", "type": "shoes", "brand": "Dansko",
                    "colours": [{"group": "Blue", "shade": "Bluebell", "hex": "93b6da"}],
                    "materials": [{"name": "Leather"}], "where": "Goodwill", "whenFrom": "2014", "whenTo": "2018",
                    "groups": ["Main"], "details": {"heel": ["Flat"]}, "photos": [{"file": "i1-0"}], "extraWears": 1,
                    "someFutureField": 3}],
         "outfits": [{"id": "o1", "items": [{"itemId": "i1", "slot": "FEET"}]}],
         "wears": [{"outfitId": "o1", "date": "2026-02-01"}]}
    """

    @Test fun importsEverythingAndThePhotos() = runTest {
        val b = importBundle(zip(sample, "i1-0"), db, photos)
        assertEquals(1, b.items.size)
        val item = db.dao().items().first().single()
        assertEquals("Dansko", item.brand)
        assertEquals("Bluebell", item.colours.single().shade)
        assertEquals(listOf("Flat"), item.details["heel"])
        assertEquals("2018", item.whenTo)
        assertEquals("FEET", db.dao().outfits().first().single().items.single().slot)
        assertEquals("2026-02-01", db.dao().wears().first().single().date)
        assertTrue(File(photos, "i1-0").exists())
    }

    @Test(expected = ImportException::class)
    fun refusesWhenAPhotoIsMissing() = runTest { importBundle(zip(sample), db, photos) }

    @Test fun refusesToImportIntoANonEmptyWardrobe() = runTest {
        importBundle(zip(sample, "i1-0"), db, photos)
        val second = runCatching { importBundle(zip(sample, "i1-0"), db, photos) }
        assertTrue(second.exceptionOrNull() is ImportException)
        assertEquals(1, db.dao().items().first().size)
    }

    @Test fun aFailedImportLeavesNothingBehind() = runTest {
        runCatching { importBundle(zip(sample), db, photos) }
        assertEquals(0, db.dao().itemCount())
        assertFalse(File(photos, "i1-0").exists())
    }
}
