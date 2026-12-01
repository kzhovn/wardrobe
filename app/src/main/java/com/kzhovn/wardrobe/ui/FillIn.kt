package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Shop
import com.kzhovn.wardrobe.model.Types
import com.kzhovn.wardrobe.model.missing
import com.kzhovn.wardrobe.model.optionalMissing

/** Steps through incomplete items, showing only what each one is missing. */
@Composable
fun FillInScreen(
    item: Item, all: List<Item>, index: Int, total: Int, groups: List<Group>, shops: List<Shop>,
    onSave: (Item) -> Unit, onSaveShop: (Shop) -> Unit, onNext: () -> Unit, onDone: () -> Unit, onPhoto: () -> Unit,
) {
    // What was missing when this item came up, so a field stays on screen after you fill it. Once nothing
    // needed is missing, the queue goes on to optional gaps.
    val asked = remember(item.id) { item.missing().ifEmpty { item.optionalMissing() }.toSet() }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("FILL IN", style = Label.copy(fontSize = 15.sp, color = Palette.ink))
            Text("  ${index + 1} OF $total", style = Label.copy(fontSize = 11.sp))
            Spacer(Modifier.weight(1f))
            TextAction("Done", onDone)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemPhoto(item, Modifier.size(110.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text(item.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    Muted(Types[item.type]?.label ?: item.type)
                }
            }
            Details(item, all, groups, shops, onSave, onSaveShop, only = asked, onPhoto = onPhoto)
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.End) {
            if (index + 1 < total) androidx.compose.material3.TextButton(onClick = onNext) { Text("Skip") }
            Button(onClick = onNext) { Text(if (index + 1 < total) "Next" else "Finish") }
        }
    }
}
