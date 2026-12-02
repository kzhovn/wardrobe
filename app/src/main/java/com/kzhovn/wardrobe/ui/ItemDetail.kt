package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Material
import com.kzhovn.wardrobe.data.NOT_APPLICABLE
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Shop
import com.kzhovn.wardrobe.model.COLOUR_GROUPS
import com.kzhovn.wardrobe.model.COLOUR_GROUP_HEX
import com.kzhovn.wardrobe.model.DETAIL_CHOICES
import com.kzhovn.wardrobe.model.DETAIL_LABELS
import com.kzhovn.wardrobe.model.MATERIALS
import com.kzhovn.wardrobe.model.Missing
import com.kzhovn.wardrobe.model.PATTERNS
import com.kzhovn.wardrobe.model.POCKETS
import com.kzhovn.wardrobe.model.Section
import com.kzhovn.wardrobe.model.Types
import com.kzhovn.wardrobe.model.WHERE_KINDS
import com.kzhovn.wardrobe.model.formatWhen
import com.kzhovn.wardrobe.model.NONE
import com.kzhovn.wardrobe.model.effectiveLength
import com.kzhovn.wardrobe.model.missing
import com.kzhovn.wardrobe.model.parseWhen
import java.time.LocalDate

/** What the Worn tab needs, worked out from the outfit log. */
class Worn(val dates: List<String>, val outfits: List<Pair<String, Outfit>>, val with: List<Pair<Item, Int>>)

@Composable
fun ItemDetailScreen(
    item: Item, all: List<Item>, worn: Worn, groups: List<Group>, shops: List<Shop>,
    onSave: (Item) -> Unit, onSaveShop: (Shop) -> Unit, onOpen: (Item) -> Unit, onPhoto: () -> Unit,
    onSaveMany: (List<Item>) -> Unit, onBack: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Text("‹", color = Palette.mute, fontSize = 24.sp,
            modifier = Modifier.clickable(onClick = onBack).padding(start = 16.dp, top = 8.dp, end = 16.dp))
        Header(item, worn, onPhoto)
        TabRow(tab, containerColor = Color.White, contentColor = Palette.ink, modifier = Modifier.padding(horizontal = 14.dp),
            indicator = { TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(it[tab]), color = Palette.accent) },
            divider = { HorizontalDivider(color = Palette.rule) }) {
            listOf("DETAILS", "WORN", "PHOTOS").forEachIndexed { i, t ->
                Tab(tab == i, { tab = i }, text = { Text(t, style = Label.copy(fontSize = 11.sp, color = if (tab == i) Palette.ink else Palette.mute)) })
            }
        }
        // Each tab starts at its own top.
        androidx.compose.runtime.key(tab) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            when (tab) {
                0 -> Details(item, all, groups, shops, onSave, onSaveShop, timesWorn = worn.dates.size + item.extraWears, onSaveMany = onSaveMany)
                1 -> WornTab(worn, onOpen)
                else -> item.photos.forEach { p ->
                    ItemPhoto(item, Modifier.fillMaxWidth().aspectRatio(1f).padding(vertical = 8.dp), photo = p.file)
                }
            }
            Spacer(Modifier.height(40.dp))
        } }
    }
}

