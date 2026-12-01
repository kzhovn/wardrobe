package com.kzhovn.wardrobe.model

/** Where an item goes in an outfit. [stacks]: several items are normal there (a cardigan over a shirt). */
enum class Slot(val stacks: Boolean) {
    TORSO_BASE(false), TORSO_MID(true), TORSO_OUTER(false), LEGS(true), FEET(false), SOCKS(false),
    NECKLACE(true), PIN(true), HANDS(true), WRIST(true), HAIR(true),
    EARS(false), HEAD(false), SCARF(false), BELT(false), BAG(false),
}

enum class Section(val label: String) {
    TOPS("Tops"), OUTERWEAR("Outerwear"), BOTTOMS("Bottoms"), DRESSES("Dresses"),
    SHOES_SOCKS("Shoes & socks"), JEWELLERY("Jewellery"), ACCESSORIES("Accessories"),
}

enum class Weather { COLD, HOT }

/**
 * A kind of item. [slots]: allowed slots, the first is where it goes by default; a dress takes torso base
 * and shows in legs, so it lists only TORSO_BASE and [wholeBody] says the rest. [detailFields]: the "other
 * details" it offers beyond Details (embellishments), which every type has.
 */
data class ItemType(
    val key: String,
    val label: String,
    val section: Section,
    val slots: List<Slot>,
    val lengths: List<String> = emptyList(),
    /** The length an item has unless you say otherwise (so it never counts as missing). */
    val defaultLength: String? = null,
    val pockets: Boolean = false,
    val front: Boolean = false,
    val weather: Weather? = null,
    val detailFields: List<String> = emptyList(),
    val wholeBody: Boolean = false,
    val materials: MaterialList = MaterialList.GARMENT,
)

enum class MaterialList { GARMENT, SHOES_BAGS, JEWELLERY }

private val TOP_LENGTHS = listOf("Crop", "Hip", "Mid-thigh", "Knee")
private val LONG_LENGTHS = listOf("Crop", "Hip", "Mid-thigh", "Knee", "Midi", "Ankle")
private val DRESS_LENGTHS = listOf("Mini", "Knee", "Midi", "Maxi")

object Types {
    val all = listOf(
        ItemType("shirts", "Shirts", Section.TOPS, listOf(Slot.TORSO_BASE, Slot.TORSO_MID), TOP_LENGTHS, defaultLength = "Hip", detailFields = listOf("sleeves")),
        ItemType("cardigans", "Cardigans", Section.TOPS, listOf(Slot.TORSO_MID, Slot.TORSO_OUTER), LONG_LENGTHS,
            pockets = true, front = true, detailFields = listOf("sleeves")),
        ItemType("sweaters", "Sweaters", Section.TOPS, listOf(Slot.TORSO_MID, Slot.TORSO_BASE), listOf("Crop", "Hip", "Mid-thigh"),
            detailFields = listOf("sleeves")),
        ItemType("jackets", "Jackets", Section.OUTERWEAR, listOf(Slot.TORSO_OUTER, Slot.TORSO_MID), LONG_LENGTHS,
            pockets = true, front = true, weather = Weather.COLD),
        ItemType("coats", "Coats", Section.OUTERWEAR, listOf(Slot.TORSO_OUTER), LONG_LENGTHS.drop(1),
            pockets = true, front = true, weather = Weather.COLD),
        ItemType("pants", "Pants", Section.BOTTOMS, listOf(Slot.LEGS), listOf("Cropped", "Ankle", "Full"), defaultLength = "Ankle", pockets = true, detailFields = listOf("fit")),
        ItemType("skirts", "Skirts", Section.BOTTOMS, listOf(Slot.LEGS), DRESS_LENGTHS, pockets = true),
        ItemType("shorts", "Shorts", Section.BOTTOMS, listOf(Slot.LEGS), pockets = true, weather = Weather.HOT),
        ItemType("dresses", "Dresses", Section.DRESSES, listOf(Slot.TORSO_BASE), DRESS_LENGTHS, pockets = true,
            detailFields = listOf("sleeves"), wholeBody = true),
        ItemType("shoes", "Shoes", Section.SHOES_SOCKS, listOf(Slot.FEET), detailFields = listOf("heel"), materials = MaterialList.SHOES_BAGS),
        // Tights go on the legs, under a skirt; socks in their own slot.
        ItemType("socks_tights", "Socks & tights", Section.SHOES_SOCKS, listOf(Slot.SOCKS, Slot.LEGS)),
        ItemType("necklaces", "Necklaces", Section.JEWELLERY, listOf(Slot.NECKLACE), materials = MaterialList.JEWELLERY),
        ItemType("rings", "Rings", Section.JEWELLERY, listOf(Slot.HANDS), materials = MaterialList.JEWELLERY),
        ItemType("bracelets", "Bracelets", Section.JEWELLERY, listOf(Slot.WRIST), materials = MaterialList.JEWELLERY),
        ItemType("jewellery_other", "Other", Section.JEWELLERY, listOf(Slot.PIN, Slot.EARS), materials = MaterialList.JEWELLERY),
        ItemType("scarves", "Scarves", Section.ACCESSORIES, listOf(Slot.SCARF, Slot.TORSO_MID, Slot.TORSO_OUTER)),
        ItemType("hair", "Hair", Section.ACCESSORIES, listOf(Slot.HAIR)),
        ItemType("hats", "Hats", Section.ACCESSORIES, listOf(Slot.HEAD)),
        ItemType("bags", "Bags", Section.ACCESSORIES, listOf(Slot.BAG), materials = MaterialList.SHOES_BAGS),
        ItemType("belts", "Belts", Section.ACCESSORIES, listOf(Slot.BELT), materials = MaterialList.SHOES_BAGS),
        ItemType("gloves", "Gloves", Section.ACCESSORIES, listOf(Slot.HANDS), weather = Weather.COLD),
    )
    private val byKey = all.associateBy { it.key }

    operator fun get(key: String): ItemType? = byKey[key]
}
