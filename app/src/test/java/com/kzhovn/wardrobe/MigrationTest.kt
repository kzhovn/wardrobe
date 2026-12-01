package com.kzhovn.wardrobe

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kzhovn.wardrobe.data.MIGRATION_1_2
import com.kzhovn.wardrobe.data.WardrobeDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

// Builds a real v1 database from the exported v1 schema, then opens it with the current code. Room checks the
// migrated schema against the current entities and throws on any mismatch.
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @Test fun `v1 database migrates keeping its items`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration-test.db").apply { parentFile?.mkdirs(); delete() }
        val schema = Json.parseToJsonElement(File("schemas/com.kzhovn.wardrobe.data.WardrobeDb/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.getValue("tableName").jsonPrimitive.content
                val sql = listOf(entity.getValue("createSql")) + entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject.getValue("createSql") }
                sql.forEach { db.execSQL(it.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO items (id, name, type, colours, materials, groups, tags, todo, notes, details, extra, photos, extraWears) " +
                "VALUES ('a', 'kept', 'pants', '[]', '[]', '[]', '[]', 0, '', '{}', '{}', '[]', 0)")
            db.version = 1
        }
        val room = Room.databaseBuilder(context, WardrobeDb::class.java, file.path).addMigrations(MIGRATION_1_2).allowMainThreadQueries().build()
        val item = runBlocking { room.dao().items().first() }.single()
        assertEquals("kept", item.name); assertNull(item.swap)
        room.close()
    }
}
