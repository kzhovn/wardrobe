package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.model.Search
import com.kzhovn.wardrobe.model.Section
import com.kzhovn.wardrobe.model.Types
import com.kzhovn.wardrobe.model.missing
import com.kzhovn.wardrobe.model.optionalMissing

/** The type filter: everything, a whole section (its heading), or one type. */
sealed interface TypeFilter {
    val label: String
    fun matches(item: Item): Boolean

    data object All : TypeFilter {
        override val label = "All"
        override fun matches(item: Item) = true
    }

    data class OfSection(val section: Section) : TypeFilter {
        override val label = section.label
        override fun matches(item: Item) = Types[item.type]?.section == section
    }

    data class OfType(val key: String) : TypeFilter {
        override val label = Types[key]?.label ?: key
        override fun matches(item: Item) = item.type == key
    }
}

/** The list's search, group, type and scroll, kept while you go into an item and back. */
class ItemListState {
    var query by mutableStateOf("")
    var group by mutableStateOf<String?>("Main")
    var filter by mutableStateOf<TypeFilter>(TypeFilter.All)
    val grid = androidx.compose.foundation.lazy.grid.LazyGridState()
}

/** A few common types stay on screen next to the type chip. */
private val QUICK = listOf(TypeFilter.OfSection(Section.TOPS), TypeFilter.OfType("pants"),
    TypeFilter.OfSection(Section.DRESSES), TypeFilter.OfType("skirts"), TypeFilter.OfType("shoes"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(state: ItemListState, items: List<Item>, groups: List<Group>, onOpen: (Item) -> Unit, onFillIn: (List<Item>) -> Unit,
                   onAdd: () -> Unit, onLists: () -> Unit) {
    var query by state::query
    var group by state::group
    var filter by state::filter
    var groupMenu by remember { mutableStateOf(false) }
    var typeSheet by remember { mutableStateOf(false) }

    val search = remember(query) { Search(query) }
    val inGroup = items.filter { group == null || group in it.groups }
    val shown = inGroup.filter { filter.matches(it) && search.matches(it) }
    val incomplete = items.filter { it.retiredOn == null && it.missing().isNotEmpty() }
    // After the incomplete items, fill-in carries on with items missing only optional fields.
    val optional = items.filter { it.retiredOn == null && it.missing().isEmpty() && it.optionalMissing().isNotEmpty() }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ITEMS", style = Label.copy(fontSize = 15.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Text("  ${shown.size}", style = Label.copy(fontSize = 11.sp))
            Spacer(Modifier.weight(1f))
            if (incomplete.size + optional.size > 0) Text(
                if (incomplete.isEmpty()) "FILL IN" else "FILL IN · ${incomplete.size}",
                style = Label.copy(fontSize = 11.sp, color = if (incomplete.isEmpty()) Palette.mute else Palette.amber),
                modifier = Modifier.clickable { onFillIn(incomplete + optional) }.padding(end = 14.dp),
            )
            Box {
                Text("${(group ?: "All").uppercase()} ▾", style = Label.copy(fontSize = 11.sp, color = Palette.ink),
                    modifier = Modifier.clickable { groupMenu = true })
                DropdownMenu(groupMenu, onDismissRequest = { groupMenu = false }) {
                    (groups.map { it.name } + listOf<String?>(null)).forEach { g ->
                        DropdownMenuItem(text = { Text(g ?: "All groups") }, onClick = { group = g; groupMenu = false })
                    }
                    DropdownMenuItem(text = { Text("Edit groups & shops…", color = Palette.accent) }, onClick = { groupMenu = false; onLists() })
                }
            }
            Text("+", color = Palette.accent, fontSize = 24.sp, modifier = Modifier.clickable(onClick = onAdd).padding(start = 16.dp, end = 4.dp))
        }
        SearchBox(query) { query = it }
        LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Chip("${filter.label} ▾", selected = true) { typeSheet = true } }
            items(QUICK.filter { it != filter }) { q -> Chip(q.label) { filter = q } }
        }
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.weight(1f), state = state.grid, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp, 4.dp, 12.dp, 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { item -> GridTile(item) { onOpen(item) } }
        }
    }
    if (typeSheet) ModalBottomSheet(onDismissRequest = { typeSheet = false }, containerColor = Color.White,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        TypeSheet(inGroup, filter) { filter = it; typeSheet = false }
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit) {
    Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Palette.fill)
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (query.isEmpty()) Text("search, or “black tshirt”, “weather:cold”, “todo”", color = Palette.mute, fontSize = 13.5.sp)
        BasicTextField(query, onChange, singleLine = true, textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun GridTile(item: Item, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box {
            ItemPhoto(item, Modifier.fillMaxWidth().aspectRatio(1f))
            if (item.missing().isNotEmpty()) AmberDot(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Text(item.name, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp))
    }
}

/** All on its own, then section headings (filters themselves) with their types under them, in two columns. */
@Composable
private fun TypeSheet(items: List<Item>, current: TypeFilter, onPick: (TypeFilter) -> Unit) {
    val counts = items.groupingBy { it.type }.eachCount()
    val sections = Section.entries.map { s -> s to Types.all.filter { it.section == s } }
    // Lines a section takes: its heading, plus its types when it has more than one.
    fun lines(types: List<com.kzhovn.wardrobe.model.ItemType>) = 1 + if (types.size > 1) types.size else 0
    val half = (sections.sumOf { lines(it.second) } + 1) / 2
    val left = mutableListOf<Pair<Section, List<com.kzhovn.wardrobe.model.ItemType>>>()
    var size = 0
    for (s in sections) { if (size + lines(s.second) > half) break; left += s; size += lines(s.second) }
    val right = sections.drop(left.size)

    @Composable
    fun line(text: String, count: Int, filter: TypeFilter, heading: Boolean = false) {
        val on = filter == current
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (on) Palette.accent else Color.Transparent)
            .clickable { onPick(filter) }.padding(horizontal = 8.dp, vertical = if (heading) 5.dp else 4.dp)) {
            val color = if (on) Color.White else if (heading) Palette.ink else Palette.ink
            if (heading) Text(text.uppercase(), style = Label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color), modifier = Modifier.weight(1f))
            else Text(text, fontSize = 14.sp, color = color, modifier = Modifier.weight(1f).padding(start = 6.dp))
            Text("$count", fontSize = 11.sp, color = if (on) Color.White else Palette.mute)
        }
    }

    @Composable
    fun column(list: List<Pair<Section, List<com.kzhovn.wardrobe.model.ItemType>>>, modifier: Modifier) = Column(modifier) {
        for ((section, types) in list) {
            line(section.label, types.sumOf { counts[it.key] ?: 0 }, TypeFilter.OfSection(section), heading = true)
            if (types.size > 1) types.forEach { line(it.label, counts[it.key] ?: 0, TypeFilter.OfType(it.key)) }
            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 24.dp)) {
        line("All", items.size, TypeFilter.All)
        Spacer(Modifier.padding(bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            column(left, Modifier.weight(1f))
            column(right, Modifier.weight(1f))
        }
    }
}