@Composable
private fun Header(item: Item, worn: Worn, onPhoto: () -> Unit) {
    val type = Types[item.type]
    Row(Modifier.padding(16.dp, 4.dp, 16.dp, 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.clickable(onClick = onPhoto), horizontalAlignment = Alignment.CenterHorizontally) {
            ItemPhoto(item, Modifier.size(100.dp))
            Text(if (item.photos.isEmpty()) "ADD PHOTO" else "ADJUST", style = Label.copy(fontSize = 10.sp, color = Palette.accent),
                modifier = Modifier.padding(top = 4.dp))
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(item.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Muted(listOfNotNull(type?.label, item.brand?.takeIf { it != NOT_APPLICABLE }).joinToString(" · "))
            val count = worn.dates.size + item.extraWears
            Text(buildString {
                append("$count worn")
                worn.dates.firstOrNull()?.let { append("   last ${formatWhen(it, null)?.substringBeforeLast(' ')}") }
            }, style = Label.copy(fontSize = 11.sp, color = Palette.ink), modifier = Modifier.padding(top = 6.dp))
            if (item.retiredOn != null) Text("RETIRED", style = Label.copy(color = Palette.amber), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private enum class Editing { NAME, TYPE, BRAND, COLOUR, MATERIAL_ADD, WHERE, WHERE_DETAIL, WHEN, PRICE, TAG, NOTES, SIZE, DETAIL_ADD, RETIRE, UNRETIRE }

@Composable
fun Details(item: Item, all: List<Item>, groups: List<Group>, shops: List<Shop>, onSave: (Item) -> Unit, onSaveShop: (Shop) -> Unit, only: Set<Missing>? = null,
            isNew: Boolean = false, onPhoto: () -> Unit = {}, timesWorn: Int = 0, onSaveMany: ((List<Item>) -> Unit)? = null) {
    val type = Types[item.type]
    val missing = item.missing()
    var editing by remember { mutableStateOf<Editing?>(null) }
    var editMaterial by remember { mutableStateOf<Material?>(null) }
    fun save(f: (Item) -> Item) = onSave(f(item))

    fun shows(m: Missing) = only == null || m in only
    val close = { editing = null }
    fun open(e: Editing) = { editing = e }
    if (only == null) {
        SectionTitle("About")
        TextRow("Name", editing == Editing.NAME, open(Editing.NAME), close, item.name, { v -> v?.let { n -> save { it.copy(name = n) } } }) { Text(item.name) }
        // A new item picks its type from the common ones right here.
        if (isNew) FieldRow("Type") {
            val common = all.groupingBy { it.type }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
            Chips {
                (listOfNotNull(type?.key) + common.filter { it != type?.key }).take(7).forEach { k ->
                    Chip(Types[k]?.label ?: k, selected = k == type?.key, missing = type == null) { save { it.copy(type = k) } }
                }
                Chip("Other…") { editing = Editing.TYPE }
            }
        } else FieldRow("Type", { editing = Editing.TYPE }) { Text(type?.label ?: item.type) }
    }
    if (shows(Missing.BRAND)) TextRow("Brand", editing == Editing.BRAND, open(Editing.BRAND), close, item.brand?.takeIf { it != NOT_APPLICABLE },
        { v -> save { it.copy(brand = v) } }, suggestions = ranked(emptyList(), all.mapNotNull { it.brand }.filter { it != NOT_APPLICABLE }),
        special = "N/A" to NOT_APPLICABLE) { if (item.brand == null) EmptyValue(false) else Text(item.brand) }
    if (shows(Missing.COLOUR)) FieldRow("Colour", { editing = Editing.COLOUR }) {
        if (item.colours.isEmpty()) EmptyValue(true)
        else Chips {
            item.colours.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Swatch(c.hex ?: COLOUR_GROUP_HEX[c.group], multi = c.group == com.kzhovn.wardrobe.model.MULTI); Text(" ${c.shade ?: c.group}", fontSize = 13.5.sp)
                }
            }
        }
    }
    val materialList = type?.materials ?: com.kzhovn.wardrobe.model.MaterialList.GARMENT
    if (only == null && materialList != com.kzhovn.wardrobe.model.MaterialList.JEWELLERY) FieldRow("Pattern") {
        SuggestField(listOfNotNull(item.pattern), ranked(PATTERNS, all.mapNotNull { it.pattern }),
            onSelectedTap = { save { it.copy(pattern = null) } }, onPick = { p -> save { it.copy(pattern = p) } })
    }
    if (shows(Missing.MATERIAL)) FieldRow("Material") {
        // Ranked among items using the same material list, so shoes suggest leather and jewellery metals.
        val inUse = all.filter { (Types[it.type]?.materials ?: com.kzhovn.wardrobe.model.MaterialList.GARMENT) == materialList }
            .flatMap { it.materials }.map { it.name }.filter { it != NOT_APPLICABLE }
        SuggestField(item.materials.map { it.name }, ranked(MATERIALS.getValue(materialList), inUse),
            multi = true, special = NOT_APPLICABLE,
            label = { n -> item.materials.first { it.name == n }.let { m -> m.name + (m.percent?.let { " $it%" } ?: "") } },
            onSelectedTap = { n -> if (n == NOT_APPLICABLE) save { it.copy(materials = emptyList()) } else editMaterial = item.materials.first { it.name == n } },
            onPick = { n -> save { it.copy(materials = if (n == NOT_APPLICABLE) listOf(Material(n)) else it.materials.filterNot { m -> m.name == NOT_APPLICABLE } + parseMaterial(n)) } })
    }
    if (shows(Missing.LENGTH) && type != null && type.lengths.isNotEmpty()) FieldRow("Length") {
        val length = item.effectiveLength
        Chips { type.lengths.forEach { l ->
            Chip(l, selected = length == l, missing = Missing.LENGTH in missing) { save { it.copy(length = if (it.length == l) null else l) } }
        } }
    }
    if (only != null && Missing.PHOTO in only) FieldRow("Photo") { PhotoRow(item, onSave, onPhoto) }
    if (only == null && type?.pockets == true) FieldRow("Pockets") {
        Chips { POCKETS.forEach { p ->
            Chip(p.replaceFirstChar(Char::uppercase), selected = item.pockets == p) {
                save { it.copy(pockets = if (it.pockets == p) null else p) }
            }
        } }
    }

    if (only != null) { EditDialogs(item, editing, { editing = null }, editMaterial, { editMaterial = null }, shops, onSaveShop, ::save); return }

    SectionTitle("Origin")
    val shop = shops.firstOrNull { it.name == item.where }
    FieldRow("Where", { editing = Editing.WHERE }) {
        if (item.where == null) EmptyValue(false)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.where)
            if (shop != null) Text("  ${if (shop.secondhand) "secondhand" else "new"}", color = Palette.mute, fontSize = 11.sp)
        }
    }
    if (item.where != null) TextRow(if (shop != null) "Location" else "From", editing == Editing.WHERE_DETAIL, open(Editing.WHERE_DETAIL), close,
        item.whereDetail, { v ->
            save { it.copy(whereDetail = v) }
            if (v != null && shop != null && v !in shop.locations) onSaveShop(shop.copy(locations = shop.locations + v))
        }, suggestions = shop?.locations ?: ranked(emptyList(), all.filter { it.where == item.where }.mapNotNull { it.whereDetail })) {
        if (item.whereDetail == null) EmptyValue(false) else Text(item.whereDetail)
    }
    TextRow("When", editing == Editing.WHEN, open(Editing.WHEN), close, formatWhen(item.whenFrom, item.whenTo), { v ->
        val (f, t) = v?.let(::parseWhen) ?: (null to null)
        save { it.copy(whenFrom = f, whenTo = t) }
    }, special = "Today" to formatWhen(LocalDate.now().toString(), null)!!,
        check = { if (parseWhen(it) == null) "Try “Sep 2024”, “2024” or “2014–2018”." else null }) {
        formatWhen(item.whenFrom, item.whenTo)?.let { Text(it) } ?: EmptyValue(false)
    }
    TextRow("Price", editing == Editing.PRICE, open(Editing.PRICE), close, item.price?.let { "%.2f".format(it) },
        { v -> save { it.copy(price = v?.removePrefix("$")?.toDoubleOrNull()) } }, keyboard = KeyboardType.Decimal,
        check = { if (it.removePrefix("$").toDoubleOrNull() == null) "A number, like 27.50" else null }) {
        if (item.price == null) EmptyValue(false)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$%.2f".format(item.price))
            com.kzhovn.wardrobe.model.costPerWear(item.price, timesWorn)?.let { Text("  $%.2f per wear".format(it), color = Palette.mute, fontSize = 11.sp) }
        }
    }

    SectionTitle("In your wardrobe")
    FieldRow("Groups") {
        Chips { groups.forEach { g ->
            Chip(g.name, selected = g.name in item.groups) {
                save { it.copy(groups = if (g.name in it.groups) it.groups - g.name else it.groups + g.name) }
            }
        } }
    }
    FieldRow("Tags") {
        Chips {
            item.tags.forEach { t -> Chip("$t ✕") { save { it.copy(tags = it.tags - t) } } }
            Chip("+ add") { editing = Editing.TAG }
        }
    }
    if (editing == Editing.TAG) TextRow("Add tag", true, {}, close, null, { v -> v?.let { t -> save { it.copy(tags = (it.tags + t).distinct()) } } },
        suggestions = ranked(emptyList(), all.flatMap { it.tags }).filter { it !in item.tags }) {}
    // Interchangeable: picked by hand from items that can go in the same slot.
    if (onSaveMany != null) {
        var picking by remember { mutableStateOf(false) }
        FieldRow("Like this") {
            Chips {
                com.kzhovn.wardrobe.model.likeThis(item, all).forEach { o ->
                    Chip("⇄ ${o.name} ✕") { onSaveMany(com.kzhovn.wardrobe.model.leaveLikeThis(o, all)) }
                }
                Chip("+ add") { picking = true }
            }
        }
        if (picking) ItemPickDialog("Can stand in for ${item.name}",
            all.filter { it.retiredOn == null && com.kzhovn.wardrobe.model.canSwap(item, it) && (item.swap == null || it.swap != item.swap) },
            { o -> onSaveMany(com.kzhovn.wardrobe.model.joinLikeThis(item, o, all) { java.util.UUID.randomUUID().toString() }); picking = false },
            { picking = false })
    }
    FieldRow("To do") { Chips { Chip(if (item.todo) "To do ✓" else "To do", selected = item.todo) { save { it.copy(todo = !it.todo) } } } }
    TextRow("Notes", editing == Editing.NOTES, open(Editing.NOTES), close, item.notes.ifEmpty { null }, { v -> save { it.copy(notes = v.orEmpty()) } },
        singleLine = false) { if (item.notes.isEmpty()) EmptyValue(false) else Text(item.notes) }

    // Other details and the rarely changed fields, folded until you want them.
    var moreOpen by remember { mutableStateOf(false) }
    Text("${if (moreOpen) "▾" else "▸"} MORE", style = Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink),
        modifier = Modifier.fillMaxWidth().clickable { moreOpen = !moreOpen }.padding(top = 16.dp, bottom = 6.dp))
    if (moreOpen) MoreFields(item, all, ::save, editing) { editing = it }
    if (!isNew) Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End) {
        if (item.retiredOn == null) TextAction("Retire…") { editing = Editing.RETIRE }
        else Column(horizontalAlignment = Alignment.End) {
            Muted("Retired ${formatWhen(item.retiredOn, null)}${item.retireReason?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""}")
            TextAction("Bring back") { editing = Editing.UNRETIRE }
        }
    }

    EditDialogs(item, editing, { editing = null }, editMaterial, { editMaterial = null }, shops, onSaveShop, ::save)
}

