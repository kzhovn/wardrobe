package com.kzhovn.wardrobe.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Photo
import com.kzhovn.wardrobe.data.PhotoEdits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The edits a photo starts with: its own, else a fresh photo gets the full treatment and an imported one stays as is. */
fun Photo.startingEdits() = edits ?: if (removeBackground) PhotoEdits() else PhotoEdits(background = false, straighten = false)

/**
 * Adjust photo: each step a switch over the original (which is always kept), before/after, undo, Revert to
 * original. Erase: tap a subject to remove it (a dress form), or paint with the brush and restore brush.
 */
@Composable
fun PhotoEditor(photo: Photo, onDone: (Photo, List<Colour>) -> Unit, onCancel: () -> Unit, extra: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val original = photo.original ?: photo.file
    var edits by remember { mutableStateOf(photo.startingEdits()) }
    var prepared by remember { mutableStateOf<PhotoPipeline.Prepared?>(null) }
    // The brush mask lives in memory while editing; it's written out on Done.
    var brush by remember { mutableStateOf<Bitmap?>(null) }
    var brushChanged by remember { mutableStateOf(false) }
    val undo = remember { mutableStateListOf<Pair<PhotoEdits, Bitmap?>>() }
    var shown by remember { mutableStateOf<Bitmap?>(null) }
    var before by remember { mutableStateOf(false) }
    var erasing by remember { mutableStateOf(false) }
    var tool by remember { mutableIntStateOf(0) }   // 0 tap a subject, 1 brush, 2 restore brush
    var size by remember { mutableFloatStateOf(40f) }
    var saving by remember { mutableStateOf(false) }
    var redraw by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(original) {
        prepared = PhotoPipeline.prepare(context, original)
        brush = withContext(Dispatchers.IO) { PhotoPipeline.loadBrush(context, edits.brush) }
    }
    LaunchedEffect(prepared, edits, erasing, redraw) {
        val p = prepared ?: return@LaunchedEffect
        shown = withContext(Dispatchers.Default) { PhotoPipeline.render(p, edits, brush, forErase = erasing) }
    }
    fun change(new: PhotoEdits, copyBrush: Boolean = false) {
        undo += edits to (if (copyBrush) brush?.copy(Bitmap.Config.ARGB_8888, true) else null)
        if (undo.size > 12) undo.removeAt(0)
        edits = new
    }
    fun brushFor(p: PhotoPipeline.Prepared) = brush ?: Bitmap.createBitmap(p.src.width, p.src.height, Bitmap.Config.ARGB_8888).also { brush = it }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("↺", fontSize = 20.sp, color = if (undo.isEmpty()) Palette.rule else Palette.accent,
                modifier = Modifier.clickable(enabled = undo.isNotEmpty()) {
                    val (e, b) = undo.removeAt(undo.lastIndex)
                    if (b != null) { brush = b; brushChanged = true }
                    edits = e; redraw++
                }.padding(end = 14.dp))
            Text(if (erasing) "ERASE" else "ADJUST PHOTO", style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            if (!erasing) Text("CANCEL", style = Label.copy(fontSize = 12.sp, color = Palette.mute),
                modifier = Modifier.clickable(onClick = onCancel).padding(8.dp))
            Text("DONE", style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clickable(enabled = !saving) {
                    if (erasing) { erasing = false; return@clickable }
                    saving = true
                    scope.launch {
                        val brushFile = if (brushChanged) brush?.let { PhotoPipeline.saveBitmap(context, it) } else edits.brush
                        runCatching { PhotoPipeline.process(context, original, edits.copy(brush = brushFile)) }
                            .onSuccess { (p, colours) -> onDone(p, colours) }
                            .onFailure { problem = it.message; saving = false }
                    }
                }.padding(8.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).background(Palette.soft)) {
            val p = prepared
            val bmp = shown
            if (before && !erasing) AsyncImage(photoFile(context, original), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else if (bmp != null) {
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                if (erasing && p != null) {
                    // Where the photo sits in the box (fitted), to map a finger to the photo's pixels.
                    val bw = constraints.maxWidth.toFloat(); val bh = constraints.maxHeight.toFloat()
                    val s = minOf(bw / bmp.width, bh / bmp.height)
                    val ox = (bw - bmp.width * s) / 2; val oy = (bh - bmp.height * s) / 2
                    fun toPhoto(o: Offset) = Offset((o.x - ox) / s, (o.y - oy) / s)
                    val stroke = remember { mutableStateListOf<Offset>() }
                    Canvas(Modifier.fillMaxSize()
                        .pointerInput(tool) {
                            if (tool == 0) detectTapGestures { at ->
                                val q = toPhoto(at)
                                val k = p.subjects.indexOfFirst { sub ->
                                    val x = q.x.toInt() - sub.x; val y = q.y.toInt() - sub.y
                                    x in 0 until sub.w && y in 0 until sub.h && sub.mask[y * sub.w + x] > 0.5f
                                }
                                if (k >= 0) change(edits.copy(erased = if (k in edits.erased) edits.erased - k else edits.erased + k))
                            }
                        }
                        .pointerInput(tool, size) {
                            if (tool != 0) detectDragGestures(
                                onDragStart = { stroke.clear(); stroke += it },
                                onDrag = { c, _ -> stroke += c.position },
                                onDragEnd = {
                                    change(edits, copyBrush = true)
                                    val canvas = Canvas(brushFor(p))
                                    val paint = Paint().apply {
                                        strokeWidth = size / s; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                                        color = android.graphics.Color.WHITE; isAntiAlias = true
                                        if (tool == 2) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                                    }
                                    val path = android.graphics.Path()
                                    stroke.map(::toPhoto).forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
                                    if (stroke.size == 1) path.lineTo(toPhoto(stroke[0]).x + 0.1f, toPhoto(stroke[0]).y)
                                    canvas.drawPath(path, paint)
                                    brushChanged = true; stroke.clear(); redraw++
                                })
                        }) {
                        for (i in 1 until stroke.size) drawLine(if (tool == 2) Palette.accent else Color.Red.copy(alpha = 0.5f), stroke[i - 1], stroke[i], size, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
            if (bmp == null || saving) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Palette.accent)
        }
        Column(Modifier.padding(16.dp, 8.dp)) {
            problem?.let { Text(it, color = Palette.amber, fontSize = 13.sp) }
            if (erasing) {
                Chips {
                    listOf("Tap to remove", "Brush", "Restore brush").forEachIndexed { i, t -> Chip(t, selected = tool == i) { tool = i } }
                }
                if (tool == 0) Muted(if ((prepared?.subjects?.size ?: 0) > 1) "Tap something to remove it; tap again to bring it back." else "Only one thing found here: use the brush.")
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SIZE", style = Label, modifier = Modifier.padding(end = 12.dp))
                    Slider(size, { size = it }, valueRange = 10f..120f, modifier = Modifier.weight(1f))
                }
            } else {
                Chips { Chip("Before", selected = before) { before = true }; Chip("After", selected = !before) { before = false } }
                val noModel = prepared != null && prepared?.foreground == null
                Toggle(if (noModel) "Remove background (still downloading)" else "Remove background", edits.background) { change(edits.copy(background = it)) }
                Row(Modifier.fillMaxWidth().clickable { erasing = true; before = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Erase", fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                    Muted(listOfNotNull(edits.erased.size.takeIf { it > 0 }?.let { "$it removed" }, "brush".takeIf { brush != null && (brushChanged || edits.brush != null) }).joinToString(" · ") + "  ›")
                }
                HorizontalDivider(color = Palette.rule)
                Toggle("Straighten", edits.straighten) { change(edits.copy(straighten = it)) }
                Toggle("Brighten & white balance", edits.brighten) { change(edits.copy(brighten = it)) }
                TextAction("Revert to original") {
                    change(PhotoEdits(background = false, straighten = false, brighten = false), copyBrush = true); brush = null; brushChanged = true
                }
                Muted("The original is always kept.")
                extra()
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Palette.accent))
    }
    HorizontalDivider(color = Palette.rule)
}

/** An item's main photo: adjust it, or take or pick one (a new original) when it has none or you want another. */
@Composable
fun ItemPhotoScreen(item: com.kzhovn.wardrobe.data.Item, onSave: (com.kzhovn.wardrobe.data.Item) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var fresh by remember { mutableStateOf<String?>(null) }
    var camera by remember { mutableStateOf(false) }
    val gallery = rememberGallery { fresh = it.first() }
    val current = fresh?.let { Photo(it, removeBackground = true) } ?: item.photos.firstOrNull()
    when {
        camera -> CameraScreen(single = true, onDone = { fresh = it.first(); camera = false }, onCancel = { camera = false })
        current == null -> Column(Modifier.fillMaxSize().background(Color.White).padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.name, fontSize = 18.sp); Muted("No photo yet.")
            TextAction("◉ Take a photo") { camera = true }
            TextAction("▦ From gallery") { gallery() }
            TextAction("Cancel", onBack)
        }
        else -> androidx.compose.runtime.key(current.file) {
            PhotoEditor(current, onDone = { p, colours ->
                // The old edited file goes; originals are always kept.
                item.photos.firstOrNull()?.let { old -> if (old.original != null && old.file != p.file) photoFile(context, old.file).delete() }
                onSave(item.copy(photos = listOf(p) + item.photos.drop(1), colours = item.colours.ifEmpty { colours }))
                onBack()
            }, onCancel = onBack, extra = {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextAction("New photo") { camera = true }; TextAction("From gallery") { gallery() }
                }
            })
        }
    }
}

/** Fill-in's photo row: remove the background in place (one tap), or open Adjust; add a photo when there's none. */
@Composable
fun PhotoRow(item: com.kzhovn.wardrobe.data.Item, onSave: (com.kzhovn.wardrobe.data.Item) -> Unit, onAdjust: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(item.id) { mutableStateOf<String?>(null) }
    val photo = item.photos.firstOrNull()
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            busy != null -> Muted(busy!!)
            photo == null -> TextAction("Add a photo", onAdjust)
            photo.removeBackground -> TextAction("Remove background") {
                busy = "Removing background…"
                scope.launch {
                    runCatching { PhotoPipeline.process(context, photo.original ?: photo.file, photo.startingEdits()) }
                        .onSuccess { (p, colours) ->
                            if (photo.original != null) photoFile(context, photo.file).delete()   // the old edit; originals stay
                            onSave(item.copy(photos = listOf(p) + item.photos.drop(1), colours = item.colours.ifEmpty { colours })); busy = null
                        }.onFailure { busy = it.message }
                }
            }
        }
        if (photo != null && busy == null) TextAction("Adjust", onAdjust)
    }
}
