package com.kzhovn.wardrobe.data

import androidx.room.withTransaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** The bundle's `bundle.json`; photos sit next to it under `photos/`. Format: docs/bundle.md. */
@Serializable
data class Bundle(
    val version: Int = 1,
    val items: List<Item> = emptyList(),
    val outfits: List<Outfit> = emptyList(),
    val wears: List<Wear> = emptyList(),
    val shops: List<Shop> = emptyList(),
    val groups: List<Group> = emptyList(),
)

class ImportException(message: String) : Exception(message)

/**
 * Imports a bundle zip into an empty wardrobe. It refuses a non-empty one rather than merging or replacing,
 * so an import can never overwrite what's already on the phone.
 */
suspend fun importBundle(zip: InputStream, db: WardrobeDb, photosDir: File): Bundle {
    if (db.dao().itemCount() > 0) throw ImportException("The wardrobe already has items; import only fills an empty one.")
    var bundle: Bundle? = null
    val staged = File(photosDir.parentFile, "photos-import").apply { deleteRecursively(); mkdirs() }
    ZipInputStream(zip).use { z ->
        generateSequence { z.nextEntry }.filterNot { it.isDirectory }.forEach { entry ->
            when {
                entry.name == "bundle.json" -> bundle = json.decodeFromString(Bundle.serializer(), z.readBytes().decodeToString())
                entry.name.startsWith("photos/") -> {
                    val name = entry.name.removePrefix("photos/")
                    if (name.contains('/') || name.startsWith(".")) throw ImportException("Bad photo path: ${entry.name}")
                    File(staged, name).outputStream().use { z.copyTo(it) }
                }
            }
        }
    }
    val b = bundle ?: throw ImportException("No bundle.json in the file.")
    val missing = b.items.flatMap { it.photos }.map { it.file }.filterNot { File(staged, it).exists() }
    if (missing.isNotEmpty()) throw ImportException("${missing.size} photos missing, e.g. ${missing.first()}")
    db.withTransaction {
        val dao = db.dao()
        dao.insertGroups(b.groups)
        dao.insertShops(b.shops)
        dao.insertItems(b.items)
        dao.insertOutfits(b.outfits)
        dao.insertWears(b.wears.map { it.copy(id = 0) })
    }
    photosDir.mkdirs()
    staged.listFiles()?.forEach { it.renameTo(File(photosDir, it.name)) }
    staged.delete()
    return b
}

private val json = Json { ignoreUnknownKeys = true }
