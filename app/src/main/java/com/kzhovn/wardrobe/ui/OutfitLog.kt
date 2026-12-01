package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.UK)
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

/**
 * The month calendar: each day shows its outfit's collage; tap a day to see it underneath, with a switcher when
 * it has several. Any past day can be filled in afterwards, with a new outfit or a recent one. Sized to the
 * screen, so a six-week month shrinks its rows instead of pushing the day off the bottom.
 */
@Composable
fun OutfitLogScreen(
    outfits: Map<String, Outfit>, wears: List<Wear>, byId: Map<String, Item>,
    selected: LocalDate, onSelect: (LocalDate) -> Unit,
    onEdit: (Outfit, LocalDate) -> Unit, onNew: (LocalDate) -> Unit, onWearAgain: (Outfit, LocalDate) -> Unit,
    onRemove: (Wear) -> Unit,
) {
    val today = LocalDate.now()
    var month by rememberSaveable(selected) { mutableStateOf(YearMonth.from(selected)) }
    var index by remember(selected) { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf<Wear?>(null) }
    val byDate = remember(wears) { wears.groupBy { LocalDate.parse(it.date) } }
    val dayWears = byDate[selected].orEmpty()
    val wear = dayWears.getOrNull(index % dayWears.size.coerceAtLeast(1))
    val outfit = wear?.let { outfits[it.outfitId] }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp, 6.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(month.format(MONTH).uppercase(), style = Label.copy(fontSize = 17.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            if (selected != today || month != YearMonth.from(today)) {
                Text("TODAY", style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onSelect(today); month = YearMonth.from(today) }
                        .padding(horizontal = 12.dp, vertical = 10.dp))
            }
            IconText("‹") { month = month.minusMonths(1) }
            IconText("›") { month = month.plusMonths(1) }
        }
        MonthGrid(month, today, selected, byDate, outfits, byId, onSelect, Modifier.weight(1.3f))

        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp, 8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(selected.format(DAY).uppercase(), style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            if (dayWears.size > 1) {
                IconText("‹", Palette.accent) { index = (index - 1 + dayWears.size) % dayWears.size }
                Text("${index % dayWears.size + 1} / ${dayWears.size}", style = Label.copy(fontSize = 14.sp, color = Palette.ink))
                IconText("›", Palette.accent) { index = (index + 1) % dayWears.size }
            }
            if (dayWears.isNotEmpty() && !selected.isAfter(today)) {
                SquareButton("+") { onNew(selected) }
                SquareButton("×") { removing = wear }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
            if (outfit != null) {
                Collage(outfit, byId, Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Palette.rule, RoundedCornerShape(10.dp)).clickable { onEdit(outfit, selected) })
            } else if (!selected.isAfter(today)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("+ Log an outfit for ${selected.format(DAY)}", color = Palette.accent, fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.fill)
                            .clickable { onNew(selected) }.padding(15.dp))
                    val recent = wears.sortedByDescending { it.date }.map { it.outfitId }.distinct().take(3).mapNotNull { outfits[it] }
                    if (recent.isNotEmpty()) {
                        Text("Or pick…", color = Palette.mute, fontSize = 13.sp)
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recent.forEach { o ->
                                Collage(o, byId, Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).clickable { onWearAgain(o, selected) })
                            }
                        }
                    }
                }
            }
        }
    }
    removing?.let { w ->
        ConfirmDialog("Remove from ${LocalDate.parse(w.date).format(DAY)}?", "The outfit stays; only this day's wear goes.", "Remove",
            { onRemove(w); removing = null }, { removing = null })
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth, today: LocalDate, selected: LocalDate, byDate: Map<LocalDate, List<Wear>>,
    outfits: Map<String, Outfit>, byId: Map<String, Item>, onPick: (LocalDate) -> Unit, modifier: Modifier,
) {
    val lead = month.atDay(1).dayOfWeek.value - 1           // Monday first
    val days = month.lengthOfMonth()
    Column(modifier.padding(horizontal = 10.dp)) {
        Row(Modifier.padding(vertical = 4.dp)) {
            "MTWTFSS".forEach { Text("$it", style = Label.copy(fontSize = 12.sp), modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
        for (week in 0 until (lead + days + 6) / 7) {
            Row(Modifier.weight(1f).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (dow in 0 until 7) {
                    val n = week * 7 + dow - lead + 1
                    if (n !in 1..days) { Spacer(Modifier.weight(1f)); continue }
                    val date = month.atDay(n)
                    val dayWears = byDate[date].orEmpty()
                    val shape = RoundedCornerShape(7.dp)
                    Box(Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .background(if (date.isAfter(today)) Color.Transparent else Palette.tile)
                        .then(if (date == selected) Modifier.border(2.dp, Palette.accent, shape) else Modifier)
                        .clickable { onPick(date) }) {
                        dayWears.firstOrNull()?.let { outfits[it.outfitId] }?.let { Collage(it, byId, Modifier.fillMaxSize()) }
                        // Today's number sits in a teal dot.
                        val isToday = date == today
                        Text("$n", style = Label.copy(fontSize = 12.sp, color = if (isToday) Color.White else Palette.ink,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal), textAlign = TextAlign.Center,
                            modifier = Modifier.zIndex(100f).padding(2.dp)
                                .then(if (isToday) Modifier.clip(CircleShape).background(Palette.accent) else Modifier)
                                .padding(horizontal = 4.dp, vertical = 1.dp))
                        if (dayWears.size > 1) Text("+", color = Palette.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.zIndex(100f).align(Alignment.BottomEnd).padding(end = 4.dp))
                    }
                }
            }
        }
    }
}

/** A glyph with a finger-sized target. */
@Composable
private fun IconText(text: String, color: Color = Palette.mute, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 26.sp, color = color)
    }

@Composable
private fun SquareButton(text: String, onClick: () -> Unit) =
    Box(Modifier.padding(start = 6.dp).size(38.dp).clip(RoundedCornerShape(9.dp)).background(Palette.fill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Text(text, color = Palette.accent, fontSize = 20.sp) }

@Composable
fun PlusBox(onClick: () -> Unit) = Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Palette.fill).clickable(onClick = onClick),
    contentAlignment = Alignment.Center) { Text("+", color = Palette.accent, fontSize = 18.sp) }
