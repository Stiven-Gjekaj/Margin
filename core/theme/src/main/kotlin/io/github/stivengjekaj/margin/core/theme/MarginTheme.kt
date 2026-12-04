package io.github.stivengjekaj.margin.core.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The resolved colors of the active theme. */
@Immutable
data class MarginColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val border: Color,
    val error: Color,
    val onError: Color,
    val mentionHighlight: Color,
    val densityRamp: List<Color>,
    val isDark: Boolean,
) {
    /** The ramp color for [level] in 0..4. Values out of range clamp. */
    fun density(level: Int): Color = densityRamp[level.coerceIn(0, densityRamp.lastIndex)]
}

/** The resolved text styles of the active theme. */
@Immutable
data class MarginType(
    val display: TextStyle,
    val title: TextStyle,
    val heading1: TextStyle,
    val heading2: TextStyle,
    val heading3: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val editor: TextStyle,
    val mono: TextStyle,
    val editorFamily: FontFamily,
    val headingFamily: FontFamily,
    val monoFamily: FontFamily,
)

/** The resolved shapes and sizes of the active theme. */
@Immutable
data class MarginShapes(
    val small: RoundedCornerShape,
    val medium: RoundedCornerShape,
    val large: RoundedCornerShape,
    val pill: RoundedCornerShape,
    val cardElevation: Dp,
    val cardBorder: Boolean,
    val radius: Dp,
)

/** The spacing scale. It changes with the density of the theme. */
@Immutable
data class MarginSpacing(
    val xs: Dp,
    val sm: Dp,
    val md: Dp,
    val lg: Dp,
    val xl: Dp,
    val listItemVertical: Dp,
    val screenGutter: Dp,
)

/** The values that every themed composable reads. */
object Margin {
    val colors: MarginColors @Composable get() = LocalMarginColors.current
    val type: MarginType @Composable get() = LocalMarginType.current
    val shapes: MarginShapes @Composable get() = LocalMarginShapes.current
    val spacing: MarginSpacing @Composable get() = LocalMarginSpacing.current
    val spec: ThemeSpec @Composable get() = LocalThemeSpec.current
}

val LocalMarginColors = staticCompositionLocalOf { resolveColors(ThemePresets.Light.colors, false) }
val LocalMarginType = staticCompositionLocalOf { resolveType(ThemeTypography(), FontResolver.Default) }
val LocalMarginShapes = staticCompositionLocalOf { resolveShapes(ThemeShape()) }
val LocalMarginSpacing = staticCompositionLocalOf { resolveSpacing(Density.COMFORTABLE) }
val LocalThemeSpec = staticCompositionLocalOf { ThemePresets.Light }

/** Applies [spec] to the content and to all Material 3 components inside it. */
@Composable
fun MarginTheme(
    spec: ThemeSpec,
    fontResolver: FontResolver = FontResolver.Default,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = remember(spec, context) {
        if (spec.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (spec.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            fromMaterialScheme(scheme, spec.colors, spec.isDark)
        } else {
            resolveColors(spec.colors, spec.isDark)
        }
    }
    val type = remember(spec.typography, fontResolver) { resolveType(spec.typography, fontResolver) }
    val shapes = remember(spec.shape) { resolveShapes(spec.shape) }
    val spacing = remember(spec.shape.density) { resolveSpacing(spec.shape.density) }
    val scheme = remember(colors) { toMaterialScheme(colors) }
    val typography = remember(type) { toMaterialTypography(type) }
    CompositionLocalProvider(
        LocalThemeSpec provides spec,
        LocalMarginColors provides colors,
        LocalMarginType provides type,
        LocalMarginShapes provides shapes,
        LocalMarginSpacing provides spacing,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = Shapes(
                extraSmall = shapes.small,
                small = shapes.small,
                medium = shapes.medium,
                large = shapes.large,
                extraLarge = shapes.large,
            ),
            content = content,
        )
    }
}

fun hex(value: String): Color = Color(ColorMath.parseOrFallback(value))

fun resolveColors(c: ThemeColors, isDark: Boolean): MarginColors = MarginColors(
    background = hex(c.background),
    surface = hex(c.surface),
    surfaceHigh = hex(c.surfaceHigh),
    surfaceHighest = hex(c.surfaceHighest),
    primary = hex(c.primary),
    onPrimary = hex(c.onPrimary),
    secondary = hex(c.secondary),
    onSecondary = hex(c.onSecondary),
    accent = hex(c.accent),
    onAccent = hex(c.onAccent),
    textPrimary = hex(c.textPrimary),
    textSecondary = hex(c.textSecondary),
    textTertiary = hex(c.textTertiary),
    border = hex(c.border),
    error = hex(c.error),
    onError = hex(c.onError),
    mentionHighlight = hex(c.mentionHighlight),
    densityRamp = c.densityRamp.ifEmpty { listOf(c.surfaceHigh, c.primary) }.map(::hex),
    isDark = isDark,
)

