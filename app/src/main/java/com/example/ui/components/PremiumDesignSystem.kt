package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.state.ThemeMode
import com.example.ui.theme.DarkGlassFrostedRim
import com.example.ui.theme.DarkNeumorphicHighlight
import com.example.ui.theme.DarkNeumorphicShadow
import com.example.ui.theme.HeroFrostedRim
import com.example.ui.theme.LightGlassBorderPrimary
import com.example.ui.theme.LightGlassBorderSlate
import com.example.ui.theme.LightGlassFrostedRim
import com.example.ui.theme.LightGlassHeroBorder
import com.example.ui.theme.LightGlassHeroInnerTile
import com.example.ui.theme.LightGlassHeroInnerTileSubtle
import com.example.ui.theme.LightGlassHeroPanel
import com.example.ui.theme.LightNeumorphicHighlight
import com.example.ui.theme.LightNeumorphicShadow
import com.example.ui.theme.LiquidGlassBorder
import com.example.ui.theme.LiquidGlassBorderSoft
import com.example.ui.theme.LiquidGlassFrostedRim
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LiquidHeroBorder
import com.example.ui.theme.LiquidHeroInnerTile
import com.example.ui.theme.LiquidHeroInnerTileSubtle
import com.example.ui.theme.LiquidHeroPanel
import com.example.ui.theme.LiquidMuted
import com.example.ui.theme.LiquidNeumorphicHighlight
import com.example.ui.theme.LiquidNeumorphicShadow
import com.example.ui.theme.LiquidOnPrimary
import com.example.ui.theme.LiquidOnSurface
import com.example.ui.theme.LiquidPrimary
import com.example.ui.theme.LiquidPrimaryContainer
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.LocalThemeMode
import com.example.ui.theme.MonoEmerald10
import com.example.ui.theme.MonoEmerald50
import com.example.ui.theme.MonoEmerald100
import com.example.ui.theme.MonoEmerald200
import com.example.ui.theme.MonoEmerald300
import com.example.ui.theme.MonoEmerald400
import com.example.ui.theme.MonoEmerald500
import com.example.ui.theme.MonoEmerald600
import com.example.ui.theme.MonoEmerald700
import com.example.ui.theme.MonoEmerald800
import com.example.ui.theme.MonoEmerald850
import com.example.ui.theme.MonoEmerald900
import com.example.ui.theme.MonoEmerald950
import kotlinx.coroutines.delay

/**
 * Resolves whether the current visual context uses a dark surface baseline.
 */
@Composable
fun isDarkAppearance(): Boolean = LocalThemeMode.current == ThemeMode.DARK

/**
 * Crisp border across Light and Dark themes.
 * Light: 1.dp rgba(15, 23, 42, 0.08) (0.12 when highlighted/hovered).
 */
@Composable
fun glassBorder(highlighted: Boolean = false): BorderStroke {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    return when {
        isLiquid && highlighted -> BorderStroke(1.dp, LiquidGlassBorder)
        isLiquid -> BorderStroke(1.dp, LiquidGlassBorderSoft)
        isDark && highlighted -> BorderStroke(1.dp, MonoEmerald400.copy(alpha = 0.65f))
        isDark -> BorderStroke(1.dp, MonoEmerald800)
        highlighted -> BorderStroke(1.dp, Color(0xFF0F172A).copy(alpha = 0.20f))
        else -> BorderStroke(1.dp, Color(0xFF0F172A).copy(alpha = 0.14f))
    }
}

/**
 * Frosted glass inner tile surface and border for Hero panels.
 */
@Composable
fun heroInnerTileColor(subtle: Boolean = false): Color {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    return when {
        isLiquid && subtle -> LiquidHeroInnerTileSubtle
        isLiquid -> LiquidHeroInnerTile
        isDark && subtle -> MonoEmerald900.copy(alpha = 0.85f)
        isDark -> MonoEmerald800.copy(alpha = 0.92f)
        subtle -> Color(0xFFF2F5FA).copy(alpha = 0.92f)
        else -> Color(0xFFEBF0F7).copy(alpha = 0.95f)
    }
}

