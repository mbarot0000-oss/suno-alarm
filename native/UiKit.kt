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
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
    bg = Color(0xFF0C0E12),
    bgElevated = Color(0xFF13161D),
    surface = Color(0xFF171B23),
    surfaceTop = Color(0xFF1E232D),
    surfaceBot = Color(0xFF141820),
    well = Color(0xFF0E1117),
    divider = Color(0xFF232936),
    stroke = Color(0x14FFFFFF),
    topHighlight = Color(0x1CFFFFFF),
    shadowColor = Color(0xAA000000),
    text = Color(0xFFF3F5F9),
    textSub = Color(0xFF94A0B4),
    textMuted = Color(0xFF667185),
    clock = Color(0xFFFFC163),
    accent = Color(0xFFFF6B2B),
    accentTop = Color(0xFFFF7F47),
    accentBot = Color(0xFFE65418),
    accentSoft = Color(0x22FF6B2B),
    ok = Color(0xFF22C55E),
    okSoft = Color(0x1F22C55E),
    warn = Color(0xFFF59E0B),
    warnSoft = Color(0x20F59E0B),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0x22EF4444),
    navBg = Color(0xF211141B),
    navPill = Color(0x26FF6B2B)
)

val CeramicSunoColors = SunoColors(
    isLight = true,
    bg = Color(0xFFF3F0EA),
    bgElevated = Color(0xFFEBE6DD),
    surface = Color(0xFFFFFFFF),
    surfaceTop = Color(0xFFFFFFFF),
    surfaceBot = Color(0xFFF7F4EE),
    well = Color(0xFFE7E2D8),
    divider = Color(0xFFE2DCD1),
    stroke = Color(0x14000000),
    topHighlight = Color(0xFFFFFFFF),
    shadowColor = Color(0x263B3124),
    text = Color(0xFF151820),
    textSub = Color(0xFF5C6371),
    textMuted = Color(0xFF848B99),
    clock = Color(0xFF14171F),
    accent = Color(0xFFE5530E),
    accentTop = Color(0xFFF36826),
    accentBot = Color(0xFFD04606),
    accentSoft = Color(0x1AE5530E),
    ok = Color(0xFF16A34A),
    okSoft = Color(0x1A16A34A),
    warn = Color(0xFFD97706),
    warnSoft = Color(0x1CD97706),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0x1ADC2626),
    navBg = Color(0xF5FAF8F4),
    navPill = Color(0x1EE5530E)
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

/* Soft Tactile 3D Modifiers (diffused elevation + crisp specular top rim) */

@Composable
fun Modifier.tactileCard(
    shape: Shape = RoundedCornerShape(22.dp),
    elevation: Dp = 6.dp
): Modifier {
    val c = Suno.colors
    return this
        .shadow(
            elevation = if (c.isLight) elevation else elevation * 1.15f,
            shape = shape,
            clip = false,
            ambientColor = c.shadowColor,
            spotColor = c.shadowColor
        )
        .background(
            brush = Brush.verticalGradient(listOf(c.surfaceTop, c.surfaceBot)),
            shape = shape
        )
        .border(
            width = 0.8.dp,
            brush = Brush.verticalGradient(listOf(c.topHighlight, c.stroke, c.stroke.copy(alpha = 0.04f))),
            shape = shape
        )
        .clip(shape)
}

@Composable
fun Modifier.tactileAccent(
    shape: Shape = RoundedCornerShape(16.dp),
    elevation: Dp = 10.dp,
    danger: Boolean = false
): Modifier {
    val c = Suno.colors
    val top = if (danger) Color(0xFFF45858) else c.accentTop
    val bot = if (danger) Color(0xFFCF2727) else c.accentBot
    val glow = (if (danger) c.danger else c.accent).copy(alpha = if (c.isLight) 0.34f else 0.42f)
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = glow,
            spotColor = glow
        )
        .background(
            brush = Brush.verticalGradient(listOf(top, bot)),
            shape = shape
        )
        .border(
            width = 0.8.dp,
            brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)),
            shape = shape
        )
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
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 550f),
        label = "press"
    )
    return this.scale(s)
}

