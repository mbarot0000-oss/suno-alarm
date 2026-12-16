package com.nbproject.sunoalarm

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm as AlarmOut
import androidx.compose.material.icons.outlined.Mic as MicOut
import androidx.compose.material.icons.outlined.Settings as SettingsOut
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

@Immutable
data class SunoColors(
    val isLight: Boolean,
    val bg: Color,
    val bgElevated: Color,
    val surface: Color,
    val surfaceTop: Color,
    val surfaceBot: Color,
    val well: Color,
    val divider: Color,
    val stroke: Color,
    val topHighlight: Color,
    val shadowColor: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val clock: Color,
    val accent: Color,
    val accentTop: Color,
    val accentBot: Color,
    val accentSoft: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val navBg: Color,
    val navPill: Color
)

val DarkSunoColors = SunoColors(
    isLight = false,
    bg = Color(0xFF000000),
    bgElevated = Color(0xFF0A0A0C),
    surface = Color(0xFF161618),
    surfaceTop = Color(0xFF161618),
    surfaceBot = Color(0xFF161618),
    well = Color(0xFF242428),
    divider = Color(0xFF2A2A2E),
    stroke = Color.Transparent,
    topHighlight = Color.Transparent,
    shadowColor = Color.Transparent,
    text = Color(0xFFFFFFFF),
    textSub = Color(0xFF98989F),
    textMuted = Color(0xFF636366),
    clock = Color(0xFFFFFFFF),
    accent = Color(0xFF2F80FF),
    accentTop = Color(0xFF2F80FF),
    accentBot = Color(0xFF2F80FF),
    accentSoft = Color(0x262F80FF),
    ok = Color(0xFF30D158),
    okSoft = Color(0x1F30D158),
    warn = Color(0xFFFF9F0A),
    warnSoft = Color(0x22FF9F0A),
    danger = Color(0xFFFF453A),
    dangerSoft = Color(0x22FF453A),
    navBg = Color(0xFF0A0A0C),
    navPill = Color(0x202F80FF)
)

val CeramicSunoColors = SunoColors(
    isLight = true,
    bg = Color(0xFFF4F3EF),
    bgElevated = Color(0xFFFAF9F6),
    surface = Color(0xFFFFFFFF),
    surfaceTop = Color(0xFFFFFFFF),
    surfaceBot = Color(0xFFFFFFFF),
    well = Color(0xFFEBEAE5),
    divider = Color(0xFFE5E4DF),
    stroke = Color.Transparent,
    topHighlight = Color.Transparent,
    shadowColor = Color(0x0E000000),
    text = Color(0xFF111113),
    textSub = Color(0xFF63636A),
    textMuted = Color(0xFF8E8E95),
    clock = Color(0xFF111113),
    accent = Color(0xFF1A6BFF),
    accentTop = Color(0xFF1A6BFF),
    accentBot = Color(0xFF1A6BFF),
    accentSoft = Color(0x1A1A6BFF),
    ok = Color(0xFF1D9E42),
    okSoft = Color(0x181D9E42),
    warn = Color(0xFFD97706),
    warnSoft = Color(0x1AD97706),
    danger = Color(0xFFE0312B),
    dangerSoft = Color(0x1AE0312B),
    navBg = Color(0xFFFFFFFF),
    navPill = Color(0x161A6BFF)
)

val LocalSunoColors = staticCompositionLocalOf { DarkSunoColors }

object Suno {
    val colors: SunoColors
        @Composable get() = LocalSunoColors.current
}

@Composable
fun SunoTheme(
    isCeramic: Boolean,
    content: @Composable () -> Unit
) {
    val colors = if (isCeramic) CeramicSunoColors else DarkSunoColors
    val m3 = if (isCeramic) {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.well,
            onSurfaceVariant = colors.textSub,
            outline = colors.divider,
            error = colors.danger
        )
    } else {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.well,
            onSurfaceVariant = colors.textSub,
            outline = colors.divider,
            error = colors.danger
        )
    }
    CompositionLocalProvider(LocalSunoColors provides colors) {
        MaterialTheme(colorScheme = m3, content = content)
    }
}

/* Clean Borderless Flagship Surfaces */

