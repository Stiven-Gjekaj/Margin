package io.github.stivengjekaj.margin.core.theme

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The full visual description of the app.
 * The app stores it as JSON. [schemaVersion] lets [ThemeCodec] migrate old files.
 * Colors are hex strings in the form "#RRGGBB" or "#AARRGGBB".
 */
@Serializable
data class ThemeSpec(
    val schemaVersion: Int = ThemeCodec.CURRENT_SCHEMA,
    val id: String,
    val name: String,
    val isDark: Boolean,
    /** When true and the device supports it, the colors come from the wallpaper. */
    val dynamicColor: Boolean = false,
    val colors: ThemeColors,
    val typography: ThemeTypography = ThemeTypography(),
    val shape: ThemeShape = ThemeShape(),
    val backgrounds: ThemeBackgrounds = ThemeBackgrounds(),
    val icons: ThemeIcons = ThemeIcons(),
)

@Serializable
data class ThemeColors(
    val background: String,
    val surface: String,
    val surfaceHigh: String,
    val surfaceHighest: String,
    val primary: String,
    val onPrimary: String,
    val secondary: String,
    val onSecondary: String,
    val accent: String,
    val onAccent: String,
    val textPrimary: String,
    val textSecondary: String,
    val textTertiary: String,
    val border: String,
    val error: String,
    val onError: String,
    val mentionHighlight: String,
    /** Five colors from the lowest to the highest calendar density. */
    val densityRamp: List<String>,
)

/** A reference to a font. */
@Serializable
sealed interface FontRef {
    /** A platform family: "sans", "serif", "mono", or "cursive". */
    @Serializable
    @SerialName("system")
    data class System(val family: String) : FontRef

    /** A font that the app ships. The id is a key in the bundled font table. */
    @Serializable
    @SerialName("bundled")
    data class Bundled(val id: String) : FontRef

    /** A font file that the user imported. The name is a file in the app font folder. */
    @Serializable
    @SerialName("imported")
    data class Imported(val fileName: String) : FontRef
}

@Serializable
data class ThemeTypography(
    val ui: FontRef = FontRef.System("sans"),
    val editor: FontRef = FontRef.System("sans"),
    val headings: FontRef = FontRef.System("sans"),
    val mono: FontRef = FontRef.System("mono"),
    /** Multiplies all text sizes. */
    val sizeScale: Float = 1f,
    /** Multiplies all line heights. */
    val lineHeightScale: Float = 1f,
    /** Letter spacing in em, added to every style. */
    val letterSpacing: Float = 0f,
)

@Serializable
enum class Density { COMPACT, COMFORTABLE, SPACIOUS }

@Serializable
data class ThemeShape(
    val cornerRadiusDp: Float = 16f,
    val cardElevationDp: Float = 0f,
    val cardBorder: Boolean = true,
    val density: Density = Density.COMFORTABLE,
)

@Serializable
enum class BackgroundKind { SOLID, GRADIENT, IMAGE }

@Serializable
data class BackgroundSpec(
    val kind: BackgroundKind = BackgroundKind.SOLID,
    /** For SOLID, the first color. For GRADIENT, two or more colors. Empty means the theme background. */
    val colors: List<String> = emptyList(),
    val gradientAngle: Float = 135f,
    /** A file name in the app background folder. */
    val imageFile: String? = null,
    val blurDp: Float = 0f,
    /** 0 is no dim, 1 is black. */
    val dim: Float = 0f,
    val tint: String? = null,
    val tintStrength: Float = 0f,
    val parallax: Boolean = false,
)

@Serializable
data class ThemeBackgrounds(
    val notes: BackgroundSpec = BackgroundSpec(),
    val calendar: BackgroundSpec = BackgroundSpec(),
    val dashboard: BackgroundSpec = BackgroundSpec(),
)

@Serializable
enum class IconStyle { OUTLINED, FILLED, ROUNDED }

@Serializable
data class ThemeIcons(
    val style: IconStyle = IconStyle.ROUNDED,
    /** The package name of an installed launcher icon pack, or null. */
    val iconPackPackage: String? = null,
)
