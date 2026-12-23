package fr.antoninpamart.tntstore.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.antoninpamart.tntstore.R

// Les polices du site, embarquées dans l'app. Celles du système ne sont pas
// fiables : sur un Samsung, l'utilisateur peut les remplacer dans ses réglages.

/** Une police variable tient toutes ses graisses dans un seul fichier. */
@OptIn(ExperimentalTextApi::class)
private fun variableFont(file: Int, weight: FontWeight) =
    Font(file, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Display = FontFamily(
    variableFont(R.font.big_shoulders_display, FontWeight.Bold),
    variableFont(R.font.big_shoulders_display, FontWeight.Black),
)

private val Body = FontFamily(
    variableFont(R.font.archivo, FontWeight.Normal),
    variableFont(R.font.archivo, FontWeight.Bold),
)

val Mono = FontFamily(Font(R.font.ibm_plex_mono))

private val display = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold)
private val body = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal)

val Typography = Typography(
    headlineLarge = display.copy(fontSize = 40.sp, lineHeight = 40.sp, letterSpacing = 0.8.sp),
    headlineSmall = display.copy(fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = 0.6.sp),
    titleMedium = display.copy(fontSize = 22.sp, lineHeight = 25.sp, letterSpacing = 0.4.sp),
    bodyLarge = body.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = body.copy(fontSize = 14.sp, lineHeight = 21.sp),
    // Boutons.
    labelLarge = display.copy(fontSize = 17.sp, lineHeight = 20.sp, letterSpacing = 1.sp),
    // Versions, tailles, dates.
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 17.sp),
)
