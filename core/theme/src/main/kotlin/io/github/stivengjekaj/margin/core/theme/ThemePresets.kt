package io.github.stivengjekaj.margin.core.theme

/** The themes that the app ships. The user can copy and change each one. */
object ThemePresets {
    val Light = ThemeSpec(
        id = "light",
        name = "Light",
        isDark = false,
        colors = ThemeColors(
            background = "#FAFAF7",
            surface = "#FFFFFF",
            surfaceHigh = "#F1F1EC",
            surfaceHighest = "#E6E6DF",
            primary = "#3A5BA0",
            onPrimary = "#FFFFFF",
            secondary = "#5D6B7A",
            onSecondary = "#FFFFFF",
            accent = "#C2410C",
            onAccent = "#FFFFFF",
            textPrimary = "#1B1B1A",
            textSecondary = "#4A4A46",
            textTertiary = "#6E6E68",
            border = "#DADAD2",
            error = "#B3261E",
            onError = "#FFFFFF",
            mentionHighlight = "#C2410C",
            densityRamp = listOf("#E8EEF9", "#C6D4EE", "#94AEDD", "#5F84C5", "#3A5BA0"),
        ),
    )

    val Dark = ThemeSpec(
        id = "dark",
        name = "Dark",
        isDark = true,
        colors = ThemeColors(
            background = "#121314",
            surface = "#1A1B1D",
            surfaceHigh = "#232427",
            surfaceHighest = "#2D2F33",
            primary = "#9DB5F0",
            onPrimary = "#0E1A33",
            secondary = "#AAB6C3",
            onSecondary = "#16202B",
            accent = "#FB923C",
            onAccent = "#2A1203",
            textPrimary = "#ECECEA",
            textSecondary = "#C2C2BE",
            textTertiary = "#9A9A95",
            border = "#34363A",
            error = "#F2B8B5",
            onError = "#601410",
            mentionHighlight = "#FB923C",
            densityRamp = listOf("#1E2633", "#27395A", "#36528A", "#5476BE", "#9DB5F0"),
        ),
    )

    val Amoled = Dark.copy(
        id = "amoled",
        name = "AMOLED black",
        colors = Dark.colors.copy(
            background = "#000000",
            surface = "#000000",
            surfaceHigh = "#0E0E0F",
            surfaceHighest = "#1A1A1C",
            border = "#262628",
        ),
        shape = ThemeShape(cardBorder = true, cardElevationDp = 0f),
    )

    /** Uses the wallpaper colors on Android 12 and newer. On older devices it shows as [Light] or [Dark]. */
    val MaterialYouLight = Light.copy(id = "material_you_light", name = "Material You (light)", dynamicColor = true)
    val MaterialYouDark = Dark.copy(id = "material_you_dark", name = "Material You (dark)", dynamicColor = true)

    val Paper = ThemeSpec(
        id = "paper",
        name = "Paper",
        isDark = false,
        colors = ThemeColors(
            background = "#F4EFE4",
            surface = "#FBF8F1",
            surfaceHigh = "#ECE5D6",
            surfaceHighest = "#E2D9C5",
            primary = "#7A4E2D",
            onPrimary = "#FFFFFF",
            secondary = "#6B6150",
            onSecondary = "#FFFFFF",
            accent = "#A23B2A",
            onAccent = "#FFFFFF",
            textPrimary = "#2B2418",
            textSecondary = "#51473A",
            textTertiary = "#6F6453",
            border = "#D6CBB4",
            error = "#A1281C",
            onError = "#FFFFFF",
            mentionHighlight = "#A23B2A",
            densityRamp = listOf("#EADCC3", "#DBC09A", "#C69C6D", "#A8754A", "#7A4E2D"),
        ),
        typography = ThemeTypography(
            editor = FontRef.Bundled("lora"),
            headings = FontRef.Bundled("lora"),
        ),
        shape = ThemeShape(cornerRadiusDp = 6f, cardBorder = true),
    )

    val Fjord = ThemeSpec(
        id = "fjord",
        name = "Fjord",
        isDark = true,
        colors = ThemeColors(
            background = "#1E232B",
            surface = "#252B35",
            surfaceHigh = "#2D3440",
            surfaceHighest = "#37404E",
            primary = "#8CC4D8",
            onPrimary = "#0B2630",
            secondary = "#9FB3C8",
            onSecondary = "#14212E",
            accent = "#E5B566",
            onAccent = "#2B1E05",
            textPrimary = "#E6EBF2",
            textSecondary = "#BCC6D3",
            textTertiary = "#94A1B2",
            border = "#3A4352",
            error = "#E58A8A",
            onError = "#3A0B0B",
            mentionHighlight = "#E5B566",
            densityRamp = listOf("#2A3644", "#2F4D5C", "#3C6B7D", "#5B97AB", "#8CC4D8"),
        ),
        shape = ThemeShape(cornerRadiusDp = 12f),
    )

    val Moss = ThemeSpec(
        id = "moss",
        name = "Moss",
        isDark = true,
        colors = ThemeColors(
            background = "#141A15",
            surface = "#1B231C",
            surfaceHigh = "#232D24",
            surfaceHighest = "#2C382D",
            primary = "#A6D49F",
            onPrimary = "#10260E",
            secondary = "#B7C4A8",
            onSecondary = "#1D2615",
            accent = "#E8C170",
            onAccent = "#2C1F02",
            textPrimary = "#E5EDE2",
            textSecondary = "#BDC9B8",
            textTertiary = "#95A391",
            border = "#334033",
            error = "#F0A39B",
            onError = "#3D0E09",
            mentionHighlight = "#E8C170",
            densityRamp = listOf("#202B21", "#2B4229", "#3E6239", "#68945F", "#A6D49F"),
        ),
        typography = ThemeTypography(mono = FontRef.Bundled("jetbrains_mono")),
        shape = ThemeShape(cornerRadiusDp = 20f, cardBorder = false, cardElevationDp = 1f),
    )

    val Lilac = ThemeSpec(
        id = "lilac",
        name = "Lilac",
        isDark = false,
        colors = ThemeColors(
            background = "#F7F4FB",
            surface = "#FFFFFF",
            surfaceHigh = "#EFE9F7",
            surfaceHighest = "#E4DBF1",
            primary = "#6A4FB0",
            onPrimary = "#FFFFFF",
            secondary = "#6E6386",
            onSecondary = "#FFFFFF",
            accent = "#B4237A",
            onAccent = "#FFFFFF",
            textPrimary = "#1F1A29",
            textSecondary = "#463F55",
            textTertiary = "#686076",
            border = "#DCD3EA",
            error = "#B3261E",
            onError = "#FFFFFF",
            mentionHighlight = "#B4237A",
            densityRamp = listOf("#EEE8F8", "#D6C9F0", "#B39DE2", "#8D72CB", "#6A4FB0"),
        ),
        typography = ThemeTypography(ui = FontRef.Bundled("nunito"), headings = FontRef.Bundled("nunito")),
        shape = ThemeShape(cornerRadiusDp = 24f, density = Density.SPACIOUS),
    )

    val all: List<ThemeSpec> = listOf(MaterialYouLight, MaterialYouDark, Light, Dark, Amoled, Paper, Fjord, Moss, Lilac)

    fun byId(id: String): ThemeSpec? = all.firstOrNull { it.id == id }
}
