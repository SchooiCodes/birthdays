package io.github.schooicodes.birthdays

import android.text.format.DateFormat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val Plum = Color(0xFF3A0A22)
val Cherry = Color(0xFFD4194B)
val Butter = Color(0xFFFFD84D)
val Flame = Color(0xFFFF8A2B)

private val Light = lightColorScheme(
    primary = Cherry, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFB3D1), onPrimaryContainer = Plum,
    secondary = Plum, secondaryContainer = Color(0xFFFFB3D1), onSecondaryContainer = Plum,
    background = Color.White, onBackground = Plum,
    surface = Color.White, onSurface = Plum,
    surfaceVariant = Color(0xFFFFEDF4), onSurfaceVariant = Color(0xFF7A4560),
    surfaceContainer = Color(0xFFFFEDF4), surfaceContainerHigh = Color(0xFFFFEDF4),
    surfaceContainerHighest = Color(0xFFFFEDF4), surfaceContainerLow = Color(0xFFFFEDF4),
    outline = Color(0xFFA8748F), outlineVariant = Color(0xFFF3D3E0),
    error = Color(0xFFB3261E), inverseSurface = Plum, inverseOnSurface = Color.White,
    inversePrimary = Butter,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF7FA8), onPrimary = Plum,
    primaryContainer = Color(0xFF8C1F52), onPrimaryContainer = Color(0xFFFFEAF2),
    secondary = Color(0xFFFFEAF2), secondaryContainer = Color(0xFF8C1F52), onSecondaryContainer = Color(0xFFFFEAF2),
    background = Color(0xFF1F0A15), onBackground = Color(0xFFFFEAF2),
    surface = Color(0xFF1F0A15), onSurface = Color(0xFFFFEAF2),
    surfaceVariant = Color(0xFF351426), onSurfaceVariant = Color(0xFFDDA9C1),
    surfaceContainer = Color(0xFF351426), surfaceContainerHigh = Color(0xFF351426),
    surfaceContainerHighest = Color(0xFF351426), surfaceContainerLow = Color(0xFF351426),
    outline = Color(0xFFA8748F), outlineVariant = Color(0xFF4F2239),
    error = Color(0xFFFFB4AB), inverseSurface = Color(0xFFFFEAF2), inverseOnSurface = Plum,
    inversePrimary = Cherry,
)

/** Each person keeps one of these, so they're recognisable in the list and the calendar. All carry plum text. */
private val PersonColors = listOf(Butter, Color(0xFF9BE3C4), Color(0xFF9CD3FF), Color(0xFFFFB38A), Color(0xFFD3BDFF))
val Person.color: Color get() = PersonColors[Math.floorMod(id.hashCode(), PersonColors.size)]

@OptIn(ExperimentalTextApi::class)
private fun family(res: Int) = FontFamily(listOf(400, 500, 600, 700).map {
    Font(res, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})

val Fredoka = family(R.font.fredoka)
private val Figtree = family(R.font.figtree)

private fun display(size: Int, weight: Int = 600) =
    TextStyle(fontFamily = Fredoka, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = (size * 1.1).sp)
private fun text(size: Int, weight: Int = 400) =
    TextStyle(fontFamily = Figtree, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = (size * 1.4).sp)

private val Type = Typography(
    displaySmall = display(40), headlineMedium = display(28), headlineSmall = display(24),
    titleLarge = display(22), titleMedium = text(17, 600), titleSmall = text(15, 600),
    bodyLarge = text(17), bodyMedium = text(15), bodySmall = text(13),
    labelLarge = text(15, 600), labelMedium = text(13, 600), labelSmall = text(13, 500),
)

@Composable
fun BirthdaysTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(if (dark) Dark else Light, typography = Type, content = content)

/** Formats with a skeleton such as "EEEEdMMMM", in the order the person's language uses. */
fun LocalDate.format(skeleton: String): String {
    val locale = Locale.getDefault()
    return format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

/** The date of birth, with the year if it's known. */
fun Person.birthDate(): String = LocalDate.of(year ?: 2000, month, day).format(if (year != null) "dMMMMy" else "dMMMM")
