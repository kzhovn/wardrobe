package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Shop
import com.kzhovn.wardrobe.model.Search
import com.kzhovn.wardrobe.model.Slot
import com.kzhovn.wardrobe.model.Types
import com.kzhovn.wardrobe.model.add
import com.kzhovn.wardrobe.model.coversLegs
import com.kzhovn.wardrobe.model.hasOpenSlot
import com.kzhovn.wardrobe.model.inSlot
import com.kzhovn.wardrobe.model.move
import com.kzhovn.wardrobe.model.remove
import com.kzhovn.wardrobe.model.replace
import com.kzhovn.wardrobe.model.retired
import com.kzhovn.wardrobe.model.slotFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MAIN_ROWS = listOf(Slot.TORSO_BASE, Slot.TORSO_MID, Slot.TORSO_OUTER, Slot.LEGS, Slot.FEET)
private val ACCESSORY_ROWS = listOf(Slot.SOCKS, Slot.NECKLACE, Slot.SCARF, Slot.PIN, Slot.HANDS, Slot.WRIST,
    Slot.EARS, Slot.HEAD, Slot.BELT, Slot.BAG)
private val SLOT_LABELS = mapOf(Slot.TORSO_BASE to "base", Slot.TORSO_MID to "mid", Slot.TORSO_OUTER to "outer",
    Slot.LEGS to "Legs", Slot.FEET to "Feet", Slot.SOCKS to "Socks", Slot.NECKLACE to "Necklace", Slot.SCARF to "Scarf",
    Slot.PIN to "Pin", Slot.HANDS to "Hands", Slot.WRIST to "Wrist", Slot.EARS to "Ears", Slot.HEAD to "Head",
    Slot.BELT to "Belt", Slot.BAG to "Bag")

/** What the picker is for: one slot, replacing an item (or adding alongside it), or "+ Add item". */
private sealed interface Picking {
    data class ForSlot(val slot: Slot) : Picking
    data class Replacing(val itemId: String) : Picking
    data object Anything : Picking
}

/** Making a new item from the picker, for [slot] (or wherever it fits): the menu, the camera, then its review. */
private sealed interface Creating {
    val slot: Slot?
    data class Menu(override val slot: Slot?) : Creating
    data class Camera(override val slot: Slot?) : Creating
    data class Review(override val slot: Slot?, val photo: String?, val typed: String?) : Creating
}

