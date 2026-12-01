package com.kzhovn.wardrobe.model

// The starting lists from docs/requirements.md; the app lets you add more (a custom value is just a new string).

val COLOUR_GROUPS = listOf("Black", "Grey", "White", "Cream", "Brown", "Red", "Orange", "Yellow", "Green", "Blue",
    "Purple", "Pink", "Gold", "Silver", MULTI)

/** Many colours at once (a print, a patchwork): drawn as a colour wheel, no single hex. */
const val MULTI = "Multi"

/** A swatch for each colour group, for pickers and items with no shade. */
val COLOUR_GROUP_HEX = mapOf("Black" to "222222", "Grey" to "9a9a9a", "White" to "ffffff", "Cream" to "efe6d2",
    "Brown" to "7a5232", "Red" to "c0392b", "Orange" to "e67e22", "Yellow" to "f1c40f", "Green" to "3f8f4f",
    "Blue" to "2e5fa8", "Purple" to "7b4fa0", "Pink" to "e48aa8", "Gold" to "c9a24a", "Silver" to "c0c0c0")

val MATERIALS = mapOf(
    MaterialList.GARMENT to listOf("Cotton", "Linen", "Wool", "Cashmere", "Silk", "Polyester", "Rayon/viscose", "Modal",
        "Nylon", "Elastane", "Acrylic", "Down", "Denim", "Jersey", "Chiffon", "Satin", "Lace"),
    MaterialList.SHOES_BAGS to listOf("Leather", "Faux leather", "Suede", "Canvas", "Rubber", "Mesh", "Fabric", "Synthetic"),
    MaterialList.JEWELLERY to listOf("Gold-tone", "Silver-tone", "Rose-gold-tone", "Bronze-tone", "Gold", "Gold-filled",
        "Gold-plated", "Silver", "Sterling silver", "Brass", "Copper", "Steel", "Pearl", "Amber", "Glass", "Crystal",
        "Rhinestone", "Enamel", "Gemstone", "Beads", "Wood", "Resin", "Plastic", "Leather", "Fabric"),
)

val PATTERNS = listOf("Solid", "Stripes", "Plaid", "Floral", "Graphic", "Abstract", "Polka dot")

/** "Where" values that aren't shops. */
val WHERE_KINDS = listOf("Gift", "Handmade", "Inherited", "Swapped", "Borrowed", "Secondhand", "New")

val POCKETS = listOf("good", "meh", "none")

/** Choices for the "other details" fields; Details (embellishments) is open-ended. */
val DETAIL_CHOICES = mapOf(
    "sleeves" to listOf("Sleeveless", "Short", "3/4", "Long"),
    "fit" to listOf("Skinny", "Slim", "Straight", "Wide leg"),
    "heel" to listOf("Flat", "Low", "Mid", "High"),
    "details" to listOf("Pleats", "Buttons", "Embroidery", "Ruffles", "Lace", "Beads", "Fringe", "Sequins", "Laces"),
)

val DETAIL_LABELS = mapOf("sleeves" to "Sleeves", "fit" to "Fit", "heel" to "Heel", "details" to "Details")