/** Builds theme colors from a wallpaper scheme. The ramp is a mix from surface to primary. */
fun fromMaterialScheme(s: ColorScheme, fallback: ThemeColors, isDark: Boolean): MarginColors {
    val base = resolveColors(fallback, isDark)
    val ramp = (0..4).map { i ->
        Color(ColorMath.lerp(s.surfaceContainerHigh.toArgb(), s.primary.toArgb(), 0.15f + i * 0.2f))
    }
    return base.copy(
        background = s.background,
        surface = s.surface,
        surfaceHigh = s.surfaceContainerHigh,
        surfaceHighest = s.surfaceContainerHighest,
        primary = s.primary,
        onPrimary = s.onPrimary,
        secondary = s.secondary,
        onSecondary = s.onSecondary,
        accent = s.tertiary,
        onAccent = s.onTertiary,
        textPrimary = s.onSurface,
        textSecondary = s.onSurfaceVariant,
        textTertiary = s.outline,
        border = s.outlineVariant,
        error = s.error,
        onError = s.onError,
        mentionHighlight = s.tertiary,
        densityRamp = ramp,
    )
}

/** Maps theme colors to Material roles, so that stock components follow the theme. */
fun toMaterialScheme(c: MarginColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.primary,
        onPrimary = c.onPrimary,
        primaryContainer = c.surfaceHighest,
        onPrimaryContainer = c.textPrimary,
        secondary = c.secondary,
        onSecondary = c.onSecondary,
        secondaryContainer = c.surfaceHigh,
        onSecondaryContainer = c.textPrimary,
        tertiary = c.accent,
        onTertiary = c.onAccent,
        tertiaryContainer = c.surfaceHighest,
        onTertiaryContainer = c.textPrimary,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceHigh,
        onSurfaceVariant = c.textSecondary,
        surfaceTint = c.primary,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.surfaceHigh,
        surfaceContainerHighest = c.surfaceHighest,
        surfaceBright = c.surfaceHigh,
        surfaceDim = c.background,
        inverseSurface = c.textPrimary,
        inverseOnSurface = c.background,
        inversePrimary = c.surface,
        outline = c.textTertiary,
        outlineVariant = c.border,
        error = c.error,
        onError = c.onError,
        errorContainer = c.surfaceHighest,
        onErrorContainer = c.error,
        scrim = Color(ColorMath.argb(255, 0, 0, 0)),
    )
}

fun resolveType(t: ThemeTypography, fonts: FontResolver): MarginType {
    val ui = fonts.resolve(t.ui)
    val editor = fonts.resolve(t.editor)
    val heading = fonts.resolve(t.headings)
    val mono = fonts.resolve(t.mono)
    fun style(family: FontFamily, size: Float, line: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = (size * t.sizeScale).sp,
        lineHeight = (line * t.sizeScale * t.lineHeightScale).sp,
        letterSpacing = t.letterSpacing.em,
    )
    return MarginType(
        display = style(heading, 32f, 40f, FontWeight.SemiBold),
        title = style(heading, 22f, 28f, FontWeight.SemiBold),
        heading1 = style(heading, 26f, 34f, FontWeight.Bold),
        heading2 = style(heading, 22f, 30f, FontWeight.Bold),
        heading3 = style(heading, 18f, 26f, FontWeight.SemiBold),
        body = style(ui, 16f, 24f),
        bodySmall = style(ui, 14f, 20f),
        label = style(ui, 14f, 20f, FontWeight.Medium),
        caption = style(ui, 12f, 16f),
        editor = style(editor, 17f, 27f),
        mono = style(mono, 14f, 20f),
        editorFamily = editor,
        headingFamily = heading,
        monoFamily = mono,
    )
}

fun toMaterialTypography(t: MarginType): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = t.display.copy(fontSize = t.display.fontSize * 1.5f, lineHeight = t.display.lineHeight * 1.4f),
        displayMedium = t.display.copy(fontSize = t.display.fontSize * 1.2f, lineHeight = t.display.lineHeight * 1.15f),
        displaySmall = t.display,
        headlineLarge = t.heading1,
        headlineMedium = t.heading2,
        headlineSmall = t.heading3,
        titleLarge = t.title,
        titleMedium = t.label.copy(fontSize = t.body.fontSize, lineHeight = t.body.lineHeight),
        titleSmall = t.label,
        bodyLarge = t.body,
        bodyMedium = t.bodySmall,
        bodySmall = t.caption,
        labelLarge = t.label,
        labelMedium = t.caption.copy(fontWeight = FontWeight.Medium),
        labelSmall = t.caption,
    )
}

fun resolveShapes(s: ThemeShape): MarginShapes {
    val r = s.cornerRadiusDp.coerceIn(0f, 40f)
    return MarginShapes(
        small = RoundedCornerShape((r * 0.5f).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((r * 1.4f).dp),
        pill = RoundedCornerShape(50),
        cardElevation = s.cardElevationDp.coerceIn(0f, 12f).dp,
        cardBorder = s.cardBorder,
        radius = r.dp,
    )
}

fun resolveSpacing(d: Density): MarginSpacing {
    val f = when (d) {
        Density.COMPACT -> 0.75f
        Density.COMFORTABLE -> 1f
        Density.SPACIOUS -> 1.3f
    }
    return MarginSpacing(
        xs = (4 * f).dp,
        sm = (8 * f).dp,
        md = (12 * f).dp,
        lg = (16 * f).dp,
        xl = (24 * f).dp,
        listItemVertical = (10 * f).dp,
        screenGutter = 16.dp,
    )
}