@Composable
fun Modifier.tactileCard(
    shape: Shape = RoundedCornerShape(20.dp),
    elevation: Dp = 0.dp
): Modifier {
    val c = Suno.colors
    val lift = if (c.isLight && elevation > 0.dp) elevation.coerceAtMost(2.dp) else 0.dp
    return this
        .then(
            if (lift > 0.dp) Modifier.shadow(lift, shape, clip = false, ambientColor = c.shadowColor, spotColor = c.shadowColor)
            else Modifier
        )
        .background(c.surface, shape)
        .clip(shape)
}

@Composable
fun Modifier.tactileAccent(
    shape: Shape = CircleShape,
    elevation: Dp = 0.dp,
    danger: Boolean = false
): Modifier {
    val c = Suno.colors
    val fill = if (danger) c.danger else c.accent
    val lift = elevation.coerceAtMost(6.dp)
    return this
        .then(
            if (lift > 0.dp) Modifier.shadow(lift, shape, clip = false, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
            else Modifier
        )
        .background(fill, shape)
        .clip(shape)
}

@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    target: Float = 0.965f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) target else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 580f),
        label = "press"
    )
    return this.scale(s)
}

/* Headers & Grouped Lists */

@Composable
fun SunoTopHeader(
    title: String,
    isScrolled: Boolean = false,
    compact: Boolean = false,
    titleAlpha: Float = 1f,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val c = Suno.colors
    val bg by animateColorAsState(
        targetValue = if (isScrolled) c.bgElevated else c.bg,
        animationSpec = tween(180),
        label = "hdrBg"
    )
    val divAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(180),
        label = "hdrDiv"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 54.dp else 64.dp)
                .padding(
                    start = 20.dp,
                    end = 14.dp,
                    top = if (compact) 6.dp else 20.dp,
                    bottom = if (compact) 6.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = c.text,
                fontSize = if (compact) 19.sp else 28.sp,
                fontWeight = if (compact) FontWeight.SemiBold else FontWeight.Bold,
                letterSpacing = if (compact) (-0.2).sp else (-0.6).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .alpha(titleAlpha.coerceIn(0f, 1f))
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = actions
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = c.divider.copy(alpha = divAlpha)
        )
    }
}

@Composable
fun SunoLargeTitle(
    text: String,
    scrollOffset: Int,
    modifier: Modifier = Modifier
) {
    val alpha = (1f - (scrollOffset / 90f)).coerceIn(0f, 1f)
    Text(
        text = text,
        color = Suno.colors.text,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 6.dp, bottom = 14.dp)
            .alpha(alpha)
    )
}

@Composable
fun SunoSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = Suno.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 6.dp, top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text,
            color = c.textSub,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.sp
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = c.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun SunoGroup(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tactileCard(shape = RoundedCornerShape(cornerRadius), elevation = elevation),
        content = content
    )
}

@Composable
fun SunoDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent, end = 16.dp),
        thickness = 0.5.dp,
        color = Suno.colors.divider
    )
}

@Composable
fun SunoRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color? = null,
    leadingBg: Color? = Color.Transparent,
    trailingText: String? = null,
    showChevron: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val c = Suno.colors
    val rowMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = c.text.copy(alpha = 0.12f)),
                onClick = onClick
            )
    } else {
        modifier.fillMaxWidth()
    }
    Row(
        modifier = rowMod
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            val hasBg = leadingBg != null && leadingBg != Color.Transparent
            if (hasBg) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(leadingBg!!),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = leadingTint ?: c.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint ?: c.textSub,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                color = c.text,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = c.textSub,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }
        }
        if (trailingText != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = trailingText,
                color = c.textSub,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 155.dp),
                textAlign = TextAlign.End
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(10.dp))
            trailingContent()
        } else if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/* Native Controls */

@Composable
fun SunoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val offTrack = if (c.isLight) Color(0xFFD5D5DA) else Color(0xFF39393D)
    val track by animateColorAsState(
        targetValue = if (checked) c.accent else offTrack,
        animationSpec = tween(180),
        label = "swTrack"
    )
    val thumbX by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 520f),
        label = "swX"
    )
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                PermUtils.haptic(ctx, "tick")
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbX)
                .size(24.dp)
                .shadow(2.dp, CircleShape, clip = false, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                .clip(CircleShape)
                .background(Color.White)
                .then(if (c.isLight) Modifier.border(0.4.dp, Color(0x1A000000), CircleShape) else Modifier)
        )
    }
}

