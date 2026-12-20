package com.example.ui.theme

import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.R

enum class ThemeMode(val key: String, val label: String, val subtitle: String) {
    DEFAULT("default", "3D Blue Glass", "Deep sapphire glassmorphism"),
    DARK("dark", "Midnight OLED", "Ultra-dark battery friendly"),
    AUTO("auto", "Auto Day/Night", "Follows system appearance"),
    NATURE_3D("nature_3d", "3D Nature", "Emerald alpine glass aurora"),
    BUTTERFLY_3D("butterfly_3d", "Butterfly 3D", "Iridescent violet morpho glow"),
    CUSTOM("custom", "Custom Backdrop", "Your own gallery wallpaper");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

@Immutable
data class GlassPalette(
    val mode: ThemeMode,
    val isDark: Boolean,
    val bgStart: Color,
    val bgMid: Color,
    val bgEnd: Color,
    val glassCard: Color,
    val glassCardStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val navBarSurface: Color,
    @param:DrawableRes val backgroundRes: Int? = null,
    val customBackgroundUri: String? = null,
    val scrimColor: Color = Color(0x66040C1B)
)

val LocalGlassPalette = staticCompositionLocalOf {
    buildGlassPalette(ThemeMode.DEFAULT, systemDark = true, customUri = null)
}

fun buildGlassPalette(
    mode: ThemeMode,
    systemDark: Boolean,
    customUri: String?
): GlassPalette = when (mode) {
    ThemeMode.DEFAULT -> GlassPalette(
        mode = mode,
        isDark = true,
        bgStart = NexBlueBgStart,
        bgMid = NexBlueBgMid,
        bgEnd = NexBlueBgEnd,
        glassCard = NexBlueGlass,
        glassCardStrong = NexBlueGlassStrong,
        glassBorder = NexBlueBorder,
        glassHighlight = Color(0x33FFFFFF),
        textPrimary = NexBlueOnSurface,
        textSecondary = NexBlueOnSurfaceMuted,
        accent = NexBluePrimary,
        accentSecondary = NexBlueSecondary,
        accentTertiary = NexBlueTertiary,
        navBarSurface = Color(0xE6051228),
        scrimColor = Color(0x40020814)
    )
    ThemeMode.DARK -> GlassPalette(
        mode = mode,
        isDark = true,
        bgStart = NexDarkBgStart,
        bgMid = NexDarkBgMid,
        bgEnd = NexDarkBgEnd,
        glassCard = NexDarkGlass,
        glassCardStrong = NexDarkGlassStrong,
        glassBorder = NexDarkBorder,
        glassHighlight = Color(0x26FFFFFF),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        accent = NexDarkPrimary,
        accentSecondary = NexDarkSecondary,
        accentTertiary = NexDarkTertiary,
        navBarSurface = Color(0xEE03060E),
        scrimColor = Color(0x44000000)
    )
    ThemeMode.AUTO -> if (systemDark) {
        buildGlassPalette(ThemeMode.DEFAULT, systemDark = true, customUri = customUri).copy(mode = ThemeMode.AUTO)
    } else {
        GlassPalette(
            mode = mode,
            isDark = false,
            bgStart = NexLightBgStart,
            bgMid = NexLightBgMid,
            bgEnd = NexLightBgEnd,
            glassCard = NexLightGlass,
            glassCardStrong = NexLightGlassStrong,
            glassBorder = NexLightBorder,
            glassHighlight = Color(0xCCFFFFFF),
            textPrimary = NexLightOnSurface,
            textSecondary = NexLightOnSurfaceMuted,
            accent = NexLightPrimary,
            accentSecondary = NexLightSecondary,
            accentTertiary = NexLightTertiary,
            navBarSurface = Color(0xEEF1F7FF),
            scrimColor = Color(0x20FFFFFF)
        )
    }
    ThemeMode.NATURE_3D -> GlassPalette(
        mode = mode,
        isDark = true,
        bgStart = Color(0xFF041C21),
        bgMid = Color(0xFF07323B),
        bgEnd = Color(0xFF0A414A),
        glassCard = NexNatureGlass,
        glassCardStrong = NexNatureGlassStrong,
        glassBorder = NexNatureBorder,
        glassHighlight = Color(0x38D1FAE5),
        textPrimary = NexNatureOnSurface,
        textSecondary = NexNatureOnSurfaceMuted,
        accent = NexNaturePrimary,
        accentSecondary = NexNatureSecondary,
        accentTertiary = NexNatureTertiary,
        navBarSurface = Color(0xE8041C21),
        backgroundRes = R.drawable.img_bg_nature_3d,
        scrimColor = Color(0x6604171D)
    )
    ThemeMode.BUTTERFLY_3D -> GlassPalette(
        mode = mode,
        isDark = true,
        bgStart = Color(0xFF0B0721),
        bgMid = Color(0xFF160E3B),
        bgEnd = Color(0xFF1B1B4F),
        glassCard = NexButterflyGlass,
        glassCardStrong = NexButterflyGlassStrong,
        glassBorder = NexButterflyBorder,
        glassHighlight = Color(0x38EDE9FE),
        textPrimary = NexButterflyOnSurface,
        textSecondary = NexButterflyOnSurfaceMuted,
        accent = NexButterflyPrimary,
        accentSecondary = NexButterflySecondary,
        accentTertiary = NexButterflyTertiary,
        navBarSurface = Color(0xE80B0720),
        backgroundRes = R.drawable.img_bg_butterfly_3d,
        scrimColor = Color(0x6609051A)
    )
    ThemeMode.CUSTOM -> GlassPalette(
        mode = mode,
        isDark = true,
        bgStart = NexBlueBgStart,
        bgMid = NexBlueBgMid,
        bgEnd = NexBlueBgEnd,
        glassCard = Color(0x66081A33),
        glassCardStrong = Color(0xCC061326),
        glassBorder = Color(0x667DD3FC),
        glassHighlight = Color(0x33FFFFFF),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        accent = NexBluePrimary,
        accentSecondary = NexBlueSecondary,
        accentTertiary = NexBlueTertiary,
        navBarSurface = Color(0xEB051022),
        customBackgroundUri = customUri,
        scrimColor = Color(0x88040C1B)
    )
}

private fun GlassPalette.toColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF031527),
        primaryContainer = glassCardStrong,
        onPrimaryContainer = textPrimary,
        secondary = accentSecondary,
        onSecondary = Color(0xFF031527),
        secondaryContainer = glassCard,
        onSecondaryContainer = textPrimary,
        tertiary = accentTertiary,
        onTertiary = Color(0xFF031527),
        background = bgStart,
        onBackground = textPrimary,
        surface = glassCardStrong,
        onSurface = textPrimary,
        surfaceVariant = glassCard,
        onSurfaceVariant = textSecondary,
        outline = glassBorder,
        outlineVariant = glassHighlight,
        error = AccentDanger,
        onError = Color(0xFF2B0208)
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD6EEFF),
        onPrimaryContainer = textPrimary,
        secondary = accentSecondary,
        onSecondary = Color.White,
        secondaryContainer = glassCard,
        onSecondaryContainer = textPrimary,
        tertiary = accentTertiary,
        onTertiary = Color.White,
        background = bgStart,
        onBackground = textPrimary,
        surface = glassCardStrong,
        onSurface = textPrimary,
        surfaceVariant = glassCard,
        onSurfaceVariant = textSecondary,
        outline = glassBorder,
        outlineVariant = glassHighlight,
        error = Color(0xFFE11D48),
        onError = Color.White
    )
}

val NexFileOShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/**
 * Single centralized Theme Engine controlled exclusively from MainActivity.
 * Every screen, dialog, sheet, toolbar, and control inherits LocalGlassPalette & MaterialTheme.
 */
@Composable
fun NexFileOTheme(
    themeMode: ThemeMode,
    customBackgroundUri: String?,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = buildGlassPalette(themeMode, systemDark, customBackgroundUri)
    val colorScheme = palette.toColorScheme()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
            }
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexFileOTypography,
            shapes = NexFileOShapes,
            content = content
        )
    }
}
