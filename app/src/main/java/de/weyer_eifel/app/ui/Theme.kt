package de.weyer_eifel.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import de.weyer_eifel.app.data.PageColors

/** Farben des Ortswappens: Blau und Rot auf Weiß, in den Flächen als Pastelltöne. */
private val light = lightColorScheme(
    primary = Color(0xFF0A4190), onPrimary = Color.White, primaryContainer = Color(0xFFDCE6F7), onPrimaryContainer = Color(0xFF05234F),
    secondary = Color(0xFF52607A), onSecondary = Color.White, secondaryContainer = Color(0xFFE3E9F4), onSecondaryContainer = Color(0xFF18243A),
    tertiary = Color(0xFFB22222), onTertiary = Color.White, tertiaryContainer = Color(0xFFFBDDDB), onTertiaryContainer = Color(0xFF4A0A0A),
    background = Color(0xFFFCFCFF), onBackground = Color(0xFF1A1C20), surface = Color(0xFFFCFCFF), onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE4E8F1), onSurfaceVariant = Color(0xFF444A57), surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F8FC),
    surfaceContainer = Color(0xFFF0F3FA), surfaceContainerHigh = Color(0xFFE9EDF6), surfaceContainerHighest = Color(0xFFE2E7F2),
    outline = Color(0xFF747B8A), outlineVariant = Color(0xFFD0D6E3), error = Color(0xFFBA1A1A), surfaceTint = Color.Transparent)

private val dark = darkColorScheme(
    primary = Color(0xFFABC7FF), onPrimary = Color(0xFF062B63), primaryContainer = Color(0xFF1B3F7A), onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Color(0xFFBAC6DD), onSecondary = Color(0xFF243044), secondaryContainer = Color(0xFF3A475C), onSecondaryContainer = Color(0xFFE3E9F4),
    tertiary = Color(0xFFFFB3AC), onTertiary = Color(0xFF680A0A), tertiaryContainer = Color(0xFF8A1919), onTertiaryContainer = Color(0xFFFBDDDB),
    background = Color(0xFF111318), onBackground = Color(0xFFE2E3EA), surface = Color(0xFF111318), onSurface = Color(0xFFE2E3EA),
    surfaceVariant = Color(0xFF2A2F3A), onSurfaceVariant = Color(0xFFC1C7D5), surfaceContainerLowest = Color(0xFF0C0E12), surfaceContainerLow = Color(0xFF191C22),
    surfaceContainer = Color(0xFF1D2027), surfaceContainerHigh = Color(0xFF272B33), surfaceContainerHighest = Color(0xFF32363F),
    outline = Color(0xFF8B92A1), outlineVariant = Color(0xFF414856), error = Color(0xFFFFB4AB), surfaceTint = Color.Transparent)

@Composable
fun WeyerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}

private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)

/** Farben der App für Seiten, die im Leser gezeigt werden. */
@Composable
fun pageColors(): PageColors {
    val c = MaterialTheme.colorScheme
    return PageColors(hex(c.onSurface), hex(c.surface), hex(c.primary), hex(c.outlineVariant), hex(c.surfaceContainer))
}

/** Farben der Karte. */
class MapColors(val land: Color, val forest: Color, val water: Color, val house: Color, val road: Color, val main: Color, val casing: Color, val track: Color, val label: Color)

@Composable
fun mapColors(): MapColors = if (isSystemInDarkTheme())
    MapColors(Color(0xFF1B2018), Color(0xFF24341F), Color(0xFF27425C), Color(0xFF3A3A36), Color(0xFF5A5F56), Color(0xFF8A7A45), Color(0xFF11140F), Color(0xFF6E6552), Color(0xFFD5D9CF))
else
    MapColors(Color(0xFFF2F4E8), Color(0xFFC9DFB6), Color(0xFFA9CDEE), Color(0xFFD5CEC4), Color.White, Color(0xFFF7D774), Color(0xFFB9BDB0), Color(0xFFA08C6C), Color(0xFF3A4036))
