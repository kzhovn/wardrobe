package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kzhovn.wardrobe.data.Item
import java.io.File

fun photoFile(context: android.content.Context, name: String) = File(context.filesDir, "photos/$name")

/** The item's main photo on the soft tile, or the tile alone if it has none. */
@Composable
fun ItemPhoto(item: Item, modifier: Modifier = Modifier, photo: String? = item.photos.firstOrNull()?.file) {
    val context = LocalContext.current
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Palette.soft), contentAlignment = Alignment.Center) {
        if (photo != null) AsyncImage(
            model = photoFile(context, photo), contentDescription = item.name,
            contentScale = ContentScale.Fit, modifier = Modifier.padding(6.dp),
        )
        // No photo yet (added by name): its type's shape in its colour stands in, else a hanger.
        else if (hasSilhouette(item.type)) Silhouette(item, Modifier.fillMaxSize().padding(10.dp))
        else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Checkroom, item.name,
            tint = Palette.mute.copy(alpha = 0.45f), modifier = Modifier.fillMaxSize(0.5f))
    }
}

/** The tiny amber dot on an incomplete item, in lists. */
@Composable
fun AmberDot(modifier: Modifier = Modifier) = Box(modifier.size(5.dp).clip(CircleShape).background(Palette.amber))

@Composable
fun Swatch(hex: String?, modifier: Modifier = Modifier, multi: Boolean = false) = Box(
    modifier.size(13.dp).clip(CircleShape)
        .then(if (multi && hex == null) Modifier.background(androidx.compose.ui.graphics.Brush.sweepGradient(MULTI_WHEEL))
            else Modifier.background(hex?.let { Color(("ff$it").toLong(16)) } ?: Palette.fill))
        .border(1.dp, Color(0x22000000), CircleShape),
)

private val MULTI_WHEEL = listOf(0xffc0392b, 0xfff1c40f, 0xff3f8f4f, 0xff2e5fa8, 0xff7b4fa0, 0xffc0392b).map { Color(it) }

/** A tappable choice. [missing]: the field is empty, so its choices wear the quiet amber outline. */
@Composable
fun Chip(text: String, selected: Boolean = false, missing: Boolean = false, onClick: () -> Unit = {}) {
    val shape = RoundedCornerShape(14.dp)
    val bg = when { selected -> Palette.accent; missing -> Palette.amberFill; else -> Palette.fill }
    Text(
        text, fontSize = 12.5.sp, color = if (selected) Color.White else Palette.ink,
        modifier = Modifier.clip(shape).background(bg)
            .then(if (missing && !selected) Modifier.border(1.dp, Palette.amberLine, shape) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { content() }

@Composable
fun SectionTitle(text: String) = Text(
    text.uppercase(), style = Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink),
    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
)

/** One field: a narrow monospace label, its value to the right, a hairline under it. */
@Composable
fun FieldRow(label: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label.uppercase(), style = Label, modifier = Modifier.width(66.dp))
            Box(Modifier.weight(1f)) { content() }
        }
        HorizontalDivider(color = Palette.rule)
    }
}

/** An empty text value in a form: just a quiet amber underline when the field counts towards complete. */
@Composable
fun EmptyValue(missing: Boolean) = Box(
    Modifier.width(140.dp).padding(vertical = 8.dp).background(if (missing) Palette.amberLine else Palette.rule).size(140.dp, 1.dp),
)

@Composable
fun Muted(text: String) = Text(text, color = Palette.mute, fontSize = 13.sp)

/**
 * A field filled from suggestions (pattern, materials, details). While empty it offers the [ranked] few most
 * common values, the [special] one (N/A, None) and "…" for everything plus your own; once something is picked
 * the suggestions step aside and only the picks show. [multi] fields keep a "+" to add more.
 */