@Composable
private fun MoreFields(item: Item, all: List<Item>, save: ((Item) -> Item) -> Unit, editing: Editing?, onEdit: (Editing?) -> Unit) {
    val type = Types[item.type]
    fun setDetail(f: String, values: List<String>) = save { it.copy(details = (it.details + (f to values)).filterValues { l -> l.isNotEmpty() }) }
    for (f in type?.detailFields.orEmpty()) FieldRow(DETAIL_LABELS[f] ?: f) {
        val chosen = item.details[f].orEmpty()
        Chips { DETAIL_CHOICES.getValue(f).forEach { v -> Chip(v, selected = v in chosen) { setDetail(f, if (v in chosen) emptyList() else listOf(v)) } } }
    }
    FieldRow("Details") {
        val chosen = item.details["details"].orEmpty()
        SuggestField(chosen, ranked(DETAIL_CHOICES.getValue("details"), all.flatMap { it.details["details"].orEmpty() }.filter { it != NONE }),
            multi = true, special = NONE,
            onSelectedTap = { v -> setDetail("details", chosen - v) },
            onPick = { v -> setDetail("details", if (v == NONE) listOf(NONE) else (chosen - NONE + v).distinct()) })
    }
    if (type?.front == true) FieldRow("Front") {
        Chips { listOf("closes", "open").forEach { f ->
            Chip(f.replaceFirstChar(Char::uppercase), selected = (item.front ?: "closes") == f) { save { it.copy(front = if (f == "closes") null else f) } }
        } }
    }
    FieldRow("Weather") {
        Chips { listOf("cold", "hot").forEach { w ->
            Chip(w.replaceFirstChar(Char::uppercase), selected = item.weather == w) { save { it.copy(weather = if (it.weather == w) null else w) } }
        } }
    }
    TextRow("Size", editing == Editing.SIZE, { onEdit(Editing.SIZE) }, { onEdit(null) }, item.size, { v -> save { it.copy(size = v) } },
        suggestions = ranked(emptyList(), all.mapNotNull { it.size })) { if (item.size == null) EmptyValue(false) else Text(item.size) }
    item.extra.forEach { (k, v) ->
        FieldRow(k) { Row { Text(v, color = Palette.mute, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(" ✕", color = Palette.mute, modifier = Modifier.clickable { save { it.copy(extra = it.extra - k) } }) } }
    }
}

/** The editing dialogs for [Details]; [editing] / [editMaterial] say which one is open. */
@Composable
private fun EditDialogs(
    item: Item, editing: Editing?, onClose: () -> Unit, editMaterial: Material?, onCloseMaterial: () -> Unit,
    shops: List<Shop>, onSaveShop: (Shop) -> Unit, save: ((Item) -> Item) -> Unit,
) {
    val type = Types[item.type]
    val shop = shops.firstOrNull { it.name == item.where }
    val close = onClose
    when (editing) {
        Editing.TYPE -> PickDialog("Type", Section.entries.map { s -> s.label to Types.all.filter { it.section == s }.map { it.label } },
            type?.label, { label -> save { it.copy(type = Types.all.first { t -> t.label == label }.key) }; close() }, close)
        Editing.COLOUR -> ColourDialog(item.colours, { cs -> save { it.copy(colours = cs) } }, close)
        Editing.MATERIAL_ADD -> TextDialog("Add material", null, { v -> v?.let { m -> save { it.copy(materials = it.materials.filterNot { x -> x.name == NOT_APPLICABLE } + parseMaterial(m)) } }; close() }, close,
            hint = "e.g. “Cotton 55”", extra = MATERIALS.getValue(type?.materials ?: com.kzhovn.wardrobe.model.MaterialList.GARMENT)
                .filter { m -> item.materials.none { it.name == m } }.map { it to it })
        Editing.WHERE -> PickOrTypeDialog("Where", listOf("Shops" to shops.map { it.name }, "Or" to WHERE_KINDS), item.where,
            onPick = { v -> save { it.copy(where = v, whereDetail = if (v == it.where) it.whereDetail else null) }; close() },
            onNew = { name, secondhand -> onSaveShop(Shop(name, secondhand)); save { it.copy(where = name, whereDetail = null) }; close() },
            onClear = { save { it.copy(where = null, whereDetail = null) }; close() }, onDismiss = close)
        Editing.DETAIL_ADD -> TextDialog("Add detail", null, { v -> v?.let { d ->
            save { it.copy(details = it.details + ("details" to (it.details["details"].orEmpty() + d).distinct())) } }; close() }, close)
        Editing.RETIRE -> TextDialog("Retire: why?", null, { v ->
            save { it.copy(retiredOn = LocalDate.now().toString(), retireReason = v) }; close() }, close,
            hint = "Kept forever; search “retired” to see it again.", extra = listOf("Holes" to "holes", "Doesn't fit" to "doesn't fit", "Don't like it" to "don't like it"))
        Editing.UNRETIRE -> ConfirmDialog("Bring it back?", "It goes back into your wardrobe.", "Bring back",
            { save { it.copy(retiredOn = null, retireReason = null) }; close() }, close)
        else -> {}
    }
    editMaterial?.let { m ->
        TextDialog(m.name, m.percent?.toString(), { v ->
            save {
                it.copy(materials = if (v == REMOVE) it.materials - m
                    else it.materials.map { x -> if (x == m) x.copy(percent = v?.toIntOrNull()) else x })
            }
            onCloseMaterial()
        }, onCloseMaterial, keyboard = KeyboardType.Number, hint = "percent, optional", extra = listOf("Remove" to REMOVE))
    }
}

private const val REMOVE = "\u0000remove"

/** "Cotton 55" or "Cotton 55%" → Cotton at 55 %. */
private fun parseMaterial(text: String): Material {
    val m = Regex("""^(.*?)\s*(\d{1,3})\s*%?$""").find(text.trim())
    return if (m != null) Material(m.groupValues[1].trim(), m.groupValues[2].toInt()) else Material(text.trim())
}

@Composable
private fun ColourDialog(current: List<Colour>, onChange: (List<Colour>) -> Unit, onDismiss: () -> Unit) {
    var colours by remember { mutableStateOf(current) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onChange(colours); onDismiss() },
        title = { Text("Colours") },
        text = {
            Chips {
                COLOUR_GROUPS.forEach { g ->
                    val on = colours.any { it.group == g }
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Palette.accent else Palette.fill)
                        .clickable { colours = if (on) colours.filterNot { it.group == g } else colours + Colour(g) }
                        .padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Swatch(COLOUR_GROUP_HEX[g], multi = g == com.kzhovn.wardrobe.model.MULTI); Text(" $g", fontSize = 12.5.sp, color = if (on) Color.White else Palette.ink)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ onChange(colours); onDismiss() }) { Text("Done") } },
    )
}