@Composable
fun SunoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 50.dp
) {
    val c = Suno.colors
    val interaction = remember { MutableInteractionSource() }
    val fill = if (danger) c.danger else c.accent
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.42f)
            .pressScale(interaction)
            .clip(CircleShape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SunoSoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tinted: Boolean = false,
    danger: Boolean = false,
    compact: Boolean = false
) {
    val c = Suno.colors
    val interaction = remember { MutableInteractionSource() }
    val bg = when {
        danger -> c.dangerSoft
        tinted -> c.accentSoft
        else -> c.well
    }
    val fg = when {
        danger -> c.danger
        tinted -> c.accent
        else -> c.text
    }
    Box(
        modifier = modifier
            .height(if (compact) 32.dp else 48.dp)
            .pressScale(interaction)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = fg.copy(alpha = 0.16f)),
                onClick = onClick
            )
            .padding(horizontal = if (compact) 14.dp else 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 15.dp else 18.dp))
            }
            Text(
                text = text,
                color = fg,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SunoIconCircle(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    active: Boolean = false,
    accent: Boolean = false,
    shape: Shape = CircleShape
) {
    val c = Suno.colors
    val interaction = remember { MutableInteractionSource() }
    val bg = when {
        accent -> c.accent
        active -> c.accentSoft
        else -> c.well
    }
    val tint = when {
        accent -> Color.White
        active -> c.accent
        else -> c.text
    }
    val lift = if (accent) 6.dp else if (c.isLight && size >= 46.dp) 3.dp else 0.dp
    Box(
        modifier = modifier
            .size(size)
            .pressScale(interaction, 0.93f)
            .then(
                if (lift > 0.dp) Modifier.shadow(lift, shape, clip = false, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                else Modifier
            )
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = tint.copy(alpha = 0.18f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun SunoBadge(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Suno.colors.textSub,
    bg: Color = Color.Transparent
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = if (bg == Color.Transparent) 4.dp else 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun <T> SunoSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val trackBg = if (c.isLight) Color(0xFFE7E6E1) else Color(0xFF1C1C1E)
    val thumbBg = if (c.isLight) Color.White else Color(0xFF343438)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(trackBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { (value, label) ->
            val isSel = value == selected
            val shape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .then(
                        if (isSel) {
                            Modifier
                                .then(if (c.isLight) Modifier.shadow(2.dp, shape, clip = false, ambientColor = Color(0x18000000), spotColor = Color(0x18000000)) else Modifier)
                                .background(thumbBg, shape)
                        } else Modifier
                    )
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!isSel) {
                            PermUtils.haptic(ctx, "tick")
                            onSelect(value)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSel) c.text else c.textSub,
                    fontSize = 13.5.sp,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/* Custom Sleek Thin Slider (no vertical M3 bar) */

@Composable
fun SunoSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val thumbSize = 20.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    var boxWidthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }

    val curRange by rememberUpdatedState(valueRange)
    val curSteps by rememberUpdatedState(steps)
    val curValue by rememberUpdatedState(value)
    val curOnChange by rememberUpdatedState(onValueChange)

    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
        label = "slScale"
    )

    fun emitFromX(x: Float) {
        val track = (boxWidthPx - thumbPx).coerceAtLeast(1f)
        var f = ((x - thumbPx / 2f) / track).coerceIn(0f, 1f)
        if (curSteps > 0) {
            val segs = curSteps + 1
            f = (f * segs).roundToInt() / segs.toFloat()
        }
        val next = curRange.start + f * (curRange.endInclusive - curRange.start)
        if (abs(next - curValue) > 0.0005f) {
            if (curSteps > 0) PermUtils.haptic(ctx, "tick")
            curOnChange(next)
        }
    }

    val trackPx = (boxWidthPx - thumbPx).coerceAtLeast(0f)
    val thumbOffsetPx = (trackPx * frac).roundToInt()
    val inactiveTrack = if (c.isLight) Color(0xFFDCDCE1) else Color(0xFF333338)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Normal)
            Text(
                text = valueText,
                color = c.textSub,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .onSizeChanged { boxWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset -> emitFromX(offset.x) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { start -> dragging = true; emitFromX(start.x) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            emitFromX(change.position.x)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = thumbSize / 2)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(inactiveTrack)
            )
            Box(
                modifier = Modifier
                    .padding(start = thumbSize / 2)
                    .width(with(density) { (trackPx * frac).toDp() })
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(c.accent)
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(thumbSize)
                    .scale(thumbScale)
                    .shadow(3.dp, CircleShape, clip = false, ambientColor = Color(0x38000000), spotColor = Color(0x38000000))
                    .clip(CircleShape)
                    .background(Color.White)
                    .then(if (c.isLight) Modifier.border(0.5.dp, Color(0x22000000), CircleShape) else Modifier)
            )
        }
    }
}

@Composable
fun SunoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxChars: Int = 200,
    containerColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = Suno.colors
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bg = containerColor ?: c.well
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(
                if (focused) Modifier.border(1.2.dp, c.accent, shape) else Modifier
            )
            .padding(
                start = 15.dp,
                end = if (trailing != null) 8.dp else 15.dp,
                top = 13.dp,
                bottom = 13.dp
            ),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f).padding(top = if (singleLine) 0.dp else 2.dp)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = c.textMuted,
                    fontSize = 15.sp,
                    maxLines = if (singleLine) 1 else minLines
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= maxChars) onValueChange(it) },
                singleLine = singleLine,
                minLines = minLines,
                maxLines = if (singleLine) 1 else 6,
                textStyle = TextStyle(
                    color = c.text,
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/* Flush Flagship Bottom Navigation */

@Composable
fun SunoBottomBar(
    activeTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val items = listOf(
                Triple("Alarms", Icons.Rounded.Alarm, Icons.Outlined.AlarmOut),
        Triple("Voice", Icons.Rounded.Mic, Icons.Outlined.MicOut),
        Triple("Settings", Icons.Rounded.Settings, Icons.Outlined.SettingsOut)

    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.navBg)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = c.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, (label, filled, outlined) ->
                val selected = activeTab == idx
                val fg by animateColorAsState(
                    targetValue = if (selected) c.accent else c.textMuted,
                    animationSpec = tween(160),
                    label = "navFg"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!selected) {
                                PermUtils.haptic(ctx, "tick")
                                onSelect(idx)
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) filled else outlined,
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(23.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        color = fg,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/* Smooth Native Wheel Time Picker */

@Composable
fun TimeWheelPicker(
    hour24: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    fadeColor: Color = Suno.colors.bg
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val hours = remember { (1..12).map { it.toString().padStart(2, '0') } }
    val minutes = remember { (0..59).map { it.toString().padStart(2, '0') } }

    val isPm = hour24 >= 12
    val h12Idx = ((if (hour24 % 12 == 0) 12 else hour24 % 12) - 1).coerceIn(0, 11)
    val minIdx = minute.coerceIn(0, 59)

    val curIsPm by rememberUpdatedState(isPm)
    val curH12Idx by rememberUpdatedState(h12Idx)
    val curMinIdx by rememberUpdatedState(minIdx)
    val curOnChange by rememberUpdatedState(onChange)

    fun toH24(idx: Int, pm: Boolean): Int {
        val h12 = idx + 1
        return if (pm) (if (h12 == 12) 12 else h12 + 12) else (if (h12 == 12) 0 else h12)
    }

    val itemHeight = 50.dp
    val wheelHeight = itemHeight * 5

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(wheelHeight),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(itemHeight + 2.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (c.isLight) Color(0xFFE9E8E3) else Color(0xFF161618))
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            WheelColumn(
                items = hours,
                selectedIndex = h12Idx,
                itemHeight = itemHeight,
                fadeColor = fadeColor,
                modifier = Modifier.width(86.dp),
                onSelected = { newIdx -> curOnChange(toH24(newIdx, curIsPm), curMinIdx) }
            )
            Text(
                text = ":",
                color = c.textMuted,
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            WheelColumn(
                items = minutes,
                selectedIndex = minIdx,
                itemHeight = itemHeight,
                fadeColor = fadeColor,
                modifier = Modifier.width(86.dp),
                onSelected = { newMin -> curOnChange(toH24(curH12Idx, curIsPm), newMin) }
            )
            Spacer(Modifier.width(18.dp))
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (c.isLight) Color(0xFFE5E4DF) else Color(0xFF1C1C1E))
                    .padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(false to "AM", true to "PM").forEach { (pm, label) ->
                    val sel = isPm == pm
                    val shape = RoundedCornerShape(9.dp)
                    Box(
                        modifier = Modifier
                            .size(width = 54.dp, height = 40.dp)
                            .clip(shape)
                            .background(if (sel) c.accent else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!sel) {
                                    PermUtils.haptic(ctx, "tick")
                                    curOnChange(toH24(curH12Idx, pm), curMinIdx)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (sel) Color.White else c.textSub,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    itemHeight: Dp,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    onSelected: (Int) -> Unit
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val count = items.size.coerceAtLeast(1)
    val total = count * 400
    val midBase = count * 200
    val initial = midBase + ((selectedIndex % count) + count) % count

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val currentOnSelected by rememberUpdatedState(onSelected)

    var lastEmitted by remember { mutableIntStateOf(((selectedIndex % count) + count) % count) }
    var initialized by remember { mutableStateOf(false) }
    var programmatic by remember { mutableStateOf(false) }

    val centerIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val vpCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - vpCenter) }?.index
                ?: listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(centerIndex) {
        val mod = ((centerIndex % count) + count) % count
        if (!initialized) {
            initialized = true
            lastEmitted = mod
            return@LaunchedEffect
        }
        if (!programmatic && mod != lastEmitted) {
            lastEmitted = mod
            PermUtils.haptic(ctx, "tick")
            currentOnSelected(mod)
        }
    }

    LaunchedEffect(selectedIndex) {
        val targetMod = ((selectedIndex % count) + count) % count
        if (targetMod == lastEmitted) return@LaunchedEffect
        val cur = centerIndex
        val curMod = ((cur % count) + count) % count
        var delta = targetMod - curMod
        if (delta > count / 2) delta -= count
        if (delta < -count / 2) delta += count
        val target = (cur + delta).coerceIn(count * 20, total - count * 20)
        programmatic = true
        try {
            listState.animateScrollToItem(target)
        } finally {
            lastEmitted = targetMod
            programmatic = false
        }
    }

    Box(modifier = modifier.height(itemHeight * 5)) {
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight * 2),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(count = total, key = { it }) { index ->
                val mod = ((index % count) + count) % count
                val dist = abs(index - centerIndex)
                val targetScale = when (dist) { 0 -> 1f; 1 -> 0.72f; else -> 0.54f }
                val targetAlpha = when (dist) { 0 -> 1f; 1 -> 0.34f; else -> 0.12f }
                val itemScale by animateFloatAsState(targetScale, tween(90), label = "wS")
                val itemAlpha by animateFloatAsState(targetAlpha, tween(90), label = "wA")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable(remember { MutableInteractionSource() }, indication = null) {
                            if (index != centerIndex) scope.launch { listState.animateScrollToItem(index) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[mod],
                        color = c.clock,
                        fontSize = 38.sp,
                        fontWeight = if (dist == 0) FontWeight.Normal else FontWeight.Light,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.scale(itemScale).alpha(itemAlpha)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.45f)
                .background(Brush.verticalGradient(listOf(fadeColor, fadeColor.copy(alpha = 0f))))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.45f)
                .background(Brush.verticalGradient(listOf(fadeColor.copy(alpha = 0f), fadeColor)))
        )
    }
}

/* Native Bottom Sheet, Dialog & Toast */

data class SheetOption<T>(
    val value: T,
    val title: String,
    val subtitle: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SunoOptionSheet(
    title: String,
    options: List<SheetOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (c.isLight) Color.White else Color(0xFF1C1C1E),
        contentColor = c.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.textMuted.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = title,
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            Spacer(Modifier.height(4.dp))
            options.forEachIndexed { idx, opt ->
                val isSel = opt.value == selected
                SunoRow(
                    title = opt.title,
                    subtitle = opt.subtitle,
                    trailingContent = {
                        if (isSel) {
                            Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                    },
                    onClick = {
                        PermUtils.haptic(ctx, "tick")
                        onSelect(opt.value)
                        onDismiss()
                    }
                )
                if (idx < options.lastIndex) SunoDivider()
            }
        }
    }
}

@Composable
fun SunoConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    danger: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = Suno.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(if (c.isLight) Color.White else Color(0xFF1C1C1E))
                .padding(22.dp)
        ) {
            Text(text = title, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(text = message, color = c.textSub, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(22.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SunoSoftButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                SunoPrimaryButton(
                    text = confirmLabel,
                    danger = danger,
                    height = 48.dp,
                    onClick = { onDismiss(); onConfirm() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SunoToast(
    message: String?,
    modifier: Modifier = Modifier
) {
    var lastText by remember { mutableStateOf("") }
    if (message != null) lastText = message

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .shadow(8.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color(0xFF2C2C2E))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = lastText,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/* Native Full-Screen Lock-Screen Ringing Activity */

class AlarmActivity : ComponentActivity(), SensorEventListener {
    private val payloadState = mutableStateOf(RingPayload())
    private val isCeramicState = mutableStateOf(false)
    private val shakeCountState = mutableIntStateOf(0)

    private var volKeyAction = "snooze"
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeMs = 0L
    private var handled = false

    companion object {
        private const val SHAKE_TARGET = 6
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlarmActivityRef.attach(this)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        applyIntent(intent)
        setContent {
            SunoTheme(isCeramic = isCeramicState.value) {
                RingingScreen(
                    payload = payloadState.value,
                    shakeCount = shakeCountState.intValue,
                    shakeTarget = SHAKE_TARGET,
                    onDismiss = ::dismissAlarm,
                    onSnooze = ::snoozeAlarm
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
        updateShakeRegistration()
    }

    private fun applyIntent(intent: Intent?) {
        handled = false
        shakeCountState.intValue = 0
        payloadState.value = RingPayload.fromBundle(intent?.extras)
        val settings = PrefsStore.loadSettings(this)
        val ceramic = settings.theme == "ceramic"
        isCeramicState.value = ceramic
        volKeyAction = settings.volumeKeyAction
        val style = if (ceramic) SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        else SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun updateShakeRegistration() {
        sensorManager?.unregisterListener(this)
        if (payloadState.value.dismissMode != "shake") return
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager = sm
        accelerometer = acc
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_UI)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val ev = event ?: return
        if (handled || payloadState.value.dismissMode != "shake") return
        val g = sqrt(ev.values[0] * ev.values[0] + ev.values[1] * ev.values[1] + ev.values[2] * ev.values[2]) / SensorManager.GRAVITY_EARTH
        val now = System.currentTimeMillis()
        if (g > 2.05f && now - lastShakeMs > 340L) {
            lastShakeMs = now
            val next = shakeCountState.intValue + 1
            shakeCountState.intValue = next
            PermUtils.haptic(this, "medium")
            if (next >= SHAKE_TARGET) dismissAlarm()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val mode = payloadState.value.dismissMode
            when (volKeyAction) {
                "snooze" -> snoozeAlarm()
                "stop" -> if (mode != "math" && mode != "shake") dismissAlarm()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun dismissAlarm() {
        if (handled) return
        handled = true
        PermUtils.haptic(this, "medium")
        runCatching { startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP)) }
        runCatching { finishAndRemoveTask() }
    }

    private fun snoozeAlarm() {
        if (handled) return
        handled = true
        val p = payloadState.value
        PermUtils.haptic(this, "light")
        runCatching {
            startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_SNOOZE).putExtras(p.toBundle()))
        }
                if (p.isTest) Toast.makeText(this, "Snooze preview (${p.snoozeMin} min)", Toast.LENGTH_SHORT).show()

        runCatching { finishAndRemoveTask() }
    }

    override fun onResume() { super.onResume(); updateShakeRegistration() }
    override fun onPause() { sensorManager?.unregisterListener(this); super.onPause() }
    override fun onDestroy() { sensorManager?.unregisterListener(this); AlarmActivityRef.detach(this); super.onDestroy() }
}

@Composable
private fun RingingScreen(
    payload: RingPayload,
    shakeCount: Int,
    shakeTarget: Int,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val c = Suno.colors
    val pulse by rememberInfiniteTransition(label = "ringPulse").animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseVal"
    )
    val (hh, mm, ap) = TimeUtils.fmt12(payload.hour24, payload.minute)
    val dateStr = remember { SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date()) }
    val tag = when {
        payload.isTest -> "Preview"
        payload.alarmMode == "silent" -> "Silent alarm"
        payload.alarmMode == "vibrate" -> "Vibrate only"
        payload.usingVoiceClip -> "My voice"
        else -> "Alarm"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
                .size(260.dp)
                .scale(pulse)
                .background(
                    Brush.radialGradient(listOf(c.accent.copy(alpha = if (c.isLight) 0.14f else 0.18f), Color.Transparent)),
                    CircleShape
                )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = tag, color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "$hh:$mm",
                        color = c.clock,
                        fontSize = 84.sp,
                        lineHeight = 84.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-3).sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = ap,
                        color = c.textSub,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(text = dateStr, color = c.textSub, fontSize = 15.sp)
                Spacer(Modifier.height(30.dp))
                Text(
                    text = payload.title.ifBlank { "SunoAlarm" },
                    color = c.text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                val msg = payload.message.trim()
                if (msg.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactileCard(shape = RoundedCornerShape(20.dp))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = msg, color = c.textSub, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            when (payload.dismissMode) {
                "math" -> MathDismissCard(payload.reqCode + payload.minute, onDismiss)
                "shake" -> ShakeDismissCard(shakeCount, shakeTarget)
                "tap" -> SunoPrimaryButton("Stop", onClick = onDismiss, height = 58.dp, modifier = Modifier.fillMaxWidth())
                else -> SlideToStopBar(onDismiss)
            }
            Spacer(Modifier.height(12.dp))
            SunoSoftButton("Snooze ${payload.snoozeMin} min", onClick = onSnooze, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SlideToStopBar(onDismiss: () -> Unit) {
    val c = Suno.colors
    val density = LocalDensity.current
    val thumbSize = 56.dp
    val pad = 4.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    val padPx = with(density) { pad.toPx() }
    val currentDismiss by rememberUpdatedState(onDismiss)

    var maxOffsetPx by remember { mutableFloatStateOf(1f) }
    var rawOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var triggered by remember { mutableStateOf(false) }

    val animOffset by animateFloatAsState(
        targetValue = rawOffset,
        animationSpec = if (dragging) snap() else spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "slideX"
    )
    val progress = (animOffset / maxOffsetPx).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .background(c.surface)
            .onSizeChanged { maxOffsetPx = (it.width - thumbPx - padPx * 2f).coerceAtLeast(1f) }
            .padding(pad)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(thumbSize + with(density) { animOffset.toDp() })
                .clip(CircleShape)
                .background(c.accent.copy(alpha = 0.14f + 0.30f * progress))
        )
        Text(
            text = "Slide to stop",
            color = c.textSub,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.Center).alpha((1f - progress * 1.5f).coerceIn(0f, 0.8f))
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(animOffset.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(c.accent)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (!triggered && rawOffset >= maxOffsetPx * 0.76f) {
                                triggered = true
                                rawOffset = maxOffsetPx
                                currentDismiss()
                            } else if (!triggered) rawOffset = 0f
                        },
                        onDragCancel = { dragging = false; if (!triggered) rawOffset = 0f },
                        onHorizontalDrag = { _, drag ->
                            if (!triggered) rawOffset = (rawOffset + drag).coerceIn(0f, maxOffsetPx)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.DoubleArrow, "Stop", tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun MathDismissCard(seed: Int, onSolved: () -> Unit) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val puzzle = remember(seed) {
        val rng = Random(System.currentTimeMillis() xor seed.toLong())
        val a = rng.nextInt(7, 26)
        val b = rng.nextInt(5, 21)
        val ans = a + b
        val set = linkedSetOf(ans)
        while (set.size < 4) {
            val cand = ans + rng.nextInt(-7, 8)
            if (cand > 1) set.add(cand)
        }
        Triple("$a + $b = ?", ans, set.shuffled(rng))
    }
    var wrong by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().tactileCard(RoundedCornerShape(22.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (wrong) "Try again · ${puzzle.first}" else "Solve to stop · ${puzzle.first}",
            color = if (wrong) c.danger else c.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..1) {
                    val v = puzzle.third[row * 2 + col]
                    SunoSoftButton(
                        text = v.toString(),
                        tinted = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (v == puzzle.second) onSolved()
                            else { wrong = true; PermUtils.haptic(ctx, "heavy") }
                        }
                    )
                }
            }
            if (row == 0) Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ShakeDismissCard(count: Int, target: Int) {
    val c = Suno.colors
    val frac by animateFloatAsState(
        targetValue = (count.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "shakeProg"
    )
    Column(
        modifier = Modifier.fillMaxWidth().tactileCard(RoundedCornerShape(22.dp)).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Shake phone to stop ($count / $target)", color = c.text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.well)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(CircleShape).background(c.accent))
        }
    }
}
