package com.kzhovn.wardrobe.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.R

// The settled look (docs/requirements.md, Visual style; mockups 27 and 40).
object Palette {
    val ink = Color(0xFF4A3426)          // espresso: text and lines
    val mute = Color(0xFF8C7D72)
    val fill = Color(0xFFF3EEEA)         // chips, + boxes
    val tile = Color(0xFFF8F5F2)         // grid tiles, calendar days
    val soft = Color(0xFFFDFBFA)         // behind photos and collages
    val rule = Color(0xFFEBE4DE)
    val accent = Color(0xFF1F8A8A)       // bright teal
    val amber = Color(0xFFC8701B)        // missing things
    val amberLine = Color(0xFFE2BE96)
    val amberFill = Color(0xFFFFF9F2)
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun workSans(weight: Int) =
    Font(R.font.work_sans, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val WorkSans = FontFamily(workSans(400), workSans(500), workSans(600))
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

/** Labels, dates and buttons: small monospace capitals. */
val Label = TextStyle(fontFamily = PlexMono, fontSize = 10.sp, letterSpacing = 0.3.sp, color = Palette.mute)

@Composable
fun WardrobeTheme(content: @Composable () -> Unit) {
    val base = TextStyle(fontFamily = WorkSans, color = Palette.ink)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.accent, onPrimary = Color.White, background = Color.White, surface = Color.White,
            onBackground = Palette.ink, onSurface = Palette.ink, surfaceVariant = Palette.fill, outline = Palette.rule,
            secondaryContainer = Palette.fill, onSecondaryContainer = Palette.ink,
            // Menus, dialogs and sheets take these; left alone they're Material's lavender.
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White, surfaceContainerHighest = Palette.fill, surfaceTint = Color.White,
            onSurfaceVariant = Palette.mute, outlineVariant = Palette.rule, secondary = Palette.accent,
            primaryContainer = Palette.fill, onPrimaryContainer = Palette.ink,
        ),
        typography = Typography(
            bodyLarge = base.copy(fontSize = 15.sp), bodyMedium = base.copy(fontSize = 13.5.sp),
            bodySmall = base.copy(fontSize = 12.sp), titleMedium = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            titleLarge = base.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
            labelLarge = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        ),
        content = content,
    )
}