@Composable
fun heroInnerBorder(subtle: Boolean = false): BorderStroke {
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val strokeColor = when {
        isLiquid && subtle -> LiquidGlassBorderSoft
        isLiquid -> LiquidHeroBorder
        isDark && subtle -> MonoEmerald600.copy(alpha = 0.45f)
        isDark -> MonoEmerald400.copy(alpha = 0.42f)
        subtle -> Color(0xFF0F172A).copy(alpha = 0.10f)
        else -> Color(0xFF0F172A).copy(alpha = 0.13f)
    }
    return BorderStroke(1.dp, strokeColor)
}

@Composable
fun heroPrimaryInk(): Color = if (isDarkAppearance()) MonoEmerald10 else MonoEmerald700

@Composable
fun heroSecondaryInk(): Color = if (isDarkAppearance()) MonoEmerald100 else MonoEmerald500

/**
 * Very light ambient shadow (0 8px 24px rgba(15, 23, 42, 0.05) in Light Mode).
 * When cornerRadius == 0.dp (full-bleed bottom bar), projects softly upward.
 */
fun Modifier.softNeumorphicShadow(
    cornerRadius: Dp = 18.dp,
    depth: Dp = 8.dp,
    isLiquid: Boolean = false,
    isDark: Boolean = false,
): Modifier = this.drawBehind {
    val d = depth.toPx().coerceAtLeast(1f)
    val ambientBlurPx = (d * 2.1f).coerceIn(10f, 24f * density)
    val contactBlurPx = (d * 0.75f).coerceIn(4f, 8f * density)
    val radiusPx = cornerRadius.toPx().coerceAtLeast(0f)
    val isBottomDock = radiusPx == 0f
    val ambientOffsetY = if (isBottomDock) -(d * 0.65f) else (d * 0.85f)
    val contactOffsetY = if (isBottomDock) -(d * 0.2f) else (d * 0.25f)

    val ambientColor = if (isDark) {
        Color(0xFF020617).copy(alpha = 0.40f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.09f)
    }
    val contactColor = if (isDark) {
        Color(0xFF020617).copy(alpha = 0.24f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.05f)
    }

    drawIntoCanvas { canvas ->
        val ambientPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = ambientColor.toArgb()
            maskFilter = android.graphics.BlurMaskFilter(
                ambientBlurPx,
                android.graphics.BlurMaskFilter.Blur.NORMAL,
            )
        }
        canvas.nativeCanvas.drawRoundRect(
            0f,
            ambientOffsetY,
            size.width,
            if (isBottomDock) size.height else size.height + ambientOffsetY,
            radiusPx,
            radiusPx,
            ambientPaint,
        )

        val contactPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = contactColor.toArgb()
            maskFilter = android.graphics.BlurMaskFilter(
                contactBlurPx,
                android.graphics.BlurMaskFilter.Blur.NORMAL,
            )
        }
        canvas.nativeCanvas.drawRoundRect(
            0f,
            contactOffsetY,
            size.width,
            if (isBottomDock) size.height else size.height + contactOffsetY,
            radiusPx,
            radiusPx,
            contactPaint,
        )
    }
}

/**
 * Sunken / inset shadow clipped strictly inside rounded corners.
 */
fun Modifier.insetNeumorphicShadow(
    cornerRadius: Dp = 18.dp,
    depth: Dp = 2.dp,
    isLiquid: Boolean = false,
    isDark: Boolean = false,
): Modifier = this.drawWithContent {
    drawContent()
    val r = cornerRadius.toPx()
    val d = depth.toPx().coerceAtLeast(0f)
    if (d <= 0.5f) return@drawWithContent

    val shadowColor = when {
        isLiquid -> LiquidNeumorphicShadow.copy(alpha = 0.06f)
        isDark -> DarkNeumorphicShadow.copy(alpha = 0.48f)
        else -> LightNeumorphicShadow.copy(alpha = 0.07f)
    }
    val highlightColor = when {
        isLiquid -> LiquidNeumorphicHighlight.copy(alpha = 0.95f)
        isDark -> DarkNeumorphicHighlight.copy(alpha = 0.16f)
        else -> LightNeumorphicHighlight.copy(alpha = 0.95f)
    }

    val clipShape = Path().apply {
        addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r, r)))
    }
    clipPath(clipShape) {
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(d * 0.45f, d * 0.45f),
            size = Size(size.width + d, size.height + d),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = d * 1.1f),
        )
        drawRoundRect(
            color = highlightColor,
            topLeft = Offset(-d * 1.15f, -d * 1.15f),
            size = Size(size.width + d, size.height + d),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = d * 1.2f),
        )
    }
}