/* Core Native Layout & Controls */

@Composable
fun SunoTopHeader(
    title: String,
    isScrolled: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val c = Suno.colors
    val bg by animateColorAsState(
        targetValue = if (isScrolled) c.bgElevated.copy(alpha = 0.96f) else c.bg,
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
                .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = c.text,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
        HorizontalDivider(
            thickness = 0.6.dp,
            color = c.divider.copy(alpha = divAlpha)
        )
    }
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
            .padding(start = 4.dp, end = 2.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text.uppercase(Locale.ROOT),
            color = c.textMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.9.sp
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = c.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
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
    elevation: Dp = 3.dp,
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
        thickness = 0.65.dp,
        color = Suno.colors.divider.copy(alpha = if (Suno.colors.isLight) 0.9f else 0.75f)
    )
}

@Composable
fun SunoRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color? = null,
    leadingBg: Color? = null,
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
                indication = ripple(color = c.text.copy(alpha = 0.14f)),
                onClick = onClick
            )
    } else {
        modifier.fillMaxWidth()
    }
    Row(
        modifier = rowMod.padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(leadingBg ?: c.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint ?: c.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                color = c.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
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
                    maxLines = 1,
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
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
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
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun Modifier.widthIn(max: Dp): Modifier =
    androidx.compose.foundation.layout.run { this@widthIn.widthIn(max = max) }

@Composable
fun SunoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val track by animateColorAsState(
        targetValue = if (checked) c.accent else c.well,
        animationSpec = tween(180),
        label = "swTrack"
    )
    val thumbX by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "swX"
    )
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 30.dp)
            .clip(CircleShape)
            .background(track)
            .border(
                width = 0.8.dp,
                color = if (checked) Color.Transparent else c.stroke,
                shape = CircleShape
            )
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
                .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(Color.White, Color(0xFFEAECEF)))
                )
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
    height: Dp = 52.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .pressScale(interaction)
            .tactileAccent(shape = shape, elevation = 10.dp, danger = danger)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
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
    val shape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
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
            .height(if (compact) 34.dp else 48.dp)
            .pressScale(interaction)
            .clip(shape)
            .background(bg)
            .border(0.7.dp, if (tinted || danger) fg.copy(alpha = 0.16f) else c.stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = fg.copy(alpha = 0.18f)),
                onClick = onClick
            )
            .padding(horizontal = if (compact) 12.dp else 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            }
            Text(
                text = text,
                color = fg,
                fontSize = if (compact) 13.sp else 14.5.sp,
                fontWeight = FontWeight.SemiBold,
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
    val base = modifier.size(size).pressScale(interaction, 0.93f)
    val styled = when {
        accent -> base.tactileAccent(shape = shape, elevation = 10.dp)
        active -> base
            .clip(shape)
            .background(c.accentSoft)
            .border(0.8.dp, c.accent.copy(alpha = 0.35f), shape)
        else -> base.tactileCard(shape = shape, elevation = 4.dp)
    }
    val tint = when {
        accent -> Color.White
        active -> c.accent
        else -> c.text
    }
    Box(
        modifier = styled.clickable(
            interactionSource = interaction,
            indication = null,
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
    bg: Color = Suno.colors.well
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.well)
            .border(0.7.dp, c.stroke, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSel = value == selected
            val shape = RoundedCornerShape(11.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .then(
                        if (isSel) {
                            Modifier
                                .shadow(if (c.isLight) 3.dp else 4.dp, shape, clip = false, ambientColor = c.shadowColor, spotColor = c.shadowColor)
                                .background(
                                    if (c.isLight) Color.White else Color(0xFF252B37),
                                    shape
                                )
                                .border(0.7.dp, c.topHighlight, shape)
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
                    fontSize = 13.sp,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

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
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = c.textSub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                text = valueText,
                color = c.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = if (c.isLight) c.well else Color(0xFF262D3A),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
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
    trailing: (@Composable () -> Unit)? = null
) {
    val c = Suno.colors
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.well)
            .border(
                width = if (focused) 1.2.dp else 0.7.dp,
                color = if (focused) c.accent.copy(alpha = 0.75f) else c.stroke,
                shape = shape
            )
            .padding(
                start = 14.dp,
                end = if (trailing != null) 8.dp else 14.dp,
                top = if (singleLine) 12.dp else 12.dp,
                bottom = 12.dp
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
                    fontSize = 15.sp,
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

/* Flush Edge-to-Edge Native Bottom Navigation */

@Composable
fun SunoBottomBar(
    activeTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val items = listOf(
        Triple(0, "Alarms", Icons.Rounded.Alarm),
        Triple(1, "Voice Studio", Icons.Rounded.Mic),
        Triple(2, "Settings", Icons.Rounded.Settings)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.navBg)
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = c.divider.copy(alpha = 0.8f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (idx, label, icon) ->
                val selected = activeTab == idx
                val pillBg by animateColorAsState(
                    targetValue = if (selected) c.navPill else Color.Transparent,
                    animationSpec = tween(180),
                    label = "navPill"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) c.accent else c.textMuted,
                    animationSpec = tween(180),
                    label = "navFg"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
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
                    Box(
                        modifier = Modifier
                            .size(width = 60.dp, height = 32.dp)
                            .clip(CircleShape)
                            .background(pillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = fg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        color = fg,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/* Smooth Scrollable Wheel Time Picker */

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
        // Center focus band
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(itemHeight + 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (c.isLight) c.surface else c.surface.copy(alpha = 0.9f))
                .border(0.8.dp, c.stroke, RoundedCornerShape(16.dp))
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
                modifier = Modifier.width(88.dp),
                onSelected = { newIdx ->
                    curOnChange(toH24(newIdx, curIsPm), curMinIdx)
                }
            )
            Text(
                text = ":",
                color = c.textMuted,
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
            WheelColumn(
                items = minutes,
                selectedIndex = minIdx,
                itemHeight = itemHeight,
                fadeColor = fadeColor,
                modifier = Modifier.width(88.dp),
                onSelected = { newMin ->
                    curOnChange(toH24(curH12Idx, curIsPm), newMin)
                }
            )
            Spacer(Modifier.width(18.dp))
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.well)
                    .border(0.7.dp, c.stroke, RoundedCornerShape(14.dp))
                    .padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(false to "AM", true to "PM").forEach { (pm, label) ->
                    val sel = isPm == pm
                    val shape = RoundedCornerShape(11.dp)
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 42.dp)
                            .then(
                                if (sel) Modifier.tactileAccent(shape = shape, elevation = 6.dp)
                                else Modifier.clip(shape)
                            )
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
                            fontSize = 14.sp,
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
            info.visibleItemsInfo.minByOrNull {
                abs((it.offset + it.size / 2) - vpCenter)
            }?.index ?: listState.firstVisibleItemIndex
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
                val targetScale = when (dist) {
                    0 -> 1f
                    1 -> 0.72f
                    else -> 0.54f
                }
                val targetAlpha = when (dist) {
                    0 -> 1f
                    1 -> 0.36f
                    else -> 0.14f
                }
                val itemScale by animateFloatAsState(targetScale, tween(90), label = "wS")
                val itemAlpha by animateFloatAsState(targetAlpha, tween(90), label = "wA")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (index != centerIndex) {
                                scope.launch { listState.animateScrollToItem(index) }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[mod],
                        color = if (dist == 0) c.clock else c.text,
                        fontSize = 38.sp,
                        fontWeight = if (dist == 0) FontWeight.Bold else FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier
                            .scale(itemScale)
                            .alpha(itemAlpha)
                    )
                }
            }
        }
        // Subtle depth fade masks top & bottom
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .background(Brush.verticalGradient(listOf(fadeColor, fadeColor.copy(alpha = 0f))))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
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
        containerColor = c.surface,
        contentColor = c.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.textMuted.copy(alpha = 0.35f)) }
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
                fontWeight = FontWeight.Bold,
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
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(21.dp)
                            )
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
                .tactileCard(shape = RoundedCornerShape(24.dp), elevation = 16.dp)
                .padding(22.dp)
        ) {
            Text(text = title, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(text = message, color = c.textSub, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SunoSoftButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                SunoPrimaryButton(
                    text = confirmLabel,
                    danger = danger,
                    height = 48.dp,
                    onClick = {
                        onDismiss()
                        onConfirm()
                    },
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
                .shadow(12.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color(0xFF1E242E))
                .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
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
            override fun handleOnBackPressed() {
                // Keep alarm active until user dismisses or snoozes
            }
        })

        applyIntent(intent)

        setContent {
            val ceramic = isCeramicState.value
            val payload = payloadState.value
            val shakes = shakeCountState.intValue
            SunoTheme(isCeramic = ceramic) {
                RingingScreen(
                    payload = payload,
                    shakeCount = shakes,
                    shakeTarget = SHAKE_TARGET,
                    onDismiss = { dismissAlarm() },
                    onSnooze = { snoozeAlarm() }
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

        val barStyle = if (ceramic) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    private fun updateShakeRegistration() {
        unregisterShake()
        if (payloadState.value.dismissMode != "shake") return
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager = sm
        accelerometer = acc
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_UI)
    }

    private fun unregisterShake() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val ev = event ?: return
        if (handled || payloadState.value.dismissMode != "shake") return
        val x = ev.values[0]
        val y = ev.values[1]
        val z = ev.values[2]
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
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
        runCatching {
            startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
        }
        runCatching { finishAndRemoveTask() }
    }

    private fun snoozeAlarm() {
        if (handled) return
        handled = true
        val p = payloadState.value
        PermUtils.haptic(this, "light")
        runCatching {
            startService(
                Intent(this, AlarmService::class.java)
                    .setAction(AlarmService.ACTION_SNOOZE)
                    .putExtras(p.toBundle())
            )
        }
        if (p.isTest) {
            Toast.makeText(this, "Test snooze (${p.snoozeMin} min)", Toast.LENGTH_SHORT).show()
        }
        runCatching { finishAndRemoveTask() }
    }

    override fun onResume() {
        super.onResume()
        updateShakeRegistration()
    }

    override fun onPause() {
        super.onPause()
        unregisterShake()
    }

    override fun onDestroy() {
        unregisterShake()
        AlarmActivityRef.detach(this)
        super.onDestroy()
    }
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
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseVal"
    )
    val (hh, mm, ap) = TimeUtils.fmt12(payload.hour24, payload.minute)
    val dateStr = remember {
        SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date())
    }
    val tag = when {
        payload.isTest -> "TEST ALARM"
        payload.alarmMode == "silent" -> "SILENT ALARM"
        payload.alarmMode == "vibrate" -> "VIBRATE ONLY"
        payload.usingVoiceClip -> "MY VOICE"
        else -> "ALARM RINGING"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Soft ambient glow behind the clock
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
                .size(280.dp)
                .scale(pulse)
                .background(
                    brush = Brush.radialGradient(
                        listOf(
                            c.accent.copy(alpha = if (c.isLight) 0.14f else 0.20f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.accentSoft)
                        .border(0.8.dp, c.accent.copy(alpha = 0.3f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tag,
                        color = c.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "$hh:$mm",
                    color = c.clock,
                    fontSize = 78.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2.5).sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )

                Text(
                    text = "$ap  ·  $dateStr",
                    color = c.textSub,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(26.dp))

                Text(
                    text = payload.title.ifBlank { "SunoAlarm" },
                    color = c.text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                val msg = payload.message.trim()
                if (msg.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactileCard(shape = RoundedCornerShape(20.dp), elevation = 6.dp)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = msg,
                            color = c.text,
                            fontSize = 17.sp,
                            lineHeight = 24.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            when (payload.dismissMode) {
                "math" -> MathDismissCard(seed = payload.reqCode + payload.minute, onSolved = onDismiss)
                "shake" -> ShakeDismissCard(count = shakeCount, target = shakeTarget)
                "tap" -> SunoPrimaryButton(
                    text = "Stop Alarm",
                    onClick = onDismiss,
                    height = 60.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                else -> SlideToStopBar(onDismiss = onDismiss)
            }

            Spacer(Modifier.height(14.dp))

            SunoSoftButton(
                text = "Snooze ${payload.snoozeMin} min",
                onClick = onSnooze,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SlideToStopBar(onDismiss: () -> Unit) {
    val c = Suno.colors
    val density = LocalDensity.current
    val thumbSize = 58.dp
    val pad = 5.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    val padPx = with(density) { pad.toPx() }
    val currentDismiss by rememberUpdatedState(onDismiss)

    var maxOffsetPx by remember { mutableFloatStateOf(1f) }
    var rawOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var triggered by remember { mutableStateOf(false) }

    val animOffset by animateFloatAsState(
        targetValue = rawOffset,
        animationSpec = if (dragging) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "slideX"
    )
    val progress = (animOffset / maxOffsetPx).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(CircleShape)
            .background(if (c.isLight) c.surface else c.surface)
            .border(0.9.dp, c.stroke, CircleShape)
            .onSizeChanged { maxOffsetPx = (it.width - thumbPx - padPx * 2f).coerceAtLeast(1f) }
            .padding(pad)
    ) {
        // Trailing accent fill
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(thumbSize + with(density) { animOffset.toDp() })
                .clip(CircleShape)
                .background(c.accent.copy(alpha = 0.14f + 0.34f * progress))
        )

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .alpha((1f - progress * 1.5f).coerceIn(0f, 0.75f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Slide to stop",
                color = c.textSub,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
            Icon(
                imageVector = Icons.Rounded.DoubleArrow,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(animOffset.roundToInt(), 0) }
                .size(thumbSize)
                .tactileAccent(shape = CircleShape, elevation = 10.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (!triggered && rawOffset >= maxOffsetPx * 0.76f) {
                                triggered = true
                                rawOffset = maxOffsetPx
                                currentDismiss()
                            } else if (!triggered) {
                                rawOffset = 0f
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            if (!triggered) rawOffset = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (!triggered) {
                                rawOffset = (rawOffset + dragAmount).coerceIn(0f, maxOffsetPx)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DoubleArrow,
                contentDescription = "Stop",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun MathDismissCard(
    seed: Int,
    onSolved: () -> Unit
) {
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
        modifier = Modifier
            .fillMaxWidth()
            .tactileCard(shape = RoundedCornerShape(22.dp), elevation = 6.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (wrong) "Try again  ·  ${puzzle.first}" else "Solve to stop  ·  ${puzzle.first}",
            color = if (wrong) c.danger else c.text,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        for (row in 0..1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (col in 0..1) {
                    val value = puzzle.third[row * 2 + col]
                    SunoSoftButton(
                        text = value.toString(),
                        tinted = true,
                        onClick = {
                            if (value == puzzle.second) {
                                onSolved()
                            } else {
                                wrong = true
                                PermUtils.haptic(ctx, "heavy")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (row == 0) Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ShakeDismissCard(
    count: Int,
    target: Int
) {
    val c = Suno.colors
    val frac by animateFloatAsState(
        targetValue = (count.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "shakeProg"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileCard(shape = RoundedCornerShape(22.dp), elevation = 6.dp)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Shake phone to stop  ($count / $target)",
            color = c.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 12.dp)
                .height(12.dp)
                .clip(CircleShape)
                .background(c.well)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(c.accentBot, c.accentTop)))
            )
        }
    }
}