/** Edits a draft; nothing is saved until Save, ✕ throws it away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutfitEditorScreen(
    initial: Outfit, date: LocalDate, items: List<Item>, groups: List<Group>, shops: List<Shop>,
    onSave: (Outfit) -> Unit, onCancel: () -> Unit, onSaveItem: (Item) -> Unit, onSaveShop: (Shop) -> Unit,
    onFullScreen: ((Outfit) -> Unit)?,
) {
    var outfit by remember { mutableStateOf(initial) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    var creating by remember { mutableStateOf<Creating?>(null) }
    // Placing by hand on the collage: the garment picked, and the outfit as it was before each move.
    var selected by remember { mutableStateOf<String?>(null) }
    val undo = remember { mutableStateListOf<Outfit>() }
    when (val c = creating) {
        is Creating.Camera -> {
            CameraScreen(single = true, onDone = { creating = Creating.Review(c.slot, it.first(), null) }, onCancel = { creating = null })
            return
        }
        is Creating.Review -> {
            ReviewScreen(c.photo, c.typed, 0, 1, items, groups, shops,
                onSave = { item -> onSaveItem(item); outfit = outfit.add(item, c.slot ?: outfit.slotFor(item)) },
                onSaveShop = onSaveShop, onNext = { creating = null }, onCancel = { creating = null })
            return
        }
        is Creating.Menu -> AddMenu(onCamera = { creating = Creating.Camera(c.slot) },
            onGallery = { creating = Creating.Review(c.slot, it.first(), null) },
            onName = { creating = Creating.Review(c.slot, null, it) }, onDismiss = { creating = null })
        null -> {}
    }
    var accessoriesOpen by remember { mutableStateOf(initial.items.any { Slot.valueOf(it.slot) in ACCESSORY_ROWS }) }
    val byId = remember(items) { items.associateBy { it.id } }
    // Drag to move: where each row is on screen, and the item being dragged.
    val rowBounds = remember { mutableStateMapOf<Slot, Rect>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(Modifier.fillMaxSize().background(Color.White).onGloballyPositioned { screenOrigin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✕", color = Palette.mute, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onCancel).padding(end = 14.dp))
                Text(date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)).uppercase(),
                    style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.weight(1f))
                if (undo.isNotEmpty()) Text("↺", fontSize = 20.sp, color = Palette.accent,
                    modifier = Modifier.clickable { outfit = undo.removeAt(undo.lastIndex) }.padding(horizontal = 10.dp))
                // Full screen (and Adjust) work on the saved outfit, so this saves first.
                if (onFullScreen != null && outfit.items.isNotEmpty()) Text("⤢ FULL", style = Label.copy(fontSize = 12.sp, color = Palette.accent),
                    modifier = Modifier.clickable { onFullScreen(outfit) }.padding(6.dp, 6.dp, 14.dp, 6.dp))
                Text("SAVE", style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable { onSave(outfit) }.padding(6.dp))
            }
            AdjustableCollage(outfit, byId, selected, { selected = it }, { o, step -> if (step) undo += outfit; outfit = o },
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(1.35f)
                    .clip(RoundedCornerShape(10.dp)).border(1.dp, Palette.rule, RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), enabled = dragging == null).padding(top = 8.dp, bottom = 80.dp)) {
                HorizontalDivider(color = Palette.rule)
                val rows = MAIN_ROWS + if (accessoriesOpen) ACCESSORY_ROWS else emptyList()
                for (slot in rows) {
                    if (slot == ACCESSORY_ROWS.first()) AccessoriesHeader(outfit, byId, open = true) { accessoriesOpen = false }
                    SlotRow(slot, outfit, byId, dragging, rowBounds, selected,
                        onPick = { picking = Picking.ForSlot(slot) }, onItem = { picking = Picking.Replacing(it) },
                        onDragStart = { id, at -> dragging = id; dragAt = at }, onDrag = { dragAt += it },
                        onDragEnd = {
                            val target = rowBounds.entries.firstOrNull { (s, r) -> s in rows && r.contains(dragAt) }?.key
                            dragging?.let { id -> if (target != null) outfit = outfit.move(id, target, byId) }
                            dragging = null
                        })
                }
                if (!accessoriesOpen) AccessoriesHeader(outfit, byId, open = false) { accessoriesOpen = true }
            }
        }
        Text("+ Add item", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Palette.accent).clickable { picking = Picking.Anything }.padding(13.dp))
        // The item under your finger while dragging.
        dragging?.let(byId::get)?.let { item ->
            Box(Modifier.zIndex(10f).graphicsLayer { translationX = dragAt.x - screenOrigin.x - 30.dp.toPx(); translationY = dragAt.y - screenOrigin.y - 30.dp.toPx() }) {
                ItemPhoto(item, Modifier.size(60.dp).border(1.dp, Palette.accent, RoundedCornerShape(10.dp)))
            }
        }
    }

    picking?.let { p ->
        ModalBottomSheet(onDismissRequest = { picking = null }, containerColor = Color.White,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Picker(p, outfit, items, groups, byId,
                onNew = {
                    val slot = (p as? Picking.ForSlot)?.slot ?: (p as? Picking.Replacing)?.let { r -> Slot.valueOf(outfit.items.first { it.itemId == r.itemId }.slot) }
                    picking = null; creating = Creating.Menu(slot)
                },
                onChoose = { item, alongside ->
                    outfit = when {
                        p is Picking.ForSlot -> outfit.add(item, p.slot)
                        p is Picking.Replacing && !alongside -> outfit.replace(p.itemId, item)
                        p is Picking.Replacing -> outfit.add(item, Slot.valueOf(outfit.items.first { it.itemId == p.itemId }.slot))
                        else -> outfit.add(item)
                    }
                    picking = null
                },
                onRemove = { id -> outfit = outfit.remove(id); picking = null },
                onStyle = { id, styling -> outfit = outfit.copy(items = outfit.items.map { if (it.itemId == id) it.copy(styling = styling) else it }) })
        }
    }
}

@Composable
private fun AccessoriesHeader(outfit: Outfit, byId: Map<String, Item>, open: Boolean, onToggle: () -> Unit) {
    val acc = outfit.items.filter { Slot.valueOf(it.slot) in ACCESSORY_ROWS }.mapNotNull { byId[it.itemId] }
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${if (open) "▾" else "▸"} ACCESSORIES", style = Label.copy(fontSize = 11.sp, color = Palette.ink, fontWeight = FontWeight.Medium))
            Spacer(Modifier.weight(1f))
            if (!open) {
                if (acc.isEmpty()) Text("NONE", style = Label)
                else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { acc.take(6).forEach { ItemPhoto(it, Modifier.size(28.dp)) } }
            }
        }
        HorizontalDivider(color = Palette.rule)
    }
}

@Composable
private fun SlotRow(
    slot: Slot, outfit: Outfit, byId: Map<String, Item>, dragging: String?, rowBounds: MutableMap<Slot, Rect>, selected: String?,
    onPick: () -> Unit, onItem: (String) -> Unit,
    onDragStart: (String, Offset) -> Unit, onDrag: (Offset) -> Unit, onDragEnd: () -> Unit,
) {
    val here = outfit.inSlot(slot)
    // A dress shows faded in Legs: it covers them, but leggings can still go underneath.
    val ghosts = if (slot == Slot.LEGS) outfit.inSlot(Slot.TORSO_BASE).mapNotNull { byId[it.itemId] }.filter { Types[it.type]?.wholeBody == true } else emptyList()
    val isTarget = dragging != null
    Column {
        Row(Modifier.fillMaxWidth().onGloballyPositioned { rowBounds[slot] = it.boundsInRoot() }
            .background(if (isTarget) Palette.soft else Color.Transparent)
            .clickable(onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (slot in listOf(Slot.TORSO_BASE, Slot.TORSO_MID, Slot.TORSO_OUTER)) {
                    Text("TORSO", style = Label); Text(SLOT_LABELS.getValue(slot), style = Label.copy(fontSize = 9.sp))
                } else Text(SLOT_LABELS.getValue(slot).uppercase(), style = Label)
            }
            Column(Modifier.weight(1f).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (here.isEmpty() && ghosts.isEmpty()) PlusBox(onPick)
                here.forEach { oi ->
                    val item = byId[oi.itemId] ?: return@forEach
                    var origin by remember { mutableStateOf(Offset.Zero) }
                    // The garment picked on the collage lights up its row.
                    Row(Modifier.alpha(if (dragging == item.id) 0.3f else 1f)
                        .background(if (selected == item.id) Palette.accent.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(8.dp))
                        .onGloballyPositioned { origin = it.positionInRoot() }
                        .pointerInput(item.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { onDragStart(item.id, origin + it) },
                                onDrag = { change, amount -> change.consume(); onDrag(amount) },
                                onDragEnd = onDragEnd, onDragCancel = onDragEnd)
                        }
                        .clickable { onItem(item.id) }, verticalAlignment = Alignment.CenterVertically) {
                        ItemPhoto(item, Modifier.size(40.dp))
                        Text(item.name, fontSize = 13.5.sp, modifier = Modifier.padding(start = 10.dp))
                        // ⇄ n: how many others could stand in for it.
                        val n = com.kzhovn.wardrobe.model.likeThis(item, byId.values.toList()).size
                        if (n > 0) Text("  ⇄ $n", style = Label.copy(color = Palette.accent))
                    }
                }
                ghosts.forEach { item ->
                    Row(Modifier.alpha(0.35f), verticalAlignment = Alignment.CenterVertically) {
                        ItemPhoto(item, Modifier.size(40.dp)); Text(item.name, fontSize = 13.5.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
        HorizontalDivider(color = Palette.rule)
    }
}

/**
 * Picking an item: search, group chips (Main first), then a grid. For a slot, the items that can go there; for
 * replacing, a toggle to add alongside instead; for "+ Add item", items with an open slot first.
 */
