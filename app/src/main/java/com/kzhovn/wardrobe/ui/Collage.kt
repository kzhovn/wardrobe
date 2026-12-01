package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.model.Slot

/** Centre (% of the box), width (% of its width), z. A stand-in until the automatic layout (build step 4). */
private val SLOT_SPOTS = mapOf(
    Slot.HEAD to floatArrayOf(30f, 6f, 22f, 8f), Slot.HAIR to floatArrayOf(14f, 6f, 10f, 9f),
    Slot.TORSO_BASE to floatArrayOf(30f, 27f, 36f, 3f), Slot.TORSO_MID to floatArrayOf(52f, 31f, 36f, 4f),
    Slot.TORSO_OUTER to floatArrayOf(74f, 34f, 38f, 5f), Slot.NECKLACE to floatArrayOf(30f, 14f, 14f, 8f),
    Slot.SCARF to floatArrayOf(36f, 16f, 22f, 7f), Slot.PIN to floatArrayOf(40f, 24f, 8f, 9f),
    Slot.BELT to floatArrayOf(30f, 47f, 30f, 6f), Slot.LEGS to floatArrayOf(30f, 66f, 34f, 2f),
    Slot.SOCKS to floatArrayOf(50f, 82f, 14f, 3f), Slot.FEET to floatArrayOf(60f, 88f, 28f, 6f),
    Slot.HANDS to floatArrayOf(86f, 56f, 10f, 9f), Slot.WRIST to floatArrayOf(86f, 66f, 10f, 9f),
    Slot.BAG to floatArrayOf(82f, 62f, 22f, 7f), Slot.EARS to floatArrayOf(14f, 16f, 8f, 9f),
)

@Composable
fun Collage(outfit: Outfit, byId: Map<String, Item>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    BoxWithConstraints(modifier.clipToBounds().background(Palette.soft)) {
        val w = maxWidth
        val h = maxHeight
        val bySlot = outfit.items.groupBy { it.slot }
        for (oi in outfit.items) {
            val item = byId[oi.itemId] ?: continue
            val photo = item.photos.firstOrNull()?.file ?: continue
            val p = oi.placement
            val (cx, cy, width, z) = if (p != null) {
                floatArrayOf(p.x.toFloat(), p.y.toFloat(), 40f * p.scale.toFloat(), p.z.toFloat())
            } else {
                val spot = SLOT_SPOTS[runCatching { Slot.valueOf(oi.slot) }.getOrNull()] ?: floatArrayOf(50f, 50f, 20f, 1f)
                val n = bySlot[oi.slot].orEmpty().sortedBy { it.order }.indexOf(oi)   // fan a stack out to the right
                floatArrayOf(spot[0] + 12f * n, spot[1] + 3f * n, spot[2], spot[3] + n)
            }
            val size = w * (width / 100f)
            Box(Modifier.offset(w * (cx / 100f) - size / 2, h * (cy / 100f) - size / 2).size(size).zIndex(z)) {
                AsyncImage(photoFile(context, photo), item.name, contentScale = ContentScale.Fit, modifier = Modifier.size(size))
            }
        }
    }
}
