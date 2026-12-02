package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

/** One logged outfit filling the screen; swipe for the one before or after, its items along the bottom. Placing
 * things by hand happens in the editor. */
@Composable
fun FullScreenCollage(
    wears: List<Wear>, start: Int, outfits: Map<String, Outfit>, byId: Map<String, Item>,
    onShowing: (Wear) -> Unit, onClose: () -> Unit, onEdit: (Outfit, LocalDate) -> Unit, onOpenItem: (Item) -> Unit,
) {
    val pager = rememberPagerState(start) { wears.size }
    val wear = wears.getOrNull(pager.currentPage) ?: return
    val saved = outfits[wear.outfitId] ?: return
    LaunchedEffect(wear) { onShowing(wear) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Palette.mute, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClose).padding(end = 14.dp))
            Text(LocalDate.parse(wear.date).format(DAY).uppercase(), style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.weight(1f))
            Action("EDIT") { onEdit(saved, LocalDate.parse(wear.date)) }
        }
        HorizontalPager(pager, Modifier.weight(1f), key = { wears[it].id }) { page ->
            val o = outfits[wears[page].outfitId] ?: return@HorizontalPager
            Collage(o, byId, Modifier.fillMaxSize().padding(horizontal = 12.dp))
        }
        LazyRow(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(saved.items.mapNotNull { byId[it.itemId] }, key = { it.id }) { item ->
                ItemPhoto(item, Modifier.size(64.dp).clickable { onOpenItem(item) })
            }
        }
    }
}

@Composable
private fun Action(text: String, onClick: () -> Unit) =
    Text(text, style = Label.copy(fontSize = 12.sp, color = Palette.accent, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp))
