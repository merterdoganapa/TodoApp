package com.mea.todoapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.mea.todoapp.R
import com.mea.todoapp.data.settings.Accent
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.data.settings.ThemeMode
import com.mea.todoapp.domain.Priority
import kotlinx.coroutines.flow.map

/** Hue and strength of each accent. Every other color in the scheme is derived from these. */
private val Accent.seed: Pair<Float, Float>
    get() = when (this) {
        Accent.PINE -> 164f to 54f
        Accent.OCEAN -> 262f to 62f
        Accent.PLUM -> 312f to 56f
        Accent.CORAL -> 22f to 72f
        Accent.AMBER -> 56f to 70f
        Accent.GRAPHITE -> 250f to 10f
    }

private fun tone(hue: Float, chroma: Float, tone: Int) = Color(ColorUtils.M3HCTToColor(hue, chroma, tone.toFloat()))

fun accentPreview(accent: Accent): Color = accent.seed.let { (hue, chroma) -> tone(hue, chroma, 50) }

fun appColorScheme(accent: Accent, dark: Boolean): ColorScheme = accent.seed.let { (hue, chroma) -> scheme(hue, chroma, dark) }

/** A scheme in the color the user picked for a list, so that each list has its own look. */
fun colorSchemeOf(color: Int, dark: Boolean): ColorScheme {
    val hct = FloatArray(3).also { ColorUtils.colorToM3HCT(color, it) }
    return scheme(hct[0], hct[1].coerceIn(10f, 64f), dark)
}

/** The page has a hint of the accent; [card]s stand out on it. */
private fun scheme(hue: Float, chroma: Float, dark: Boolean): ColorScheme {
    val tint = (chroma / 9).coerceAtMost(6f)
    fun p(t: Int) = tone(hue, chroma, t)
    // Large light areas in full strength would glow.
    fun soft(t: Int) = tone(hue, chroma * 0.5f, t)
    fun s(t: Int) = tone(hue, chroma / 2.6f, t)
    fun t(t: Int) = tone((hue + 62) % 360, chroma / 1.4f, t)
    fun n(t: Int) = tone(hue, tint, t)
    fun v(t: Int) = tone(hue, tint + 3, t)
    fun e(t: Int) = tone(25f, 78f, t)
    return if (dark) {
        darkColorScheme(
            primary = p(78), onPrimary = p(14), primaryContainer = tone(hue, chroma * 0.8f, 30), onPrimaryContainer = soft(92),
            inversePrimary = p(42),
            secondary = s(80), onSecondary = s(18), secondaryContainer = s(26), onSecondaryContainer = s(91),
            tertiary = t(80), onTertiary = t(18), tertiaryContainer = t(30), onTertiaryContainer = t(91),
            error = e(74), onError = e(16), errorContainer = e(28), onErrorContainer = e(91),
            background = n(6), onBackground = n(93), surface = n(6), onSurface = n(93),
            surfaceVariant = v(26), onSurfaceVariant = v(74), surfaceTint = p(78),
            inverseSurface = n(90), inverseOnSurface = n(16), outline = v(56), outlineVariant = v(26),
            surfaceBright = n(26), surfaceDim = n(6), surfaceContainerLowest = n(4), surfaceContainerLow = n(9),
            surfaceContainer = n(14), surfaceContainerHigh = n(19), surfaceContainerHighest = n(25),
        )
    } else {
        lightColorScheme(
            primary = p(45), onPrimary = Color.White, primaryContainer = soft(89), onPrimaryContainer = p(20),
            inversePrimary = p(80),
            secondary = s(40), onSecondary = Color.White, secondaryContainer = s(90), onSecondaryContainer = s(18),
            tertiary = t(42), onTertiary = Color.White, tertiaryContainer = t(90), onTertiaryContainer = t(18),
            error = e(46), onError = Color.White, errorContainer = e(92), onErrorContainer = e(24),
            background = n(96), onBackground = n(11), surface = n(96), onSurface = n(11),
            surfaceVariant = v(90), onSurfaceVariant = v(38), surfaceTint = p(45),
            inverseSurface = n(18), inverseOnSurface = n(95), outline = v(54), outlineVariant = v(86),
            surfaceBright = n(99), surfaceDim = n(87), surfaceContainerLowest = Color.White, surfaceContainerLow = n(96),
            surfaceContainer = n(92), surfaceContainerHigh = n(91), surfaceContainerHighest = n(89),
        )
    }
}

