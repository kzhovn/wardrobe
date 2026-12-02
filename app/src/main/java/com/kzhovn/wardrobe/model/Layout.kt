package com.kzhovn.wardrobe.model

import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import kotlin.math.max
import kotlin.math.min

// The automatic collage layout, ported from docs/mockups/layout_prototype.py (rules: docs/requirements.md,
// Outfits; mockups 10-12). Everything is measured in U, the drawn height of a waist-length top.

/**
 * What the layout needs from a photo, measured on its garment (the opaque part, cropped): [ar] height / width,
 * and [profile]: for each of [BANDS] horizontal bands, how far right the garment reaches (0..1 of its width),
 * NaN where the band is empty. [crop] is where the garment sits in the photo: left, top, right, bottom as fractions.
 */
class Metrics(val ar: Float, val profile: FloatArray, val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f))

const val BANDS = 40

/** One placed garment: centre x, top y, width, height (in U), stacking order. */
data class Placed(val itemId: String, var x: Float, var y: Float, val w: Float, val h: Float, val z: Float, val movable: Boolean = false) {
    val left get() = x - w / 2
    val right get() = x + w / 2
    val bottom get() = y + h
}

private const val U = 40f
private const val SHOULDER = 0.2f * U
private const val ANKLE = 2.45f * U
private val OUTERWEAR = setOf("jackets", "coats")

private fun Item.title() = name.lowercase()

/** How far down the body a torso layer reaches. */
private fun layerLength(item: Item) = when (item.length) {
    "Crop" -> 0.75f; "Hip" -> 1f; "Mid-thigh" -> 1.35f; "Knee" -> 1.9f; "Midi" -> 2.2f; "Ankle" -> 2.6f
    else -> if (item.type == "coats" || "long" in item.title()) 1.9f else 1f
}

private fun dressLength(item: Item) = when (item.length) {
    "Mini" -> 1.6f; "Knee" -> 2.1f; "Midi" -> 2.5f; "Maxi" -> 2.9f
    else -> if ("tunic" in item.title()) 1.6f else 2.2f
}

private fun topLength(item: Item) = when {
    "bikini" in item.title() -> 0.4f
    else -> when (item.length) { "Crop" -> 0.75f; "Mid-thigh" -> 1.3f; "Knee" -> 1.8f; else -> 1f }
}

private fun legsLength(item: Item) = when (item.type) {
    "skirts" -> when (item.length) { "Mini" -> 0.6f; "Knee" -> 1f; "Midi" -> 1.3f; "Maxi" -> 1.7f; else -> if ("long" in item.title()) 1.7f else 1.3f }
    "shorts" -> 0.7f
    else -> when (item.effectiveLength) { "Cropped" -> 1.3f; else -> 1.6f }
}

private fun mainColour(item: Item) = item.colours.firstOrNull()?.group

