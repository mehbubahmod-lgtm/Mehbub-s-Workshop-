package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.state.ThemeMode

val LocalIsLiquidTheme = compositionLocalOf { false }
val LocalThemeMode = compositionLocalOf { ThemeMode.LIGHT }

private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KormoshalaTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    appLanguage: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.DARK -> DarkColors
        ThemeMode.LIGHT -> LightColors
    }
    val localizedStrings = stringsFor(appLanguage)

    CompositionLocalProvider(
        LocalIsLiquidTheme provides false,
        LocalThemeMode provides themeMode,
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides localizedStrings,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/**
 * Airy iridescent frosted glass backdrop featuring soft sky-blue, whisper lavender,
 * and blush-pearl ambient clouds with translucent 3D glass bubbles peeking beneath
 * frosted white cards (Light) or deep obsidian aurora glass glow (Dark).
 */
@Composable
fun IridescentGlassBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isDark) {
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(color = LightBackground)
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "liquid_glass_ambient")
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "liquid_blob_drift_phase",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sx = kotlin.math.sin(driftPhase)
        val cx = kotlin.math.cos(driftPhase)

        drawRect(color = DarkBackground)
        val topCenter = Offset(w * (0.88f + sx * 0.04f), h * (0.14f + cx * 0.025f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1B3A5C).copy(alpha = 0.44f),
                    Color(0xFF1D2246).copy(alpha = 0.22f),
                    Color.Transparent,
                ),
                center = topCenter,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = topCenter,
        )
        val botCenter = Offset(w * (0.14f - sx * 0.035f), h * (0.72f - cx * 0.02f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF28204B).copy(alpha = 0.36f),
                    Color(0xFF112942).copy(alpha = 0.18f),
                    Color.Transparent,
                ),
                center = botCenter,
                radius = w * 0.75f,
            ),
            radius = w * 0.75f,
            center = botCenter,
        )
    }
}

@Composable
fun LiquidAuroraBackdrop(modifier: Modifier = Modifier) {
    IridescentGlassBackdrop(isDark = false, modifier = modifier)
}