/** Material's own light palette has a nearly white page. Moves it down a step, so that cards show here too. */
private fun ColorScheme.withTintedPage() = copy(
    background = surfaceContainer, surface = surfaceContainer, surfaceContainerLow = surfaceContainer, surfaceContainer = surfaceContainerHigh,
)

val ColorScheme.isDark: Boolean get() = surface.luminance() < 0.5f

/** What tasks and groups of settings lie on. */
/** What cards lie on where they are gathered, as on a board. */
val ColorScheme.tray: Color get() = if (isDark) surfaceContainerLow else surfaceContainerHigh.copy(alpha = 0.7f)

val ColorScheme.card: Color get() = if (isDark) surfaceContainer else surfaceContainerLowest

/** Colors that mean something about a task. They stay the same whatever the accent or the list's color is. */
@Immutable
data class TaskColors(val high: Color, val medium: Color, val low: Color, val none: Color, val today: Color, val overdue: Color) {
    fun of(priority: Priority): Color = when (priority) {
        Priority.HIGH -> high
        Priority.MEDIUM -> medium
        Priority.LOW -> low
        Priority.NONE -> none
    }
}

val LocalTaskColors = staticCompositionLocalOf {
    TaskColors(Color.Red, Color.Yellow, Color.Blue, Color.Gray, Color.Green, Color.Red)
}

@OptIn(ExperimentalTextApi::class)
private val Nunito = FontFamily(
    listOf(400, 500, 600, 700, 800, 900).map {
        Font(R.font.nunito, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

private val AppTypography = Typography().run {
    fun TextStyle.app(size: Int, line: Int, weight: Int, spacing: Double = 0.0) = copy(
        fontFamily = Nunito, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp,
    )
    copy(
        displayLarge = displayLarge.app(64, 72, 800, -1.5),
        displayMedium = displayMedium.app(48, 56, 800, -1.0),
        displaySmall = displaySmall.app(36, 42, 800, -0.8),
        headlineLarge = headlineLarge.app(32, 38, 800, -0.6),
        headlineMedium = headlineMedium.app(28, 34, 800, -0.5),
        headlineSmall = headlineSmall.app(24, 30, 800, -0.4),
        titleLarge = titleLarge.app(21, 27, 800, -0.2),
        titleMedium = titleMedium.app(17, 23, 800),
        titleSmall = titleSmall.app(15, 20, 700),
        bodyLarge = bodyLarge.app(16, 22, 500),
        bodyMedium = bodyMedium.app(14, 20, 500),
        bodySmall = bodySmall.app(13, 18, 500),
        labelLarge = labelLarge.app(14, 20, 700),
        labelMedium = labelMedium.app(13, 16, 700),
        labelSmall = labelSmall.app(12, 16, 700),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun TodoTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isDark(settings.theme)
    val context = LocalContext.current
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = remember(dark, dynamic, settings.accent, context) {
        when {
            dynamic && dark -> dynamicDarkColorScheme(context)
            dynamic -> dynamicLightColorScheme(context).withTintedPage()
            else -> appColorScheme(settings.accent, dark)
        }
    }
    val taskColors = remember(dark, colors) {
        val t = if (dark) 70 else 54
        TaskColors(
            high = tone(25f, 84f, t), medium = tone(64f, 70f, t + 8), low = tone(258f, 64f, t), none = colors.outline,
            today = tone(158f, 52f, if (dark) 76 else 44), overdue = tone(25f, 80f, if (dark) 74 else 46),
        )
    }
    CompositionLocalProvider(LocalTaskColors provides taskColors) {
        MaterialExpressiveTheme(
            colorScheme = colors, motionScheme = MotionScheme.expressive(), shapes = AppShapes, typography = AppTypography, content = content,
        )
    }
}

/** Shows [content] in the color of a list or tag. Null keeps the accent. */
@Composable
fun ColoredTheme(color: Int?, content: @Composable () -> Unit) {
    val current = MaterialTheme.colorScheme
    val colors = remember(color, current) { if (color == null) current else colorSchemeOf(color, current.isDark) }
    MaterialTheme(colorScheme = colors, content = content)
}