/** Lays an outfit out by its slots. Items without [metrics] yet are left out. */
fun layoutOutfit(outfit: Outfit, byId: Map<String, Item>, metrics: Map<String, Metrics>): List<Placed> {
    val P = mutableListOf<Placed>()
    fun m(i: Item) = metrics[i.id]
    fun put(i: Item, x: Float, y: Float, z: Float, h: Float? = null, w: Float? = null, mov: Boolean = false): Placed {
        val ar = m(i)!!.ar
        val ww = w ?: (h!! / ar)
        val hh = h ?: (ww * ar)
        return Placed(i.id, x, y, ww, hh, z, mov).also { P += it }
    }
    fun slot(s: Slot) = outfit.inSlot(s).mapNotNull { byId[it.itemId] }.filter { m(it) != null }
    fun styled(i: Item, key: String) = outfit.items.firstOrNull { it.itemId == i.id }?.styling?.get(key)

    // 1. The body on the left: torso base (or a dress) at the top, sized by garment length.
    val baseItems = slot(Slot.TORSO_BASE)
    val dress = baseItems.firstOrNull { Types[it.type]?.wholeBody == true }
    val base = dress ?: baseItems.firstOrNull()
    var baseW = 1.2f * U
    var baseBottom = U
    if (base != null) {
        val b = put(base, 0f, 0f, 30f, h = U * (if (dress != null) dressLength(dress) else topLength(base)))
        baseW = b.w; baseBottom = b.h
    }
    val waist = 0.8f * (if (dress != null || base == null) U else baseBottom)

    // 2. Further torso layers (mid in stack order, then outer) step right and down; jackets and coats form their
    // own group, set apart from the body. A buttoned layer sits over the body instead.
    val scarvesAsLayers = (slot(Slot.TORSO_MID) + slot(Slot.TORSO_OUTER)).filter { it.type == "scarves" }
    val layerItems = (slot(Slot.TORSO_MID) + slot(Slot.TORSO_OUTER) + baseItems.drop(1)).filter { it.type != "scarves" }
        .sortedBy { if (it.type in OUTERWEAR) 1 else 0 }
    var left = -baseW / 2
    var prev: Item? = base
    var prevW = baseW
    val layers = mutableListOf<Placed>()
    layerItems.forEachIndexed { idx, i ->
        val n = idx + 1
        var h = U * layerLength(i)
        if ("poncho" in i.title()) h *= 1.4f
        val w = h / m(i)!!.ar
        if (styled(i, "worn") == "buttoned") {
            layers += put(i, 0.05f * U * n, 0.2f * U * n, 30f + n, h = h, mov = true)
        } else {
            val same = prev != null && mainColour(i) != null && mainColour(i) == mainColour(prev!!)
            val inGroup = prev != null && prev!!.type in OUTERWEAR && i.type in OUTERWEAR && prev !== base
            left += if (inGroup) 0.3f * prevW else (if (same || i.type in OUTERWEAR) 0.6f else 0.4f) * prevW
            layers += put(i, left + w / 2, 0.12f * U * n, 30f + n, h = h, mov = true)
        }
        prev = i; prevW = w
    }

    // 3. Pants or skirt from the waist, behind the top; tucked in, they're drawn over the top (and mid layers).
    val legsAll = slot(Slot.LEGS)
    val legs = legsAll.lastOrNull { it.type != "socks_tights" }
    val under = legsAll.filter { it !== legs }
    val tuck = legs?.let { styled(it, "tuck")?.toIntOrNull() } ?: 0
    val nMid = layerItems.count { it.type !in OUTERWEAR }
    val legsZ = when (tuck) { 0 -> 20f; 1 -> 30.4f; else -> 30.4f + nMid }
    val L = legs?.let { put(it, 0f, waist - if (tuck > 0) 0.1f * U else 0f, legsZ, h = U * legsLength(it)) }
    val hem = L?.bottom ?: baseBottom
    var lowest = hem

    // 4. Under the hem: tights and leggings at a leg's width down to the ankle; a petticoat as wide as its
    // skirt, tucked so only its edge shows.
    for (i in under) {
        val petticoat = i.type == "skirts"
        val w = if (petticoat) min((L?.h ?: U) * 1.1f / m(i)!!.ar, (L?.w ?: baseW) * 1.05f) else 0.62f * U
        val h = w * m(i)!!.ar
        val bottom = if (petticoat) hem + 0.05f * U else max(ANKLE, hem + 0.5f * U)
        val p = put(i, 0f, min(bottom - h, hem - 0.2f * U), 10f, w = w)
        lowest = max(lowest, p.bottom)
    }

    // 5. Socks: at the ankle with bare legs, peeking under a long hem, otherwise beside the legs.
    val short = L != null && legsLength(legs!!) <= 1f && under.isEmpty()
    var sock: Placed? = null
    for (i in slot(Slot.SOCKS)) {
        if (short) {
            val p = put(i, -0.05f * U, hem + 0.1f * U, 25f, h = 0.6f * U); lowest = p.bottom - 0.1f * U
        } else if (L != null && legsLength(legs!!) > 1f) {
            val p = put(i, 0.12f * U, hem - 0.3f * U, 15f, h = 0.65f * U); lowest = max(lowest, p.bottom - 0.1f * U); sock = p
        } else {
            val h = 0.8f * U; val w = h / m(i)!!.ar
            put(i, (L?.w ?: baseW) / 2 + w / 2 - 0.05f * U, hem - h, 25f, h = h, mov = true)
        }
    }

    // 6. Shoes: right of the legs' centre, mostly overlapping the bottom of the legs; below bare legs.
    val feet = slot(Slot.FEET)
    for (i in feet) {
        val w = 0.72f * U; val h = w * m(i)!!.ar
        // Nothing on the legs (no pants, no dress) leaves nothing for shoes to overlap: they go below.
        val bare = (short || (L == null && dress == null && under.isEmpty())) && slot(Slot.SOCKS).isEmpty()
        var y = if (bare) maxOf(lowest, P.maxOfOrNull { it.bottom } ?: lowest) + 0.08f * U else lowest - 0.7f * h
        sock?.let { y = max(y, it.y + 0.3f * U + 0.45f * (it.h - 0.3f * U)) }
        put(i, 0.32f * U, y, 40f, w = w)
    }

    // 7. Neckline: necklaces at the neck (a chainless pendant small, on the chest); a scarf on the outermost
    // layer's neckline, or off the shoulder; a shawl draped below the neckline.
    slot(Slot.NECKLACE).forEachIndexed { n, i ->
        if ("pendant" in i.title() && "chain" !in i.title()) put(i, 0.04f * U, 0.3f * U, 70f, w = 0.12f * U)
        else put(i, 0.04f * U * n, 0.08f * U, 70f + n, w = min(0.5f * baseW, 0.42f * U))
    }
    for (i in slot(Slot.SCARF) + scarvesAsLayers) {
        if (styled(i, "as") == "shawl") {
            val w = baseW; val h = min(w * m(i)!!.ar, 0.6f * U); put(i, 0.05f * U, 0.3f * U, 65f, h = h, w = w)
        } else {
            val w = min(U / m(i)!!.ar, 0.6f * U)
            val host = layers.lastOrNull()
            put(i, host?.let { it.x - it.w * 0.15f } ?: (baseW * 0.42f), host?.y ?: (0.12f * U), 80f, w = w)
        }
    }

    // 8. Belt on the visible top of the pants (or a dress's waist), under open layers.
    for (i in slot(Slot.BELT)) {
        val w = if (dress != null) {
            val prof = m(dress)!!.profile; val k = min(BANDS - 1, (BANDS * waist / baseBottom).toInt())
            if (!prof[k].isNaN()) 2 * (prof[k] - 0.5f) * baseW * 1.05f else baseW * 0.5f
        } else min(L?.w ?: baseW, baseW) * 0.95f
        val h = max(w * m(i)!!.ar, 0.07f * U)
        val y = when { dress != null -> waist; tuck > 0 -> L!!.y; else -> baseBottom } - h / 2
        put(i, 0f, y, if (tuck > 0) legsZ + 0.05f else 30.5f, h = h, w = w)
    }
    // Head holds hats and hair things alike; hair clips and earrings sit at the left shoulder.
    val (hats, hair) = slot(Slot.HEAD).partition { it.type == "hats" }
    for (i in hair + slot(Slot.EARS)) {
        val w = if (m(i)!!.ar <= 1) 0.2f * U else 0.2f * U / m(i)!!.ar
        put(i, -baseW / 2 + w, -0.06f * U, 85f, w = w)
    }

    // 9. Hats: a sun hat above the head, others up and right of the outermost collar. Pins on a chosen item,
    // else the outermost layer.
    for (i in hats) {
        val sun = "sun hat" in i.title() || "straw" in i.title()
        val w = (if (sun) 0.85f else 0.5f) * U; val h = w * m(i)!!.ar
        val host = layers.lastOrNull()
        if (!sun && host != null) put(i, host.x + host.w * 0.2f, max(host.y - 0.9f * h, -0.35f * h), 75f, w = w)
        else put(i, 0f, -h - 0.04f * U, 75f, w = w)
    }
    for (i in slot(Slot.PIN)) {
        val host = styled(i, "on")?.let { id -> P.firstOrNull { it.itemId == id } } ?: layers.lastOrNull()
        put(i, host?.let { it.x - it.w * 0.2f } ?: (0.2f * baseW), 0.35f * U, 85f, w = 0.22f * U)
    }

    // The outfit's real right outline (from the photos) between two heights.
    fun edge(y0: Float, y1: Float): Float {
        var e = Float.NEGATIVE_INFINITY
        for (p in P) {
            val prof = metrics[p.itemId]?.profile ?: continue
            for (k in 0 until BANDS) {
                val yy = p.y + p.h * (k + 0.5f) / BANDS
                if (!prof[k].isNaN() && yy in y0..y1) e = max(e, p.left + p.w * prof[k])
            }
        }
        return if (e.isInfinite()) 0f else e
    }

    // 10. Bag: hugging the outline at the highest roomy spot above the shoes, never above the shoulders.
    var right = P.maxOfOrNull { it.right } ?: 0f
    for (i in slot(Slot.BAG)) {
        val w = 0.62f * U; val h = w * m(i)!!.ar
        val shoesTop = P.filter { p -> feet.any { it.id == p.itemId } }.minOfOrNull { it.y } ?: (P.maxOfOrNull { it.bottom } ?: U)
        val ys = (0 until 60).map { SHOULDER + 0.05f * U * it }.filter { it + h <= shoesTop - 0.03f * U }.ifEmpty { listOf(waist) }
        val cands = ys.map { edge(it, it + h) to it }
        val best = cands.minOf { it.first }
        val (e, y) = cands.first { it.first <= best + 0.08f * U }
        put(i, min(e + w / 2 - w / 3, right - w / 2 + 0.1f * U), y, 88f, w = w, mov = true)
    }
    right = P.maxOfOrNull { it.right } ?: 0f

    // 11. Gloves on the outermost sleeve's cuff; rings and bracelets stacked where the outline is narrowest
    // between chest and hip.
    val hands = slot(Slot.HANDS)
    val gloves = hands.filter { "glove" in it.title() }
    for (i in gloves) {
        val host = layers.lastOrNull() ?: P.firstOrNull() ?: continue
        val prof = metrics[host.itemId]!!.profile
        val k = (20 until BANDS).filter { !prof[it].isNaN() }.maxByOrNull { prof[it] } ?: 30
        val cx = host.left + host.w * prof[k].let { if (it.isNaN()) 1f else it }
        val cy = host.y + host.h * (k + 0.5f) / BANDS
        val w = 0.34f * U
        put(i, cx - w * 0.2f, cy - w * m(i)!!.ar / 2, 90f, w = w)
    }
    val small = (hands - gloves.toSet()) + slot(Slot.WRIST)
    if (small.isNotEmpty()) {
        val sizes = small.map { i -> val side = 0.2f * U; val ar = m(i)!!.ar; val w = if (ar <= 1) side else side / ar; w to w * ar }
        val stackH = sizes.sumOf { it.second.toDouble() }.toFloat() + 0.05f * U * (small.size - 1)
        val cands = (0 until 15).map { 0.45f * U + 0.05f * U * it }.map { edge(it, it + stackH) to it }
        val best = cands.minOf { it.first }
        var (e, y) = cands.first { it.first <= best + 0.05f * U }
        small.zip(sizes).forEach { (i, s) -> put(i, e + 0.08f * U + s.first / 2, y, 90f, w = s.first, mov = true); y += s.second + 0.05f * U }
    }
    enforceCoverage(P)
    return P
}

