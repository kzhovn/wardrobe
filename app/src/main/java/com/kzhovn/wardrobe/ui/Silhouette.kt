package com.kzhovn.wardrobe.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.model.COLOUR_GROUP_HEX
import com.kzhovn.wardrobe.model.MULTI

// A plain shape per type, in a 100 × 100 box, for items that have no photo yet.
private val SHAPES = mapOf(
    "shirts" to "M30 8 L42 5 Q50 13 58 5 L70 8 L96 26 L85 42 L74 35 L74 95 L26 95 L26 35 L15 42 L4 26 Z",
    "sweaters" to "M32 6 L44 4 Q50 10 56 4 L68 6 L90 22 L97 90 L85 92 L76 40 L76 96 L24 96 L24 40 L15 92 L3 90 L10 22 Z",
    "cardigans" to "M32 6 L44 4 L50 34 L56 4 L68 6 L90 22 L97 90 L85 92 L76 40 L76 96 L54 96 L50 40 L46 96 L24 96 L24 40 L15 92 L3 90 L10 22 Z",
    "jackets" to "M30 6 L42 2 L50 26 L58 2 L70 6 L90 20 L96 84 L84 86 L76 38 L77 90 L23 90 L24 38 L16 86 L4 84 L10 20 Z",
    "coats" to "M32 3 L43 1 L50 22 L57 1 L68 3 L88 16 L96 78 L84 80 L76 34 L80 99 L20 99 L24 34 L16 80 L4 78 L12 16 Z",
    "pants" to "M26 3 L74 3 L80 97 L60 97 L50 30 L40 97 L20 97 Z",
    "skirts" to "M32 12 L68 12 L88 88 L12 88 Z",
    "shorts" to "M22 22 L78 22 L84 72 L56 76 L50 44 L44 76 L16 72 Z",
    "dresses" to "M37 3 L44 3 Q50 11 56 3 L63 3 L66 30 L60 40 L88 97 L12 97 L40 40 L34 30 Z",
    "shoes" to "M6 58 Q12 38 32 44 L54 52 Q74 56 92 60 Q99 66 96 76 L8 78 Q2 70 6 58 Z",
    "socks_tights" to "M36 4 L60 4 L60 58 L84 72 Q94 82 84 92 L46 92 Q32 88 36 74 Z",
    "necklaces" to "M18 8 Q50 96 82 8 L74 8 Q50 78 26 8 Z M50 64 A9 9 0 1 1 49.9 64 Z",
    "rings" to "M50 18 A32 32 0 1 1 49.9 18 Z M50 30 A20 20 0 1 0 50.1 30 Z",
    "bracelets" to "M50 12 A38 38 0 1 1 49.9 12 Z M50 22 A28 28 0 1 0 50.1 22 Z",
    "jewellery_other" to "M50 8 A7 7 0 1 1 49.9 8 Z M50 26 Q68 56 50 84 Q32 56 50 26 Z",
    "scarves" to "M18 10 L82 10 L82 30 L62 30 L66 94 L48 94 L44 30 L18 30 Z",
    "hair" to "M8 42 L92 42 L84 60 L16 60 Z",
    "hats" to "M8 70 Q10 61 30 59 Q30 28 50 26 Q70 28 70 59 Q90 61 92 70 Q50 82 8 70 Z",
    "bags" to "M16 40 L84 40 L90 94 L10 94 Z M32 40 Q32 12 50 12 Q68 12 68 40 L61 40 Q61 20 50 20 Q39 20 39 40 Z",
    "belts" to "M3 44 L97 44 L97 56 L3 56 Z M66 36 L84 36 L84 64 L66 64 Z M71 41 L79 41 L79 59 L71 59 Z",
    "gloves" to "M30 96 L30 42 Q30 32 36 32 L36 14 Q42 8 47 14 L47 30 L50 9 Q56 3 61 9 L59 30 L65 14 Q71 9 74 18 L71 42 Q81 34 86 43 L72 66 L70 96 Z",
)

private val parsed = HashMap<String, Path>()

private fun shape(type: String): Path? = SHAPES[type]?.let { d ->
    parsed.getOrPut(type) { PathParser().parsePathString(d).toPath().apply { fillType = PathFillType.EvenOdd } }
}

private val RAINBOW = listOf(0xffc0392b, 0xfff1c40f, 0xff3f8f4f, 0xff2e5fa8, 0xff7b4fa0).map { Color(it) }

fun hasSilhouette(type: String) = type in SHAPES

/** The shape drawn solid on a 100 × 100 bitmap, for measuring like a photo. */
fun silhouetteBitmap(type: String): android.graphics.Bitmap? = shape(type)?.let { path ->
    android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).drawPath(path.asAndroidPath(), android.graphics.Paint().apply { isAntiAlias = true })
    }
}

/** The item's type drawn as a plain shape in its main colour (pale when it has none). */
@Composable
fun Silhouette(item: Item, modifier: Modifier = Modifier) {
    val path = shape(item.type) ?: return
    val main = item.colours.firstOrNull()
    val hex = main?.hex ?: main?.group?.let(COLOUR_GROUP_HEX::get)
    val brush: Brush = when {
        main?.group == MULTI && main.hex == null -> Brush.linearGradient(RAINBOW)
        hex != null -> androidx.compose.ui.graphics.SolidColor(Color(("ff$hex").toLong(16)))
        else -> androidx.compose.ui.graphics.SolidColor(Palette.rule)
    }
    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        translate((size.width - side) / 2, (size.height - side) / 2) {
            scale(side / 100f, side / 100f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                drawPath(path, brush)
                // A hairline keeps white and cream things visible on the pale tile.
                drawPath(path, Color(0x26000000), style = Stroke(width = 1.dp.toPx() * 100f / side))
            }
        }
    }
}
