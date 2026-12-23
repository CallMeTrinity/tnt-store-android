package fr.antoninpamart.tntstore.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Police condensée d'Android, la plus proche de Big Shoulders Display. */
private val Display = FontFamily(Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold))

val Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = 0.5.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    // Boutons.
    labelLarge = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.8.sp,
    ),
    // Versions, tailles, dates.
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp),
)
