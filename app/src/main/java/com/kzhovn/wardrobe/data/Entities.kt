package com.kzhovn.wardrobe.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// These classes are both the Room schema and the bundle's JSON (docs/bundle.md), so the two can't drift.

/** Brand value for "deliberately none", as opposed to null, "not entered yet". */
const val NOT_APPLICABLE = "N/A"

@Serializable
@Entity(tableName = "items")
data class Item(
    @PrimaryKey val id: String,
    val name: String,
    /** A key of [com.kzhovn.wardrobe.model.Types]. */
    val type: String,
    val brand: String? = null,
    val colours: List<Colour> = emptyList(),
    val pattern: String? = null,
    val materials: List<Material> = emptyList(),
    val length: String? = null,
    /** good / meh / none, "has" (has pockets, not rated yet), or null (unknown). */
    val pockets: String? = null,
    /** A shop's name, or Gift / Handmade / Inherited / Swapped / Borrowed / Secondhand / New. */
    val where: String? = null,
    /** A shop's location, or who it came from. */
    val whereDetail: String? = null,
    /** ISO date, possibly partial ("2024-09", "2024"); [whenTo] set for a range. */
    val whenFrom: String? = null,
    val whenTo: String? = null,
    val price: Double? = null,
    val groups: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val todo: Boolean = false,
    val notes: String = "",
    /** Other details: "details" (embellishments), "sleeves", "fit", "heel" → values. */
    val details: Map<String, List<String>> = emptyMap(),
    /** "open", or null for the default, closes. */
    val front: String? = null,
    /** "cold" / "hot", or null for any weather. */
    val weather: String? = null,
    val size: String? = null,
    /** Imported fields not modelled yet, shown read-only. */
    val extra: Map<String, String> = emptyMap(),
    /** The first is the main photo. */
    val photos: List<Photo> = emptyList(),
    val retiredOn: String? = null,
    val retireReason: String? = null,
    /** Wears counted by hand, on top of the ones from outfits. */
    val extraWears: Int = 0,
    /** Items that can stand in for each other ("any of my blue jeans") share this id; picked by hand. */
    val swap: String? = null,
)

@Serializable
data class Colour(val group: String, val shade: String? = null, val hex: String? = null)

@Serializable
data class Material(val name: String, val percent: Int? = null)

/**
 * A photo file under the app's photos folder. [removeBackground]: still has one, to remove on first open.
 * An edited photo keeps its [original] and the [edits] that made [file] from it, so every edit can be undone.
 */
@Serializable
data class Photo(val file: String, val removeBackground: Boolean = false, val original: String? = null, val edits: PhotoEdits? = null)

/**
 * The photo editor's switches. [erased]: things tapped away (each taken out whole, as found at that spot);
 * [brush]: a painted mask file (white = erased).
 */
@Serializable
data class PhotoEdits(
    val background: Boolean = true, val straighten: Boolean = true, val brighten: Boolean = false,
    val erased: List<Spot> = emptyList(), val brush: String? = null,
)

/** A point on a photo, as fractions of its width and height. */
@Serializable
data class Spot(val x: Float, val y: Float)

@Serializable
@Entity(tableName = "outfits")
data class Outfit(
    @PrimaryKey val id: String,
    val items: List<OutfitItem> = emptyList(),
    val notes: String = "",
    val tags: List<String> = emptyList(),
)

/** [order]: position inside a stacking slot, inner first. [placement]: set when placed by hand. */
@Serializable
data class OutfitItem(
    val itemId: String,
    val slot: String,
    val order: Int = 0,
    val placement: Placement? = null,
    val styling: Map<String, String> = emptyMap(),
)

/** Centre in percent of the collage's width/height, [scale] relative to the automatic size. */
@Serializable
data class Placement(val x: Double, val y: Double, val scale: Double = 1.0, val rotate: Double = 0.0, val z: Int = 0)

@Serializable
@Entity(tableName = "wears", indices = [Index("date"), Index("outfitId")])
data class Wear(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val outfitId: String,
    /** ISO date. */
    val date: String,
    val label: String? = null,
)

@Serializable
@Entity(tableName = "shops")
data class Shop(@PrimaryKey val name: String, val secondhand: Boolean, val locations: List<String> = emptyList())

@Serializable
@Entity(tableName = "item_groups")
data class Group(@PrimaryKey val name: String, val position: Int)