fun Modifier.liquidGlassTileBackground(isDark: Boolean): Modifier =
    if (isDark) {
        this
    } else {
        this.background(
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF6F9FC).copy(alpha = 0.94f),
                    Color(0xFFEDF2F8).copy(alpha = 0.90f),
                ),
            ),
        )
    }

/**
 * Faint inner top highlight (inset 0 1px 0 rgba(255, 255, 255, 0.95)).
 */
fun Modifier.frostedTopRim(
    cornerInset: Dp = 14.dp,
    color: Color,
    strokeWidth: Dp = 1.dp,
): Modifier = this.drawWithContent {
    drawContent()
    val inset = cornerInset.toPx().coerceAtMost(size.width * 0.35f)
    val y = strokeWidth.toPx() * 1.2f
    if (size.width > inset * 2f) {
        drawLine(
            color = color,
            start = Offset(inset, y),
            end = Offset(size.width - inset, y),
            strokeWidth = strokeWidth.toPx(),
        )
    }
}

/**
 * Tactile 3D elastic spring press + subtle hover lift feedback with scale, translation,
 * and specular glass highlight shimmer.
 */
fun Modifier.pressSpringFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.968f,
    hoverScale: Float = 1.012f,
    enableTilt: Boolean = true,
    enableHoverLift: Boolean = true,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val targetScale = when {
        isPressed -> pressedScale
        isHovered && enableHoverLift -> hoverScale
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = 0.64f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "press_spring_scale",
    )
    val liftY by animateDpAsState(
        targetValue = when {
            isPressed -> 1.dp
            isHovered && enableHoverLift -> (-2.5).dp
            else -> 0.dp
        },
        animationSpec = spring(
            dampingRatio = 0.70f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "hover_lift_y",
    )
    val tiltX by animateFloatAsState(
        targetValue = when {
            isPressed && enableTilt -> 1.9f
            isHovered && enableTilt && enableHoverLift -> -0.6f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "press_tilt_x",
    )
    val shimmerAlpha by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.22f
            isHovered && enableHoverLift -> 0.09f
            else -> 0f
        },
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 240,
            easing = FastOutSlowInEasing,
        ),
        label = "press_highlight_shimmer",
    )
    this
        .hoverable(interactionSource = interactionSource)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = liftY.toPx()
            rotationX = tiltX
            cameraDistance = 14f * density
        }
        .drawWithContent {
            drawContent()
            if (shimmerAlpha > 0.005f) {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = shimmerAlpha),
                            Color.Transparent,
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                )
            }
        }
}

/**
 * Subtle staggered micro-entrance animation (<260ms spring) for dashboard bento cards.
 */
fun Modifier.subtleEntranceMotion(index: Int): Modifier = composed {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(6) * 35L))
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "entrance_alpha",
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "entrance_offset",
    )
    this.graphicsLayer {
        this.alpha = alpha
        this.translationY = offsetY.toPx()
    }
}

/**
 * Calm monochromatic breathing dot for live sync / active status indicators.
 */
