package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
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
class Drawn(val item: Item, val photo: String?, val x: Float, val y: Float, val w: Float, val h: Float, val rotate: Float, val z: Float,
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

/**
 * Where hand placements sit in a collage: each is kept as a centre and a width (40% × scale) in a square frame,
 * and the outfit's garments are fitted into the box the way the automatic layout is (filling 90% of it), so a
 * placed outfit looks the same in any shape of box, and freezing an automatic one moves nothing. A pixel is
 * [ox] + [s] × the frame fraction.
 */
class Frame(val s: Float, val ox: Float, val oy: Float)

class Laid(val drawn: List<Drawn>, val frame: Frame)

fun drawn(outfit: Outfit, byId: Map<String, Item>, metrics: Map<String, Metrics>, width: Float, height: Float): Laid {
    val auto = fitToFrame(layoutOutfit(outfit, byId, metrics), width / height).associateBy { it.itemId }
    val placed = outfit.items.mapNotNull { it.placement }
    val frame = run {
        // The garments' outline in frame units (not their square boxes), as the automatic layout fits it.
        val boxes = outfit.items.mapNotNull { oi ->
            val p = oi.placement ?: return@mapNotNull null
            val side = 0.4f * p.scale.toFloat()
            garment(metrics[oi.itemId], side, side, true).translate(p.x.toFloat() / 100 - side / 2, p.y.toFloat() / 100 - side / 2)
        }
        if (boxes.isEmpty()) minOf(width, height).let { Frame(it, (width - it) / 2, (height - it) / 2) }
        else {
            val x0 = boxes.minOf { it.left }; val x1 = boxes.maxOf { it.right }
            val y0 = boxes.minOf { it.top }; val y1 = boxes.maxOf { it.bottom }
            val s = minOf(0.9f * width / (x1 - x0), 0.9f * height / (y1 - y0))
            Frame(s, (width - s * (x1 - x0)) / 2 - s * x0, (height - s * (y1 - y0)) / 2 - s * y0)
        }
    }
    return Laid(outfit.items.mapNotNull { oi ->
        val item = byId[oi.itemId] ?: return@mapNotNull null
        val photo = item.photos.firstOrNull()?.file   // none: drawn as its silhouette
        val p = oi.placement
        if (p != null) {
            val side = frame.s * 0.4f * p.scale.toFloat()
            Drawn(item, photo, frame.ox + frame.s * p.x.toFloat() / 100 - side / 2, frame.oy + frame.s * p.y.toFloat() / 100 - side / 2,
                side, side, p.rotate.toFloat(), p.z.toFloat(), true, garment(metrics[oi.itemId], side, side, true))
        } else {
            val r = auto[oi.itemId] ?: return@mapNotNull null
            val c = metrics.getValue(oi.itemId).crop
            val w = r.width * width / (c[2] - c[0]); val h = r.height * height / (c[3] - c[1])
            Drawn(item, photo, r.left * width - c[0] * w, r.top * height - c[1] * h, w, h, 0f, r.z, false, garment(metrics[oi.itemId], w, h, false))
        }
    }, frame)
}

/** Freezes the collage as drawn into placements, so Adjust can move things (z by drawing order). */
fun Outfit.placed(laid: Laid): Outfit {
    val f = laid.frame
    val rank = laid.drawn.sortedBy { it.z }.withIndex().associate { (i, d) -> d.item.id to i }
    return copy(items = items.map { oi ->
        val d = laid.drawn.firstOrNull { it.item.id == oi.itemId } ?: return@map oi
        oi.copy(placement = Placement(100.0 * (d.x + d.w / 2 - f.ox) / f.s, 100.0 * (d.y + d.h / 2 - f.oy) / f.s,
            (maxOf(d.w, d.h) / (0.4f * f.s)).toDouble(), d.rotate.toDouble(), rank.getValue(d.item.id)))
    })
}

@Composable
fun Collage(outfit: Outfit, byId: Map<String, Item>, modifier: Modifier = Modifier, selected: String? = null,
            onLaidOut: ((Laid) -> Unit)? = null) {
    val context = LocalContext.current
    val metrics = PhotoMetrics.of(outfit.items.mapNotNull { byId[it.itemId] })
    BoxWithConstraints(modifier.clipToBounds().background(Palette.soft)) {
        val density = LocalDensity.current
        val wPx = constraints.maxWidth.toFloat(); val hPx = constraints.maxHeight.toFloat()
        if (wPx <= 0 || hPx <= 0) return@BoxWithConstraints
        val laid = remember(outfit, byId, metrics, wPx, hPx) { drawn(outfit, byId, metrics, wPx, hPx) }
        onLaidOut?.invoke(laid)
        for (d in laid.drawn) with(density) {
            Box(Modifier.offset(d.x.toDp(), d.y.toDp()).size(d.w.toDp(), d.h.toDp()).zIndex(d.z)
                .graphicsLayer { rotationZ = d.rotate }
                .then(if (d.item.id == selected) Modifier.drawWithContent {
                    drawContent()
                    drawRect(Palette.ink, d.garment.topLeft, d.garment.size, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                } else Modifier)) {
                if (d.photo != null) AsyncImage(photoFile(context, d.photo), d.item.name,
                    contentScale = if (d.fit) ContentScale.Fit else ContentScale.FillBounds, modifier = Modifier.size(d.w.toDp(), d.h.toDp()))
                else Silhouette(d.item, Modifier.size(d.w.toDp(), d.h.toDp()))
            }
        }
    }
}

/**
 * A collage you place things on by hand (mockup 44, 2A): tap a garment to pick it (dotted outline, a small toolbar
 * under it), drag and pinch it, tap empty space to let go. [onChange] gets the new outfit and whether it starts a
 * new undo step (the first move of each gesture, or a toolbar tap).
 */
@Composable
fun AdjustableCollage(
    outfit: Outfit, byId: Map<String, Item>, selected: String?, onSelect: (String?) -> Unit,
    onChange: (Outfit, Boolean) -> Unit, modifier: Modifier = Modifier,
) {
    var laid by remember { mutableStateOf<Laid?>(null) }
    var armed by remember { mutableStateOf(false) }
    val now = rememberUpdatedState(outfit)
    val picked = rememberUpdatedState(selected)
    // Hand placement works on placements: what's still laid out automatically is frozen as drawn first.
    fun move(step: Boolean, f: (Placement, Outfit) -> Placement) {
        val id = picked.value ?: return
        val o = now.value.let { o -> if (o.items.any { it.placement == null }) laid?.let { o.placed(it) } ?: o else o }
        onChange(o.copy(items = o.items.map { if (it.itemId == id && it.placement != null) it.copy(placement = f(it.placement, o)) else it }), step)
    }
    BoxWithConstraints(modifier) {
        Collage(outfit, byId, Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { at -> onSelect(laid?.drawn.orEmpty().filter { it.contains(at) }.maxByOrNull { it.z }?.item?.id) } }
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); armed = true } }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    val s = laid?.frame?.s ?: return@detectTransformGestures
                    if (picked.value == null) return@detectTransformGestures
                    move(armed) { p, _ -> p.copy(x = p.x + 100 * pan.x / s, y = p.y + 100 * pan.y / s, scale = p.scale * zoom, rotate = p.rotate + rotation) }
                    armed = false
                }
            },
            selected = selected, onLaidOut = { if (laid !== it) laid = it })
        val d = laid?.drawn?.firstOrNull { it.item.id == selected }
        if (d != null) with(LocalDensity.current) {
            val g = d.garment.translate(d.x, d.y)
            val w = 210.dp.toPx()
            val x = (g.center.x - w / 2).coerceIn(0f, maxOf(0f, constraints.maxWidth - w))
            val y = minOf(g.bottom + 6.dp.toPx(), constraints.maxHeight - 40.dp.toPx())
            Row(Modifier.offset { IntOffset(x.toInt(), y.toInt()) }.zIndex(1000f).shadow(4.dp, RoundedCornerShape(10.dp))
                .background(Color.White, RoundedCornerShape(10.dp)).padding(2.dp)) {
                ToolbarButton("⇡") { move(true) { p, o -> p.copy(z = o.items.maxOf { it.placement?.z ?: 0 } + 1) } }
                ToolbarButton("⇣") { move(true) { p, o -> p.copy(z = o.items.minOf { it.placement?.z ?: 0 } - 1) } }
                ToolbarButton("⟲ AUTO") { onChange(outfit.copy(items = outfit.items.map { it.copy(placement = null) }), true); onSelect(null) }
                ToolbarButton("✕") { onSelect(null) }
            }
        }
    }
}

@Composable
private fun ToolbarButton(text: String, onClick: () -> Unit) =
    Text(text, style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp))
