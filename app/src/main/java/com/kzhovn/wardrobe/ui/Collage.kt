package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Placement
import com.kzhovn.wardrobe.model.Metrics
import com.kzhovn.wardrobe.model.fitToFrame
import com.kzhovn.wardrobe.model.layoutOutfit

/**
 * A photo as drawn in a collage, in pixels of the collage. An automatically placed photo is drawn so its garment
 * fills the layout's rect ([fit] false); a hand-placed one (a [Placement]) fits a square box, as imported.
 */
class Drawn(val item: Item, val photo: String, val x: Float, val y: Float, val w: Float, val h: Float, val rotate: Float, val z: Float,
            val fit: Boolean, val garment: Rect) {
    fun contains(p: Offset) = garment.translate(x, y).contains(p)
}

/** Where the garment is inside a photo drawn [w] × [h] (with [fit], letterboxed in it). */
private fun garment(m: Metrics?, w: Float, h: Float, fit: Boolean): Rect {
    val c = m?.crop ?: return Rect(0f, 0f, w, h)
    var iw = w; var ih = h
    if (fit) {
        val aspect = m.ar * (c[2] - c[0]) / (c[3] - c[1])   // the whole photo's height / width
        if (aspect > h / w) iw = h / aspect else ih = w * aspect
    }
    val ox = (w - iw) / 2; val oy = (h - ih) / 2
    return Rect(ox + c[0] * iw, oy + c[1] * ih, ox + c[2] * iw, oy + c[3] * ih)
}

fun drawn(outfit: Outfit, byId: Map<String, Item>, metrics: Map<String, Metrics>, width: Float, height: Float): List<Drawn> {
    val auto = fitToFrame(layoutOutfit(outfit, byId, metrics), width / height).associateBy { it.itemId }
    return outfit.items.mapNotNull { oi ->
        val item = byId[oi.itemId] ?: return@mapNotNull null
        val photo = item.photos.firstOrNull()?.file ?: return@mapNotNull null
        val p = oi.placement
        if (p != null) {
            val side = width * 0.4f * p.scale.toFloat()
            Drawn(item, photo, width * p.x.toFloat() / 100 - side / 2, height * p.y.toFloat() / 100 - side / 2, side, side, p.rotate.toFloat(), p.z.toFloat(), true,
                garment(metrics[oi.itemId], side, side, true))
        } else {
            val r = auto[oi.itemId] ?: return@mapNotNull null
            val c = metrics.getValue(oi.itemId).crop
            val w = r.width * width / (c[2] - c[0]); val h = r.height * height / (c[3] - c[1])
            Drawn(item, photo, r.left * width - c[0] * w, r.top * height - c[1] * h, w, h, 0f, r.z, false, garment(metrics[oi.itemId], w, h, false))
        }
    }
}

/** Freezes the collage as drawn into placements, so Adjust can move things (z by drawing order). */
fun Outfit.placed(drawn: List<Drawn>, width: Float, height: Float): Outfit {
    val rank = drawn.sortedBy { it.z }.withIndex().associate { (i, d) -> d.item.id to i }
    return copy(items = items.map { oi ->
        val d = drawn.firstOrNull { it.item.id == oi.itemId } ?: return@map oi
        oi.copy(placement = Placement(100.0 * (d.x + d.w / 2) / width, 100.0 * (d.y + d.h / 2) / height,
            (maxOf(d.w, d.h) / (0.4f * width)).toDouble(), d.rotate.toDouble(), rank.getValue(d.item.id)))
    })
}

@Composable
fun Collage(outfit: Outfit, byId: Map<String, Item>, modifier: Modifier = Modifier, selected: String? = null,
            onLaidOut: ((List<Drawn>, Float, Float) -> Unit)? = null) {
    val context = LocalContext.current
    val metrics = PhotoMetrics.of(outfit.items.mapNotNull { byId[it.itemId] })
    BoxWithConstraints(modifier.clipToBounds().background(Palette.soft)) {
        val density = LocalDensity.current
        val wPx = constraints.maxWidth.toFloat(); val hPx = constraints.maxHeight.toFloat()
        if (wPx <= 0 || hPx <= 0) return@BoxWithConstraints
        val all = remember(outfit, byId, metrics, wPx, hPx) { drawn(outfit, byId, metrics, wPx, hPx) }
        onLaidOut?.invoke(all, wPx, hPx)
        for (d in all) with(density) {
            Box(Modifier.offset(d.x.toDp(), d.y.toDp()).size(d.w.toDp(), d.h.toDp()).zIndex(d.z)
                .graphicsLayer { rotationZ = d.rotate }
                .then(if (d.item.id == selected) Modifier.drawWithContent {
                    drawContent()
                    drawRect(Palette.ink, d.garment.topLeft, d.garment.size, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                } else Modifier)) {
                AsyncImage(photoFile(context, d.photo), d.item.name,
                    contentScale = if (d.fit) ContentScale.Fit else ContentScale.FillBounds, modifier = Modifier.size(d.w.toDp(), d.h.toDp()))
            }
        }
    }
}
