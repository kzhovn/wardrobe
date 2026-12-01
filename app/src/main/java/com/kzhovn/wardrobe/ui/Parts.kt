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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    }
}

/** The tiny amber dot on an incomplete item, in lists. */
@Composable
fun AmberDot(modifier: Modifier = Modifier) = Box(modifier.size(5.dp).clip(CircleShape).background(Palette.amber))

@Composable
fun Swatch(hex: String?, modifier: Modifier = Modifier) = Box(
    modifier.size(13.dp).clip(CircleShape)
        .background(hex?.let { Color(("ff$it").toLong(16)) } ?: Palette.fill)
        .border(1.dp, Color(0x22000000), CircleShape),
)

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
