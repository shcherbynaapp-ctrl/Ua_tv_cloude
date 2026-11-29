package ua.efir.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object EfirColors {
    val Background = Color(0xFF0A0E1A)
    val Surface = Color(0xFF131A2B)
    val SurfaceHigh = Color(0xFF1B2438)
    val Blue = Color(0xFF3D7BFF)
    val BlueDeep = Color(0xFF0B2A8F)
    val Yellow = Color(0xFFFFD43B)
    val Live = Color(0xFFFF4D5E)
    val Online = Color(0xFF34D399)
    val Muted = Color(0xFF8B96B0)

    val heroGradient = Brush.linearGradient(listOf(Color(0xFF1F5BFF), Color(0xFF6A3DFF), Color(0xFF0B2A8F)))
    val scrim = Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))

    /** Стабільний колір-заглушка для каналу без логотипа. */
    fun forName(name: String): Brush {
        val palettes = listOf(
            listOf(Color(0xFF1F5BFF), Color(0xFF0B2A8F)),
            listOf(Color(0xFFFFB020), Color(0xFFE0611B)),
            listOf(Color(0xFF10B981), Color(0xFF047857)),
            listOf(Color(0xFFEC4899), Color(0xFF9D174D)),
            listOf(Color(0xFF8B5CF6), Color(0xFF4C1D95)),
            listOf(Color(0xFF06B6D4), Color(0xFF0E7490)),
        )
        val p = palettes[(name.hashCode() and Int.MAX_VALUE) % palettes.size]
        return Brush.linearGradient(p)
    }
}

private val colors = darkColorScheme(
    primary = EfirColors.Blue,
    onPrimary = Color.White,
    secondary = EfirColors.Yellow,
    onSecondary = Color(0xFF1A1400),
    background = EfirColors.Background,
    onBackground = Color(0xFFE8ECF5),
    surface = EfirColors.Background,
    onSurface = Color(0xFFE8ECF5),
    surfaceVariant = EfirColors.Surface,
    onSurfaceVariant = EfirColors.Muted,
    surfaceContainer = EfirColors.Surface,
    surfaceContainerHigh = EfirColors.SurfaceHigh,
    surfaceContainerLow = EfirColors.Surface,
    secondaryContainer = Color(0xFF233057),
    onSecondaryContainer = Color.White,
    outline = Color(0xFF2A3550),
    error = EfirColors.Live,
)

private val typography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    )
}

@Composable
fun EfirTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