/** How much of [p]'s box is under boxes drawn above it (an underlayer only counts what it's under). */
fun coverage(p: Placed, all: List<Placed>): Float {
    var tot = 0f
    for (q in all) {
        if (q === p || q.z <= p.z) continue
        if (p.z <= 10 && q.z > 30) continue
        val ix = min(p.right, q.right) - max(p.left, q.left)
        val iy = min(p.bottom, q.bottom) - max(p.y, q.y)
        if (ix > 0 && iy > 0) tot += ix * iy
    }
    return min(1f, tot / (p.w * p.h))
}

/** Hard rule: nothing more than 80% covered. Slide what's on top of it right; slide hidden underlayers down. */
private fun enforceCoverage(P: List<Placed>, limit: Float = 0.8f) {
    repeat(80) {
        val bad = P.firstOrNull { coverage(it, P) > limit } ?: return
        if (bad.z <= 10) { bad.y += 0.08f * U; return@repeat }
        val q = P.filter { it.movable && it.z > bad.z }
            .maxByOrNull { max(0f, min(bad.right, it.right) - max(bad.left, it.left)) } ?: return
        q.x += 0.08f * U
    }
}

/** A placed garment as fractions of a frame of the given aspect (width / height), the outfit filling 90% of it. */
data class FrameRect(val itemId: String, val left: Float, val top: Float, val width: Float, val height: Float, val z: Float)

fun fitToFrame(placed: List<Placed>, aspect: Float): List<FrameRect> {
    if (placed.isEmpty()) return emptyList()
    val x0 = placed.minOf { it.left }; val x1 = placed.maxOf { it.right }
    val y0 = placed.minOf { it.y }; val y1 = placed.maxOf { it.bottom }
    // Work in a frame 1 unit tall and [aspect] wide.
    val s = min(0.9f * aspect / (x1 - x0), 0.9f / (y1 - y0))
    val ox = (aspect - s * (x1 - x0)) / 2 - s * x0
    val oy = (1 - s * (y1 - y0)) / 2 - s * y0
    return placed.map { p -> FrameRect(p.itemId, (ox + s * p.left) / aspect, oy + s * p.y, s * p.w / aspect, s * p.h, p.z) }
}
