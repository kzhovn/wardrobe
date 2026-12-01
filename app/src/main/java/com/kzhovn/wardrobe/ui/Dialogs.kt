package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.model.Search

/**
 * Edit one line of text. [extra]: buttons like "N/A" that set a value straight away. Saving an empty field
 * clears it (null), except where [allowEmpty] keeps "".
 */
@Composable
fun TextDialog(
    title: String,
    initial: String?,
    onDone: (String?) -> Unit,
    onDismiss: () -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    hint: String? = null,
    extra: List<Pair<String, String?>> = emptyList(),
) {
    var text by remember { mutableStateOf(initial.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(text, { text = it }, singleLine = singleLine, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard))
                if (hint != null) Muted(hint)
                if (extra.isNotEmpty()) Chips { extra.forEach { (label, value) -> Chip(label) { onDone(value) } } }
            }
        },
        confirmButton = { TextButton({ onDone(text.trim().ifEmpty { null }) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Pick one of a list, grouped under headings; [onPick] gets the chosen value. */
@Composable
fun PickDialog(title: String, sections: List<Pair<String?, List<String>>>, current: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((heading, values) in sections) {
                    if (heading != null) SectionTitle(heading)
                    Chips { values.forEach { v -> Chip(v, selected = v == current) { onPick(v) } } }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Close") } },
    )
}

/** Yes / no before something that can't be taken back by tapping again. */
@Composable
fun ConfirmDialog(title: String, body: String, yes: String, onYes: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { TextButton(onYes) { Text(yes) } },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
)

@Composable
fun TextAction(text: String, onClick: () -> Unit) =
    Text(text.uppercase(), style = Label.copy(color = Palette.accent), modifier = Modifier.clickable(onClick = onClick).padding(vertical = 10.dp))

/** Picking one item from [candidates]: a search box over a grid of photos. */
@Composable
fun ItemPickDialog(title: String, candidates: List<Item>, onPick: (Item) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(query, candidates) { Search(query).let { s -> candidates.filter { s.matches(it) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("search") }, modifier = Modifier.fillMaxWidth())
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.padding(top = 8.dp).height(360.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shown, key = { it.id }) { item ->
                        Column(Modifier.clickable { onPick(item) }) {
                            ItemPhoto(item, Modifier.fillMaxWidth().aspectRatio(1f))
                            Text(item.name, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