@Composable
private fun Picker(
    picking: Picking, outfit: Outfit, items: List<Item>, groups: List<Group>, byId: Map<String, Item>,
    onChoose: (Item, Boolean) -> Unit, onRemove: (String) -> Unit, onStyle: (String, Map<String, String>) -> Unit,
    onNew: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(groups.firstOrNull()?.name) }
    var alongside by remember { mutableStateOf(false) }
    val search = remember(query) { Search(query) }
    val taken = outfit.items.map { it.itemId }.toSet()
    val candidates = items.filter { !it.retired && it.id !in taken && (group == null || group in it.groups) && search.matches(it) }
    val forSlot = (picking as? Picking.ForSlot)?.slot
        ?: (picking as? Picking.Replacing)?.let { r -> Slot.valueOf(outfit.items.first { it.itemId == r.itemId }.slot) }
    // The ones you've marked as able to stand in for the item being replaced come first.
    val like = (picking as? Picking.Replacing)?.let { r -> byId[r.itemId] }?.takeIf { query.isEmpty() }
        ?.let { old -> com.kzhovn.wardrobe.model.likeThis(old, candidates).toSet() }.orEmpty()
    val (first, rest) = when {
        // A slot only ever offers what can go there, searching or not.
        forSlot != null -> candidates.filter { forSlot in (Types[it.type]?.slots ?: emptyList()) } to emptyList()
        picking == Picking.Anything -> candidates.partition { outfit.hasOpenSlot(it) }
        else -> candidates to emptyList()
    }

    // Replacing leaves the collage showing above, so styling shows live.
    Column(Modifier.padding(horizontal = 14.dp).fillMaxHeight(if (picking is Picking.Replacing) 0.6f else 0.85f)) {
        (picking as? Picking.Replacing)?.let { r ->
            val old = byId[r.itemId]
            Styling(outfit, r.itemId, byId) { onStyle(r.itemId, it) }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Palette.fill).padding(3.dp)) {
                listOf(false, true).forEach { a ->
                    Text(if (a) "Add alongside" else "Replace ${old?.name ?: ""}", fontSize = 12.5.sp, maxLines = 1, textAlign = TextAlign.Center,
                        color = if (alongside == a) Palette.ink else Palette.mute,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (alongside == a) Color.White else Color.Transparent)
                            .clickable { alongside = a }.padding(vertical = 7.dp))
                }
            }
            TextAction("Remove ${old?.name ?: "it"} from the outfit") { onRemove(r.itemId) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Palette.fill).padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (query.isEmpty()) Text("search", color = Palette.mute, fontSize = 13.5.sp)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth())
            }
            Text("+ NEW", style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clickable(onClick = onNew).padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Chips {
            groups.forEach { g -> Chip(g.name, selected = group == g.name) { group = g.name } }
            Chip("All", selected = group == null) { group = null }
        }
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (like.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text("⇄ LIKE THIS", style = Label) }
                items(like.toList(), key = { "l" + it.id }) { PickTile(it) { onChoose(it, alongside) } }
                item(span = { GridItemSpan(maxLineSpan) }) { Text("EVERYTHING ELSE", style = Label, modifier = Modifier.padding(top = 10.dp)) }
            }
            items(first.filter { it !in like }, key = { it.id }) { PickTile(it) { onChoose(it, alongside) } }
            if (rest.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text("SLOT ALREADY FILLED", style = Label, modifier = Modifier.padding(top = 10.dp)) }
            items(rest, key = { "r" + it.id }) { Box(Modifier.alpha(0.45f)) { PickTile(it) { onChoose(it, alongside) } } }
        }
    }
}

