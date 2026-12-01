package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
 * it has several. Any past day can be filled in afterwards, with a new outfit or a recent one.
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

    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(month.format(MONTH).uppercase(), style = Label.copy(fontSize = 15.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            Text("‹", fontSize = 22.sp, color = Palette.mute, modifier = Modifier.clickable { month = month.minusMonths(1) }.padding(horizontal = 12.dp))
            Text("›", fontSize = 22.sp, color = Palette.mute, modifier = Modifier.clickable { month = month.plusMonths(1) }.padding(horizontal = 12.dp))
        }
        MonthGrid(month, today, selected, byDate, outfits, byId, onSelect)

        // The chosen day.
        val dayWears = byDate[selected].orEmpty()
        Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(selected.format(DAY).uppercase(), style = Label.copy(fontSize = 12.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            if (dayWears.size > 1) {
                Text("‹", color = Palette.accent, modifier = Modifier.clickable { index = (index - 1 + dayWears.size) % dayWears.size }.padding(horizontal = 8.dp))
                Text("${index % dayWears.size + 1} / ${dayWears.size}", style = Label.copy(fontSize = 12.sp, color = Palette.ink))
                Text("›", color = Palette.accent, modifier = Modifier.clickable { index = (index + 1) % dayWears.size }.padding(horizontal = 8.dp))
            }
            if (dayWears.isNotEmpty() && !selected.isAfter(today)) PlusBox { onNew(selected) }
        }
        val wear = dayWears.getOrNull(index % dayWears.size.coerceAtLeast(1))
        val outfit = wear?.let { outfits[it.outfitId] }
        if (outfit != null) {
            Collage(outfit, byId, Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1.35f)
                .clip(RoundedCornerShape(10.dp)).border(1.dp, Palette.rule, RoundedCornerShape(10.dp)).clickable { onEdit(outfit, selected) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                TextAction("Remove from this day") { removing = wear }
            }
        } else if (!selected.isAfter(today)) {
            Text("+ Log an outfit for ${selected.format(DAY)}", color = Palette.accent, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Palette.fill).clickable { onNew(selected) }.padding(14.dp))
            val recent = wears.sortedByDescending { it.date }.map { it.outfitId }.distinct().take(3).mapNotNull { outfits[it] }
            if (recent.isNotEmpty()) {
                Text("Or pick…", color = Palette.mute, fontSize = 12.sp, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 6.dp))
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { o ->
                        Collage(o, byId, Modifier.weight(1f).aspectRatio(0.9f).clip(RoundedCornerShape(10.dp)).clickable { onWearAgain(o, selected) })
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    removing?.let { w ->
        ConfirmDialog("Remove from ${LocalDate.parse(w.date).format(DAY)}?", "The outfit stays; only this day's wear goes.", "Remove",
            { onRemove(w); removing = null }, { removing = null })
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth, today: LocalDate, selected: LocalDate, byDate: Map<LocalDate, List<Wear>>,
    outfits: Map<String, Outfit>, byId: Map<String, Item>, onPick: (LocalDate) -> Unit,
) {
    val lead = month.atDay(1).dayOfWeek.value - 1           // Monday first
    val days = month.lengthOfMonth()
    Column(Modifier.padding(horizontal = 10.dp)) {
        Row { "MTWTFSS".forEach { Text("$it", style = Label, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
        for (week in 0 until (lead + days + 6) / 7) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (dow in 0 until 7) {
                    val n = week * 7 + dow - lead + 1
                    if (n !in 1..days) { Spacer(Modifier.weight(1f)); continue }
                    val date = month.atDay(n)
                    val dayWears = byDate[date].orEmpty()
                    val shape = RoundedCornerShape(6.dp)
                    Box(Modifier.weight(1f).aspectRatio(0.78f).clip(shape)
                        .background(if (date.isAfter(today)) Color.Transparent else Palette.tile)
                        .then(if (date == selected) Modifier.border(2.dp, Palette.accent, shape) else Modifier)
                        .clickable { onPick(date) }) {
                        dayWears.firstOrNull()?.let { outfits[it.outfitId] }?.let { Collage(it, byId, Modifier.fillMaxSize()) }
                        Text("$n", style = Label.copy(fontSize = 9.sp, color = if (date == today) Palette.accent else Palette.ink),
                            modifier = Modifier.zIndex(100f).padding(3.dp))
                        if (dayWears.size > 1) Text("+", color = Palette.accent, fontSize = 11.sp,
                            modifier = Modifier.zIndex(100f).align(Alignment.BottomEnd).padding(end = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PlusBox(onClick: () -> Unit) = Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(Palette.fill).clickable(onClick = onClick),
    contentAlignment = Alignment.Center) { Text("+", color = Palette.accent, fontSize = 15.sp) }
