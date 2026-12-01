package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Shop

/** What the groups and shops screen asks for; renames and deletes carry through to the items. */
class ListEdits(
    val saveGroups: (List<Group>) -> Unit, val renameGroup: (Group, String) -> Unit, val deleteGroup: (Group) -> Unit,
    val saveShop: (Shop) -> Unit, val renameShop: (Shop, String) -> Unit, val deleteShop: (Shop) -> Unit,
)

private sealed interface Asking {
    data object NewGroup : Asking
    data class RenameGroup(val group: Group) : Asking
    data class DeleteGroup(val group: Group) : Asking
    data object NewShop : Asking
    data class RenameShop(val shop: Shop) : Asking
    data class Locations(val shop: Shop) : Asking
    data class DeleteShop(val shop: Shop) : Asking
}

/** Groups (in order, renamed, added, removed) and shops (secondhand or new, their locations). */
@Composable
fun ListsScreen(groups: List<Group>, shops: List<Shop>, items: List<Item>, edits: ListEdits, onBack: () -> Unit) {
    var asking by remember { mutableStateOf<Asking?>(null) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Palette.mute, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 14.dp))
            Text("GROUPS & SHOPS", style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("Groups")
            groups.forEachIndexed { i, g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, fontSize = 15.sp, modifier = Modifier.weight(1f).clickable { asking = Asking.RenameGroup(g) }.padding(vertical = 8.dp))
                    Muted("${items.count { g.name in it.groups }}")
                    fun swap(j: Int) = edits.saveGroups(groups.toMutableList().apply { add(j, removeAt(i)) }.mapIndexed { k, x -> x.copy(position = k) })
                    Glyph("↑", i > 0) { swap(i - 1) }
                    Glyph("↓", i < groups.size - 1) { swap(i + 1) }
                    Glyph("✕") { asking = Asking.DeleteGroup(g) }
                }
                HorizontalDivider(color = Palette.rule)
            }
            TextAction("+ New group") { asking = Asking.NewGroup }

            SectionTitle("Shops")
            shops.forEach { s ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, fontSize = 15.sp, modifier = Modifier.weight(1f).clickable { asking = Asking.RenameShop(s) }.padding(vertical = 6.dp))
                        Chip("Secondhand", selected = s.secondhand) { edits.saveShop(s.copy(secondhand = true)) }
                        Spacer(Modifier.padding(3.dp))
                        Chip("New", selected = !s.secondhand) { edits.saveShop(s.copy(secondhand = false)) }
                        Glyph("✕") { asking = Asking.DeleteShop(s) }
                    }
                    Text(if (s.locations.isEmpty()) "+ locations" else "📍 " + s.locations.joinToString(" · "), fontSize = 12.5.sp,
                        color = if (s.locations.isEmpty()) Palette.accent else Palette.mute,
                        modifier = Modifier.clickable { asking = Asking.Locations(s) }.padding(bottom = 6.dp))
                }
                HorizontalDivider(color = Palette.rule)
            }
            TextAction("+ New shop") { asking = Asking.NewShop }
        }
    }
    val close = { asking = null }
    when (val a = asking) {
        null -> {}
        Asking.NewGroup -> TextDialog("New group", null, { v -> v?.let { edits.saveGroups(groups + Group(it, groups.size)) }; close() }, close)
        is Asking.RenameGroup -> TextDialog("Rename group", a.group.name, { v -> v?.takeIf { it != a.group.name }?.let { edits.renameGroup(a.group, it) }; close() }, close)
        is Asking.DeleteGroup -> ConfirmDialog("Delete “${a.group.name}”?",
            "The ${items.count { a.group.name in it.groups }} items in it stay; they just leave the group.", "Delete",
            { edits.deleteGroup(a.group); close() }, close)
        Asking.NewShop -> TextDialog("New shop", null, { v -> v?.let { edits.saveShop(Shop(it, secondhand = false)) }; close() }, close)
        is Asking.RenameShop -> TextDialog("Rename shop", a.shop.name, { v -> v?.takeIf { it != a.shop.name }?.let { edits.renameShop(a.shop, it) }; close() }, close)
        is Asking.Locations -> TextDialog("Locations", a.shop.locations.joinToString(", "), { v ->
            edits.saveShop(a.shop.copy(locations = v?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty())); close()
        }, close, hint = "Separate them with commas")
        is Asking.DeleteShop -> ConfirmDialog("Delete “${a.shop.name}”?",
            "Items bought there keep it as where they're from; it just leaves the shop list.", "Delete", { edits.deleteShop(a.shop); close() }, close)
    }
}

@Composable
private fun Glyph(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    Text(text, fontSize = 17.sp, color = if (enabled) Palette.mute else Palette.rule,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp))