@Composable
private fun PickTile(item: Item, onClick: () -> Unit) = Column(Modifier.clickable(onClick = onClick)) {
    ItemPhoto(item, Modifier.fillMaxWidth().aspectRatio(1f))
    Text(item.name, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
}


/**
 * How an item is worn, for the collage: pants or skirt tucked, a layer buttoned, a scarf as a shawl, a pin on
 * which item. Only what applies to this item shows; nothing is required.
 */
@Composable
private fun Styling(outfit: Outfit, itemId: String, byId: Map<String, Item>, onChange: (Map<String, String>) -> Unit) {
    val oi = outfit.items.first { it.itemId == itemId }
    val item = byId[itemId] ?: return
    val slot = Slot.valueOf(oi.slot)
    @Composable fun choice(label: String, key: String, options: List<Pair<String?, String>>) = FieldRow(label) {
        Chips { options.forEach { (value, text) -> Chip(text, selected = oi.styling[key] == value) { onChange(if (value == null) oi.styling - key else oi.styling + (key to value)) } } }
    }
    when {
        slot == Slot.LEGS && item.type != "socks_tights" -> {
            val overDress = outfit.coversLegs(byId)
            val mid = outfit.inSlot(Slot.TORSO_MID).any { byId[it.itemId]?.type !in setOf("jackets", "scarves") }
            if (overDress) choice("Worn", "tuck", listOf(null to "Under", "1" to "Over the top"))
            else choice("Tucked", "tuck", listOf(null to "No", "1" to "Into top") + if (mid) listOf("2" to "Into top + mid") else emptyList())
        }
        Types[item.type]?.front == true && slot != Slot.TORSO_BASE && item.front != "open" ->
            choice("Front", "worn", listOf(null to "Open", "buttoned" to "Buttoned"))
        item.type == "scarves" -> choice("Worn", "as", listOf(null to "Scarf", "shawl" to "Shawl"))
        slot == Slot.PIN -> {
            val hosts = outfit.items.filter { Slot.valueOf(it.slot) in MAIN_ROWS }.mapNotNull { byId[it.itemId] }
            if (hosts.isNotEmpty()) choice("Pin on", "on", listOf<Pair<String?, String>>(null to "Outermost") + hosts.map { it.id to it.name })
        }
    }
}
