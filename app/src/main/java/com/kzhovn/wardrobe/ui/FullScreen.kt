package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

/**
 * One logged outfit filling the screen; swipe for the one before or after, its items along the bottom. Adjust
 * places things by hand: tap a garment, drag, pinch to resize or rotate, forward/back, Auto layout, undo.
 */
@Composable
fun FullScreenCollage(
    wears: List<Wear>, start: Int, outfits: Map<String, Outfit>, byId: Map<String, Item>,
    onShowing: (Wear) -> Unit, onClose: () -> Unit, onEdit: (Outfit, LocalDate) -> Unit, onOpenItem: (Item) -> Unit,
    onSave: (Outfit) -> Unit,
) {
    val pager = rememberPagerState(start) { wears.size }
    val wear = wears.getOrNull(pager.currentPage) ?: return
    val saved = outfits[wear.outfitId] ?: return
    LaunchedEffect(wear) { onShowing(wear) }
    // Adjusting: a draft of the outfit, its undo stack, and the garment picked.
    var draft by remember { mutableStateOf<Outfit?>(null) }
    val undo = remember { mutableStateListOf<Outfit>() }
    var selected by remember { mutableStateOf<String?>(null) }
    var armed by remember { mutableStateOf(false) }
    // What the current page drew, for hit testing; not state, it's written while drawing.
    val last = remember { arrayOf(Triple(emptyList<Drawn>(), 1f, 1f)) }

    fun change(f: (Outfit) -> Outfit) {
        val d = draft ?: return
        undo += d
        draft = f(d)
    }
    // Hand placement works on placements: freeze what's drawn first if anything is still laid out automatically.
    fun placedDraft(d: Outfit) = if (d.items.any { it.placement == null }) last[0].let { (dr, w, h) -> d.placed(dr, w, h) } else d
    fun moveSelected(f: (com.kzhovn.wardrobe.data.Placement, Outfit) -> com.kzhovn.wardrobe.data.Placement) {
        val id = selected ?: return
        val d = placedDraft(draft ?: return)
        draft = d.copy(items = d.items.map { if (it.itemId == id && it.placement != null) it.copy(placement = f(it.placement, d)) else it })
    }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (draft == null) {
                Text("✕", color = Palette.mute, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClose).padding(end = 14.dp))
                Text(LocalDate.parse(wear.date).format(DAY).uppercase(), style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.weight(1f))
                Action("EDIT") { onEdit(saved, LocalDate.parse(wear.date)) }
                Action("ADJUST") { draft = saved; undo.clear(); selected = null }
            } else {
                Text("↺", fontSize = 20.sp, color = if (undo.isEmpty()) Palette.rule else Palette.accent,
                    modifier = Modifier.clickable(enabled = undo.isNotEmpty()) { draft = undo.removeAt(undo.lastIndex) }.padding(end = 14.dp))
                Text("ADJUSTING", style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.weight(1f))
                Action("DONE") { draft?.let { if (it != saved) onSave(it) }; draft = null; selected = null }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = draft == null, key = { wears[it].id }) { page ->
            val o = if (page == pager.currentPage && draft != null) draft!! else outfits[wears[page].outfitId] ?: return@HorizontalPager
            Collage(o, byId, Modifier.fillMaxSize().padding(horizontal = 12.dp)
                .then(if (draft != null && page == pager.currentPage) Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { at -> selected = last[0].first.filter { it.contains(at) }.maxByOrNull { it.z }?.item?.id }
                    }
                    .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); armed = true } }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            if (selected == null) return@detectTransformGestures
                            if (armed) { draft?.let { undo += it }; armed = false }
                            val (_, w, h) = last[0]
                            moveSelected { p, _ ->
                                p.copy(x = p.x + 100 * pan.x / w, y = p.y + 100 * pan.y / h, scale = p.scale * zoom, rotate = p.rotate + rotation)
                            }
                        }
                    } else Modifier),
                selected = selected.takeIf { draft != null && page == pager.currentPage },
                onLaidOut = { d, w, h -> if (page == pager.currentPage) last[0] = Triple(d, w, h) })
        }
        if (draft != null) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Action("⇡ FORWARD", enabled = selected != null) {
                    change { it }; moveSelected { p, d -> p.copy(z = (d.items.maxOf { it.placement?.z ?: 0 }) + 1) }
                }
                Action("⇣ BACK", enabled = selected != null) {
                    change { it }; moveSelected { p, d -> p.copy(z = (d.items.minOf { it.placement?.z ?: 0 }) - 1) }
                }
                Action("⟲ AUTO LAYOUT") { change { d -> d.copy(items = d.items.map { it.copy(placement = null) }) } }
            }
        } else {
            LazyRow(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(saved.items.mapNotNull { byId[it.itemId] }, key = { it.id }) { item ->
                    ItemPhoto(item, Modifier.size(64.dp).clickable { onOpenItem(item) })
                }
            }
        }
    }
}

@Composable
private fun Action(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    Text(text, style = Label.copy(fontSize = 12.sp, color = if (enabled) Palette.accent else Palette.rule, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp))
