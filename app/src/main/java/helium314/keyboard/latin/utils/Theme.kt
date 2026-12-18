// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import helium314.keyboard.latin.R

// Vant: the settings use the Vant colors (ink, paper, orange) and the Sora font
// instead of the colors Android derives from the wallpaper.
private val VantInk = Color(0xFF14161A)
private val VantPaper = Color(0xFFF3F1EC)
private val VantOrange = Color(0xFFFF5A36)

private val VantLightColors = lightColorScheme(
    primary = VantInk,
    onPrimary = VantOrange,
    primaryContainer = Color(0xFFE4E1D8),
    onPrimaryContainer = VantInk,
    secondary = Color(0xFF555A62),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E1D8),
    onSecondaryContainer = VantInk,
    tertiary = Color(0xFFB83A1C),
    onTertiary = Color.White,
    background = VantPaper,
    onBackground = VantInk,
    surface = VantPaper,
    onSurface = VantInk,
    surfaceVariant = Color(0xFFE4E1D8),
    onSurfaceVariant = Color(0xFF555A62),
    surfaceTint = VantInk,
    inverseSurface = VantInk,
    inverseOnSurface = VantPaper,
    inversePrimary = VantOrange,
    outline = Color(0xFF7C7F85),
    outlineVariant = Color(0xFFCBC7BC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F5F0),
    surfaceContainer = Color(0xFFEDEAE3),
    surfaceContainerHigh = Color(0xFFE8E5DD),
    surfaceContainerHighest = Color(0xFFE4E1D8),
)

private val VantDarkColors = darkColorScheme(
    primary = VantOrange,
    onPrimary = VantInk,
    primaryContainer = Color(0xFF262A31),
    onPrimaryContainer = VantPaper,
    secondary = Color(0xFFB4B8BF),
    onSecondary = VantInk,
    secondaryContainer = Color(0xFF262A31),
    onSecondaryContainer = VantPaper,
    tertiary = Color(0xFFFF8A6E),
    onTertiary = VantInk,
    background = VantInk,
    onBackground = VantPaper,
    surface = VantInk,
    onSurface = VantPaper,
    surfaceVariant = Color(0xFF262A31),
    onSurfaceVariant = Color(0xFFB4B8BF),
    surfaceTint = VantOrange,
    inverseSurface = VantPaper,
    inverseOnSurface = VantInk,
    inversePrimary = VantInk,
    outline = Color(0xFF8A9099),
    outlineVariant = Color(0xFF3A3F48),
    surfaceContainerLowest = Color(0xFF0C0D10),
    surfaceContainerLow = Color(0xFF1A1D22),
    surfaceContainer = Color(0xFF1F2228),
    surfaceContainerHigh = Color(0xFF262A31),
    surfaceContainerHighest = Color(0xFF30353D),
)

private val Sora = FontFamily(
    Font(R.font.sora_regular, FontWeight.Normal),
    Font(R.font.sora_semibold, FontWeight.SemiBold),
    Font(R.font.sora_bold, FontWeight.Bold),
)

@Composable
fun Theme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val material3 = Typography()
    MaterialTheme(
        colorScheme = if (dark) VantDarkColors else VantLightColors,
        typography = Typography(
            displayLarge = material3.displayLarge.copy(fontFamily = Sora),
            displayMedium = material3.displayMedium.copy(fontFamily = Sora),
            displaySmall = material3.displaySmall.copy(fontFamily = Sora),
            headlineLarge = material3.headlineLarge.copy(fontFamily = Sora),
            headlineMedium = material3.headlineMedium.copy(fontFamily = Sora),
            headlineSmall = material3.headlineSmall.copy(fontFamily = Sora),
            titleLarge = material3.titleLarge.copy(fontFamily = Sora, fontWeight = FontWeight.Bold),
            titleMedium = material3.titleMedium.copy(fontFamily = Sora, fontWeight = FontWeight.Bold),
            titleSmall = material3.titleSmall.copy(fontFamily = Sora, fontWeight = FontWeight.Bold),
            bodyLarge = material3.bodyLarge.copy(fontFamily = Sora),
            bodyMedium = material3.bodyMedium.copy(fontFamily = Sora),
            bodySmall = material3.bodySmall.copy(fontFamily = Sora),
            labelLarge = material3.labelLarge.copy(fontFamily = Sora, fontWeight = FontWeight.SemiBold),
            labelMedium = material3.labelMedium.copy(fontFamily = Sora),
            labelSmall = material3.labelSmall.copy(fontFamily = Sora),
        ),
        //shapes = Shapes(),
        content = content
    )
}

const val previewDark = true