@Composable
fun SuggestField(
    selected: List<String>, ranked: List<String>, missing: Boolean = false, multi: Boolean = false, special: String? = null,
    label: (String) -> String = { it }, onSelectedTap: (String) -> Unit, onPick: (String) -> Unit,
) {
    var all by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Chips {
        selected.forEach { Chip(label(it), selected = true) { onSelectedTap(it) } }
        if (selected.isEmpty()) {
            ranked.take(5).forEach { Chip(it, missing = missing) { onPick(it) } }
            special?.let { Chip(it, missing = missing) { onPick(it) } }
            Chip("…", missing = missing) { all = true }
        } else if (multi && selected != listOfNotNull(special)) Chip("+") { all = true }
    }
    if (all) AllChoicesDialog(ranked.filterNot { it in selected }, { onPick(it); all = false }) { all = false }
}

@Composable
private fun AllChoicesDialog(choices: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Chips { choices.forEach { c -> Chip(c) { onPick(c) } } }
                androidx.compose.material3.OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text("Something else") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ if (text.isNotBlank()) onPick(text.trim()) else onDismiss() }) { Text("Add") } },
        dismissButton = { androidx.compose.material3.TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Values in use across the wardrobe first (most used first), then the starting list. */
fun ranked(starting: List<String>, inUse: List<String>): List<String> =
    (inUse.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } + starting).distinct()

/**
 * A text field that edits in its own row (mockup 44 A): a plain row until tapped, then an input in place with
 * earlier values as chips, narrowing as you type. Return or a chip saves; text typed before tapping away is kept.
 * [check] returns what's wrong with a value, or null; [special] is a chip like N/A that saves its own value.
 */
@Composable
fun TextRow(
    label: String, open: Boolean, onOpen: () -> Unit, onClose: () -> Unit, initial: String?, onDone: (String?) -> Unit,
    suggestions: List<String> = emptyList(), special: Pair<String, String>? = null,
    keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    singleLine: Boolean = true, check: (String) -> String? = { null }, content: @Composable () -> Unit,
) {
    if (!open) { FieldRow(label, onOpen, content); return }
    var text by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(initial.orEmpty(),
            androidx.compose.ui.text.TextRange(initial.orEmpty().length)))
    }
    var error by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var finished by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val typed = text.text.trim()
    fun finish(v: String?) {
        val problem = v?.let(check)
        if (problem != null) { error = problem; return }
        finished = true; onDone(v); onClose()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
    // Tapping another row closes this one; what was typed is kept, if it's valid.
    val latest = androidx.compose.runtime.rememberUpdatedState(typed)
    val save = androidx.compose.runtime.rememberUpdatedState(onDone)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { val v = latest.value.ifEmpty { null }; if (!finished && v != initial && (v == null || check(v) == null)) save.value(v) }
    }
    Column(Modifier.fillMaxWidth().background(Palette.soft).padding(vertical = 8.dp)) {
        Text(label.uppercase(), style = Label.copy(color = Palette.accent))
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(text, { text = it; error = null }, singleLine = singleLine,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = Palette.ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Palette.accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboard,
                    imeAction = if (singleLine) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Default),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { finish(typed.ifEmpty { null }) }),
                modifier = Modifier.weight(1f).focusRequester(focus))
            if (text.text.isNotEmpty()) Text("✕", color = Palette.mute, fontSize = 13.sp,
                modifier = Modifier.clickable { text = androidx.compose.ui.text.input.TextFieldValue("") }.padding(start = 8.dp))
        }
        Box(Modifier.fillMaxWidth().padding(top = 3.dp).height(1.5.dp).background(if (error != null) Palette.amber else Palette.accent))
        // Until you start typing over the current value, the most used ones show unfiltered.
        val query = if (typed == initial.orEmpty()) "" else typed
        val matches = suggestions.filter { query.isEmpty() || it.contains(query, ignoreCase = true) }.filter { it != typed }.take(8)
        if (matches.isNotEmpty() || special != null) Chips {
            matches.forEach { Chip(it) { finish(it) } }
            special?.let { (shown, value) -> Chip(shown) { finish(value) } }
        }
        when {
            error != null -> Text(error!!, color = Palette.amber, fontSize = 11.sp)
            singleLine && typed.isNotEmpty() && typed != initial -> Text("↵ saves “$typed”", color = Palette.mute, fontSize = 11.sp)
        }
    }
    HorizontalDivider(color = Palette.rule)
}
