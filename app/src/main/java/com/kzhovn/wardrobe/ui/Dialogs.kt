package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