@Composable
fun AnimatedSyncPulseDot(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    val transition = rememberInfiniteTransition(label = "sync_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.32f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 0.55f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
                alpha = pulseAlpha
            }
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * Unified monochromatic architectural screen header used across all sub-screens.
 */
@Composable
fun WorkshopScreenHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else {
                GlassIconContainer(
                    icon = icon,
                    contentDescription = title,
                    size = 46.dp,
                    iconSize = 22.dp,
                    inverted = false,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

/**
 * Signature 3D Glassmorphic + Soft Neumorphic monochromatic card container used across all screens.
 * Supports smooth spring hover elevation and tactile press compression.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    containerColor: Color? = null,
    highlighted: Boolean = false,
    elevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val baseDepth = if (isLiquid) 8.dp else elevation
    val animatedDepth by animateDpAsState(
        targetValue = when {
            isPressed -> (baseDepth * 0.5f).coerceAtLeast(3.dp)
            isHovered -> baseDepth + 2.dp
            else -> baseDepth
        },
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "glass_card_hover_depth",
    )

    val resolvedBg = containerColor ?: when {
        isLiquid -> MaterialTheme.colorScheme.surfaceContainer
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> Color(0xFFF6F8FC).copy(alpha = 0.92f) // Clearly visible frosted cool-white card on #FFFFFF
    }

    val topRimColor = when {
        isLiquid -> LiquidGlassFrostedRim.copy(alpha = 0.95f)
        isDark -> DarkGlassFrostedRim.copy(alpha = if (highlighted || isHovered) 0.62f else 0.28f)
        else -> Color.White.copy(alpha = 0.96f)
    }

    val cornerDp = 18.dp

    val interactiveMod = if (onClick != null) {
        Modifier
            .pressSpringFeedback(interactionSource)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
    } else {
        val hoverScale by animateFloatAsState(
            targetValue = if (isHovered) 1.008f else 1f,
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "glass_card_static_hover_scale",
        )
        val hoverLift by animateDpAsState(
            targetValue = if (isHovered) (-2).dp else 0.dp,
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "glass_card_static_hover_lift",
        )
        Modifier
            .hoverable(interactionSource = interactionSource)
            .graphicsLayer {
                scaleX = hoverScale
                scaleY = hoverScale
                translationY = hoverLift.toPx()
            }
    }

    Surface(
        modifier = modifier
            .softNeumorphicShadow(
                cornerRadius = cornerDp,
                depth = animatedDepth,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .then(interactiveMod)
            .frostedTopRim(
                cornerInset = 14.dp,
                color = topRimColor,
                strokeWidth = 1.dp,
            ),
        shape = shape,
        color = resolvedBg,
        border = glassBorder(highlighted = highlighted || isHovered),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

/**
 * Featured frosted glass panel used for primary Dashboard widgets & Viewfinder cards.
 */
@Composable
fun HeroGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val baseDepth = 8.dp
    val animatedDepth by animateDpAsState(
        targetValue = if (isHovered) baseDepth + 2.dp else baseDepth,
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "hero_panel_hover_depth",
    )
    val hoverScale by animateFloatAsState(
        targetValue = if (isHovered) 1.002f else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "hero_panel_hover_scale",
    )
    val hoverLift by animateDpAsState(
        targetValue = if (isHovered) (-1).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "hero_panel_hover_lift",
    )

    val heroBg = when {
        isLiquid -> LiquidHeroPanel
        isDark -> MonoEmerald850
        else -> Color(0xFFF6F8FC).copy(alpha = 0.94f)
    }
    val heroBorder = when {
        isLiquid -> BorderStroke(1.dp, LiquidHeroBorder)
        isDark -> BorderStroke(1.dp, MonoEmerald600.copy(alpha = if (isHovered) 0.78f else 0.55f))
        else -> BorderStroke(1.dp, Color(0xFF0F172A).copy(alpha = if (isHovered) 0.20f else 0.14f))
    }
    val topRim = when {
        isLiquid -> LiquidGlassFrostedRim.copy(alpha = 0.95f)
        isDark -> HeroFrostedRim.copy(alpha = if (isHovered) 0.52f else 0.36f)
        else -> Color.White.copy(alpha = 0.96f)
    }

    Surface(
        modifier = modifier
            .softNeumorphicShadow(
                cornerRadius = 18.dp,
                depth = animatedDepth,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .hoverable(interactionSource = interactionSource)
            .graphicsLayer {
                scaleX = hoverScale
                scaleY = hoverScale
                translationY = hoverLift.toPx()
            }
            .frostedTopRim(
                cornerInset = 14.dp,
                color = topRim,
                strokeWidth = 1.dp,
            ),
        shape = shape,
        color = heroBg,
        border = heroBorder,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

/**
 * Minimalist 3D sculpted monochromatic icon container with subtle rim & tonal backdrop.
 */
@Composable
fun GlassIconContainer(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    inverted: Boolean = false,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()

    val bg = when {
        inverted && isLiquid -> LiquidPrimary
        inverted && isDark -> MonoEmerald100
        inverted -> MonoEmerald700
        isLiquid -> LiquidPrimaryContainer
        isDark -> MonoEmerald800
        else -> LightGlassHeroInnerTile
    }
    val tint = when {
        inverted && isLiquid -> LiquidOnPrimary
        inverted && isDark -> MonoEmerald700
        inverted -> MonoEmerald50
        isLiquid -> LiquidPrimary
        isDark -> MonoEmerald100
        else -> MonoEmerald700
    }
    val borderStroke = when {
        inverted && isLiquid -> BorderStroke(1.dp, LiquidGlassFrostedRim.copy(alpha = 0.25f))
        inverted && isDark -> BorderStroke(1.dp, MonoEmerald200.copy(alpha = 0.45f))
        inverted -> BorderStroke(1.dp, MonoEmerald600)
        isLiquid -> BorderStroke(1.dp, LiquidHeroBorder)
        isDark -> BorderStroke(1.dp, MonoEmerald600.copy(alpha = 0.45f))
        else -> BorderStroke(1.dp, LightGlassBorderPrimary)
    }

    Surface(
        modifier = modifier
            .size(size)
            .then(
                if (!inverted) {
                    Modifier.insetNeumorphicShadow(
                        cornerRadius = 15.dp,
                        depth = 2.dp,
                        isLiquid = isLiquid,
                        isDark = isDark,
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(15.dp),
        color = bg,
        border = borderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Frosted monochromatic search bar used consistently across Notes, Drive, Media, and Country Picker.
 */
@Composable
fun PremiumSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val container = when {
        isLiquid -> LiquidPrimaryContainer
        isDark -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .fillMaxWidth()
            .insetNeumorphicShadow(
                cornerRadius = 18.dp,
                depth = 2.8.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .testTag(testTag),
    )
}

/**
 * Architectural section title with crisp vertical monochromatic accent pill and optional count badge.
 */
@Composable
fun PremiumSectionHeader(
    title: String,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val headerShape = RoundedCornerShape(12.dp)
    Surface(
        color = if (isDark) heroInnerTileColor(subtle = true) else Color.Transparent,
        shape = headerShape,
        border = heroInnerBorder(subtle = false),
        modifier = modifier
            .fillMaxWidth()
            .softNeumorphicShadow(
                cornerRadius = 12.dp,
                depth = 3.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .clip(headerShape)
            .liquidGlassTileBackground(isDark = isDark)
            .frostedTopRim(
                cornerInset = 10.dp,
                color = if (isDark) MonoEmerald50.copy(alpha = 0.22f) else LightGlassFrostedRim.copy(alpha = 0.96f),
                strokeWidth = 1.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = glassBorder(),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/**
 * Monochromatic rounded glass button with spring press feedback and subtle 3D rim lift.
 */
@Composable
fun PremiumActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (primary) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "action_btn_bg",
    )
    val fg = if (primary) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val rimColor = when {
        primary && isLiquid -> LiquidGlassFrostedRim.copy(alpha = 0.25f)
        primary && isDark -> MonoEmerald300.copy(alpha = 0.45f)
        primary -> MonoEmerald400.copy(alpha = 0.35f)
        isLiquid -> LiquidGlassFrostedRim.copy(alpha = 0.90f)
        isDark -> DarkGlassFrostedRim.copy(alpha = 0.28f)
        else -> LightGlassFrostedRim.copy(alpha = 0.90f)
    }

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .height(48.dp)
            .softNeumorphicShadow(
                cornerRadius = 999.dp,
                depth = if (primary) 4.dp else 3.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .pressSpringFeedback(interactionSource)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .frostedTopRim(cornerInset = 18.dp, color = rimColor, strokeWidth = 1.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = bg,
        contentColor = fg,
        border = if (primary) null else glassBorder(highlighted = true),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
