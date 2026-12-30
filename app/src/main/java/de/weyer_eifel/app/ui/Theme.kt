package de.weyer_eifel.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import de.weyer_eifel.app.data.PageColors

/** Grün der Eifelwiesen, dazu das Rot aus dem Ortswappen als Akzent. */
private val light = lightColorScheme(
    primary = Color(0xFF2F6B3F), onPrimary = Color.White, primaryContainer = Color(0xFFD5EBCB), onPrimaryContainer = Color(0xFF0F2A17),
    secondary = Color(0xFF55624F), onSecondary = Color.White, secondaryContainer = Color(0xFFE2EBD9), onSecondaryContainer = Color(0xFF1B2418),
    tertiary = Color(0xFFA8322A), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDAD5), onTertiaryContainer = Color(0xFF410001),
    background = Color(0xFFFBFDF7), onBackground = Color(0xFF1A1C19), surface = Color(0xFFFBFDF7), onSurface = Color(0xFF1A1C19),
    surfaceVariant = Color(0xFFE7EDE0), onSurfaceVariant = Color(0xFF475043), surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F8F0),
    surfaceContainer = Color(0xFFF0F4EA), surfaceContainerHigh = Color(0xFFEAEFE4), surfaceContainerHighest = Color(0xFFE4EADE),
    outline = Color(0xFF778072), outlineVariant = Color(0xFFD3DACC), error = Color(0xFFBA1A1A), surfaceTint = Color.Transparent)

private val dark = darkColorScheme(
    primary = Color(0xFF9DD49A), onPrimary = Color(0xFF05391A), primaryContainer = Color(0xFF1F5230), onPrimaryContainer = Color(0xFFD5EBCB),
    secondary = Color(0xFFBCCBB3), onSecondary = Color(0xFF273423), secondaryContainer = Color(0xFF3D4B38), onSecondaryContainer = Color(0xFFE2EBD9),
    tertiary = Color(0xFFFFB4AA), onTertiary = Color(0xFF690004), tertiaryContainer = Color(0xFF871F18), onTertiaryContainer = Color(0xFFFFDAD5),
    background = Color(0xFF11140F), onBackground = Color(0xFFE1E4DB), surface = Color(0xFF11140F), onSurface = Color(0xFFE1E4DB),
    surfaceVariant = Color(0xFF2B3228), onSurfaceVariant = Color(0xFFC0C9B9), surfaceContainerLowest = Color(0xFF0C0F0A), surfaceContainerLow = Color(0xFF191D17),
    surfaceContainer = Color(0xFF1D211B), surfaceContainerHigh = Color(0xFF272B25), surfaceContainerHighest = Color(0xFF32362F),
    outline = Color(0xFF8A9384), outlineVariant = Color(0xFF41493D), error = Color(0xFFFFB4AB), surfaceTint = Color.Transparent)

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
