package com.kzhovn.wardrobe.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** List and map columns are stored as JSON; the app filters a few hundred items in memory. */
class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun fromStrings(v: List<String>) = json.encodeToString(v)
    @TypeConverter fun toStrings(v: String): List<String> = json.decodeFromString(v)
    @TypeConverter fun fromColours(v: List<Colour>) = json.encodeToString(v)
    @TypeConverter fun toColours(v: String): List<Colour> = json.decodeFromString(v)
    @TypeConverter fun fromMaterials(v: List<Material>) = json.encodeToString(v)
    @TypeConverter fun toMaterials(v: String): List<Material> = json.decodeFromString(v)
    @TypeConverter fun fromPhotos(v: List<Photo>) = json.encodeToString(v)
    @TypeConverter fun toPhotos(v: String): List<Photo> = json.decodeFromString(v)
    @TypeConverter fun fromOutfitItems(v: List<OutfitItem>) = json.encodeToString(v)
    @TypeConverter fun toOutfitItems(v: String): List<OutfitItem> = json.decodeFromString(v)
    @TypeConverter fun fromDetails(v: Map<String, List<String>>) = json.encodeToString(v)
    @TypeConverter fun toDetails(v: String): Map<String, List<String>> = json.decodeFromString(v)
    @TypeConverter fun fromExtra(v: Map<String, String>) = json.encodeToString(v)
    @TypeConverter fun toExtra(v: String): Map<String, String> = json.decodeFromString(v)
}

@Dao
interface WardrobeDao {
    @Query("SELECT * FROM items") fun items(): Flow<List<Item>>
    @Query("SELECT * FROM outfits") fun outfits(): Flow<List<Outfit>>
    @Query("SELECT * FROM wears ORDER BY date") fun wears(): Flow<List<Wear>>
    @Query("SELECT COUNT(*) FROM items") suspend fun itemCount(): Int
    @Query("SELECT * FROM item_groups ORDER BY position") fun groups(): Flow<List<Group>>
    @Query("SELECT * FROM shops ORDER BY name") fun shops(): Flow<List<Shop>>

    @Update suspend fun update(item: Item)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveShop(shop: Shop)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveOutfit(outfit: Outfit)
    @Insert suspend fun insertWear(wear: Wear)
    @Delete suspend fun deleteWear(wear: Wear)

    @Insert suspend fun insertItems(items: List<Item>)
    @Update suspend fun updateItems(items: List<Item>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveGroups(groups: List<Group>)
    @Delete suspend fun deleteGroup(group: Group)
    @Delete suspend fun deleteShop(shop: Shop)
    @Insert suspend fun insertOutfits(outfits: List<Outfit>)
    @Insert suspend fun insertWears(wears: List<Wear>)
    @Insert suspend fun insertShops(shops: List<Shop>)
    @Insert suspend fun insertGroups(groups: List<Group>)
}

val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) = db.execSQL("ALTER TABLE items ADD COLUMN swap TEXT")
}

/** Hair merged into Head: outfits that put something in Hair move it there. */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) =
        db.execSQL("UPDATE outfits SET items = REPLACE(items, '\"slot\":\"HAIR\"', '\"slot\":\"HEAD\"')")
}

val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

@Database(entities = [Item::class, Outfit::class, Wear::class, Shop::class, Group::class], version = 3)
@TypeConverters(Converters::class)
abstract class WardrobeDb : RoomDatabase() {
    abstract fun dao(): WardrobeDao

    companion object {
        @Volatile private var instance: WardrobeDb? = null

        fun get(context: Context): WardrobeDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WardrobeDb::class.java, "wardrobe.db")
                .addMigrations(*MIGRATIONS)
                .build().also { instance = it }
        }
    }
}