/** Pick a shop or kind, or type a new shop (marked secondhand or new). */
@Composable
private fun PickOrTypeDialog(
    title: String, sections: List<Pair<String, List<String>>>, current: String?,
    onPick: (String) -> Unit, onNew: (String, Boolean) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var secondhand by remember { mutableStateOf(true) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                sections.forEach { (h, vs) -> SectionTitle(h); Chips { vs.forEach { v -> Chip(v, selected = v == current) { onPick(v) } } } }
                SectionTitle("New shop")
                androidx.compose.material3.OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Chips { Chip("Secondhand", selected = secondhand) { secondhand = true }; Chip("New", selected = !secondhand) { secondhand = false } }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ if (name.isNotBlank()) onNew(name.trim(), secondhand) else onDismiss() }) { Text("Save") } },
        dismissButton = { androidx.compose.material3.TextButton(onClear) { Text("Clear") } },
    )
}

@Composable
private fun WornTab(worn: Worn, onOpen: (Item) -> Unit) {
    if (worn.dates.isEmpty()) { Muted("Not in any logged outfit yet."); return }
    SectionTitle("By month")
    val byMonth = worn.dates.groupingBy { it.take(7) }.eachCount().toSortedMap().entries.toList().takeLast(12)
    val max = byMonth.maxOf { it.value }
    byMonth.forEach { (m, n) ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatWhen(m, null).orEmpty().uppercase(), style = Label, modifier = Modifier.width(70.dp))
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Palette.tile)) {
                Box(Modifier.fillMaxWidth(n.toFloat() / max).fillMaxHeight().background(Palette.accent))
            }
            Text(" $n", style = Label.copy(color = Palette.ink), modifier = Modifier.width(28.dp))
        }
    }
    if (worn.with.isNotEmpty()) {
        SectionTitle("Worn with")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            worn.with.take(4).forEach { (other, n) ->
                Column(Modifier.weight(1f).clickable { onOpen(other) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    ItemPhoto(other, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(other.name, fontSize = 10.5.sp, maxLines = 2, lineHeight = 12.sp)
                    Text("×$n", style = Label)
                }
            }
        }
    }
    SectionTitle("Outfits · ${worn.outfits.size}")
    worn.outfits.forEach { (date, _) -> Text(formatWhen(date, null).orEmpty(), modifier = Modifier.padding(vertical = 3.dp)) }
}
