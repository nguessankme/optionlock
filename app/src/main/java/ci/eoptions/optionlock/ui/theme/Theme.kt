package ci.eoptions.optionlock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Identité visuelle OptionLock : bleu nuit (principal) et rouge (accent, alertes). */
val OlBlue = Color(0xFF12375B)
val OlBlueDark = Color(0xFF0B2238)
val OlBlueLight = Color(0xFF2B6CB0)
val OlRed = Color(0xFFC8102E)
val OlRedLight = Color(0xFFFFB3BE)
val OlGreen = Color(0xFF2F855A)
val OlBackground = Color(0xFFF7FAFC)

private val LightColors = lightColorScheme(
    primary = OlBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = OlBlue,
    secondary = OlRed,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFADADF),
    onSecondaryContainer = Color(0xFF5C0613),
    tertiary = OlBlueLight,
    background = OlBackground,
    surface = Color.White,
    error = OlRed,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9EC3E6),
    onPrimary = OlBlueDark,
    primaryContainer = Color(0xFF1E4A75),
    onPrimaryContainer = Color(0xFFD6E4F5),
    secondary = Color(0xFFFF8A9B),
    onSecondary = Color(0xFF5C0613),
    tertiary = Color(0xFF9EC3E6),
    background = OlBlueDark,
    surface = Color(0xFF102A45),
    error = Color(0xFFFF8A9B),
    onError = Color(0xFF5C0613),
)

@Composable
fun OptionLockTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
