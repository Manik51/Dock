package com.pulsemesh.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseMotion
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Atmospheric deep-space backdrop with slow-drifting ambient light orbs
 * so Liquid Glass surfaces visibly refract and glow.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    isSosArmed: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "ambientOrbs")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbPhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(PulseColors.ObsidianBg)
    ) {
        val w = size.width
        val h = size.height
        val orb1Center = Offset(
            x = w * (0.25f + 0.12f * cos(phase)),
            y = h * (0.22f + 0.08f * sin(phase))
        )
        val orb2Center = Offset(
            x = w * (0.78f + 0.10f * sin(phase * 0.8f)),
            y = h * (0.68f + 0.10f * cos(phase * 0.8f))
        )

        val primaryGlow = if (isSosArmed) PulseColors.SignalRed else PulseColors.IceCyan
        val secondaryGlow = if (isSosArmed) Color(0xFF991B1B) else Color(0xFF4338CA)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.34f), Color.Transparent),
                center = orb1Center,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = orb1Center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryGlow.copy(alpha = 0.32f), Color.Transparent),
                center = orb2Center,
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = orb2Center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(PulseColors.AmbientIndigo.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
    }
}

/**
 * Translucent iOS "Clear" Liquid Glass container:
 * Crystal-clear optical center + -45° specular corner rim + subtle dispersion edge.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = Color(0xBD12151E),
    borderTopColor: Color = Color(0x3DFFFFFF),
    borderBottomColor: Color = Color(0x1AFFFFFF),
    content: @Composable BoxScope.() -> Unit
) {
    val opticalRim = Brush.linearGradient(
        colors = listOf(borderTopColor, Color(0x14FFFFFF), borderBottomColor)
    )
    val clearGlassFill = Brush.verticalGradient(
        colors = listOf(
            Color(0xCC1A1E2B),
            containerColor,
            Color(0xB20C0F16)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(clearGlassFill)
            .border(0.85.dp, opticalRim, shape),
        content = content
    )
}

@Composable
fun HairlineHorizontalDivider(
    modifier: Modifier = Modifier,
    color: Color = PulseColors.HairlineSubtle
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
fun HairlineVerticalDivider(
    modifier: Modifier = Modifier,
    color: Color = PulseColors.HairlineSubtle
) {
    Box(
        modifier = modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(color)
    )
}

@Composable
fun StatusDot(
    color: Color,
    size: Dp = 7.dp,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!pulsing) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    } else {
        val infinite = rememberInfiniteTransition(label = "dotPulse")
        val haloScale by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = PulseMotion.MechanicalEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "haloScale"
        )
        val haloAlpha by infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = PulseMotion.MechanicalEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "haloAlpha"
        )
        Box(modifier = modifier.size(size * 2.2f), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(size)
                    .scale(haloScale)
                    .clip(CircleShape)
                    .background(color.copy(alpha = haloAlpha))
            )
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Spring-animated iOS Liquid Glass tactile button with scale-on-press & specular rim.
 */
@Composable
fun TactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = PulseColors.GraphiteElevated,
    pressedBackgroundColor: Color = Color(0xCC2C3A54),
    contentColor: Color = PulseColors.TextPrimary,
    borderColor: Color = PulseColors.GlassSpecular,
    height: Dp = 44.dp,
    leadingDotColor: Color? = null,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = PulseMotion.mechanicalSpring(),
        label = "glassScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed && enabled) pressedBackgroundColor else backgroundColor,
        animationSpec = PulseMotion.mechanicalTween(100),
        label = "glassBg"
    )

    val shape = RoundedCornerShape(14.dp)
    val rim = Brush.verticalGradient(
        colors = listOf(borderColor, borderColor.copy(alpha = 0.25f))
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(height)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, rim, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingDotColor != null) {
                StatusDot(color = leadingDotColor, size = 6.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = PulseTelemetryType.TopBarTitle,
                color = if (enabled) contentColor else PulseColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * iOS Liquid Glass pill segmented switch with smooth sliding capsule.
 */
@Composable
fun <T> SegmentedSwitch(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelFor: (T) -> String,
    modifier: Modifier = Modifier,
    accentForSelected: ((T) -> Color?)? = null
) {
    val shape = RoundedCornerShape(14.dp)
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .clip(shape)
            .background(Color(0x880B1220))
            .border(1.dp, PulseColors.Hairline, shape)
            .padding(2.dp)
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = PulseMotion.mechanicalSpring(),
            label = "segThumb"
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x38FFFFFF), PulseColors.GraphiteElevated)
                    )
                )
                .border(1.dp, PulseColors.GlassSpecular.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) PulseColors.TextPrimary else PulseColors.TextMuted,
                    animationSpec = PulseMotion.mechanicalTween(150),
                    label = "segText"
                )
                val dotColor = if (isSelected) accentForSelected?.invoke(option) else null

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(option) }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dotColor != null) {
                            StatusDot(color = dotColor, size = 5.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = labelFor(option),
                            style = PulseTelemetryType.Badge,
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating iOS Liquid Glass Top Bar with optional telemetry strip.
 */
@Composable
fun PulseTopBar(
    title: String,
    modifier: Modifier = Modifier,
    metaRow: String? = null,
    onOpenSettings: (() -> Unit)? = null,
    rightContent: @Composable RowScope.() -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        StatusDot(color = PulseColors.SignalGreen, size = 6.dp, pulsing = true)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            style = PulseTelemetryType.TopBarTitle,
                            color = PulseColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rightContent()
                        if (onOpenSettings != null) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x22FFFFFF))
                                    .border(1.dp, PulseColors.Hairline, CircleShape)
                                    .clickable(onClick = onOpenSettings),
                                contentAlignment = Alignment.Center
                            ) {
                                PulseIcons.KeyIcon(tint = PulseColors.TextPrimary, size = 14.dp)
                            }
                        }
                    }
                }
                if (metaRow != null) {
                    HairlineHorizontalDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x33060911))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = metaRow,
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated vertical audio/waveform bars for voice notes and live call meters.
 */
@Composable
fun HairlineWaveform(
    amplitudes: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = PulseColors.IceCyan,
    inactiveColor: Color = PulseColors.TextMuted,
    markerRedAtTip: Boolean = false
) {
    Canvas(modifier = modifier) {
        if (amplitudes.isEmpty()) return@Canvas
        val count = amplitudes.size
        val step = size.width / count.toFloat()
        val midY = size.height / 2f
        val maxHalf = (size.height * 0.44f).coerceAtLeast(2f)

        amplitudes.forEachIndexed { idx, amp ->
            val x = idx * step + step * 0.5f
            val frac = idx.toFloat() / count.toFloat()
            val barHalf = (amp.coerceIn(0.1f, 1f)) * maxHalf
            val color = if (frac <= progress) activeColor else inactiveColor
            drawLine(
                color = color,
                start = Offset(x, midY - barHalf),
                end = Offset(x, midY + barHalf),
                strokeWidth = 2.5f
            )
        }

        if (markerRedAtTip) {
            val tipX = (progress.coerceIn(0f, 1f)) * size.width
            drawCircle(
                color = PulseColors.SignalRed.copy(alpha = 0.3f),
                radius = 7.dp.toPx(),
                center = Offset(tipX, midY)
            )
            drawCircle(
                color = PulseColors.SignalRed,
                radius = 3.5.dp.toPx(),
                center = Offset(tipX, midY)
            )
        }
    }
}

enum class PulseTab(val label: String) {
    MAP("Map"),
    RADAR("Friends"),
    CHATS("Chats"),
    SOS("SOS")
}

/**
 * iOS 26 Frosted White Liquid Glass Pill Dock with magnifying lens & chromatic rim.
 */
@Composable
fun PulseBottomNav(
    selectedTab: PulseTab,
    onSelectTab: (PulseTab) -> Unit,
    unreadChatsCount: Int,
    isSosArmed: Boolean,
    modifier: Modifier = Modifier
) {
    val tabs = PulseTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xCC1C202E), Color(0xBA10131C))
                    )
                )
                .border(
                    0.85.dp,
                    Brush.linearGradient(
                        colors = listOf(Color(0x44FFFFFF), Color(0x18FFFFFF), Color(0x2AFFFFFF))
                    ),
                    RoundedCornerShape(32.dp)
                )
                .padding(5.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = PulseMotion.mechanicalSpring(),
                label = "dockCapsule"
            )

            // Crystal-clear "Clear" Liquid Glass Lens with optical refraction rim
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0x44FFFFFF), Color(0x12FFFFFF), Color(0x2E38BDF8))
                        )
                    )
                    .border(
                        1.4.dp,
                        Brush.linearGradient(
                            colors = listOf(Color(0xEEFFFFFF), Color(0x44FFFFFF), Color(0xAA38BDF8))
                        ),
                        RoundedCornerShape(28.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 1.0f,
                        animationSpec = PulseMotion.mechanicalSpring(),
                        label = "tabScale"
                    )
                    val tint = when {
                        tab == PulseTab.SOS && isSosArmed -> PulseColors.SignalRed
                        isSelected && (tab == PulseTab.MAP || tab == PulseTab.SOS) -> PulseColors.SignalRed
                        isSelected -> Color.White
                        else -> Color(0xFFB0BEC5)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .scale(iconScale)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (tab) {
                                PulseTab.MAP -> PulseIcons.MapPinIcon(tint = tint, size = 19.dp)
                                PulseTab.RADAR -> PulseIcons.UsersIcon(tint = tint, size = 19.dp)
                                PulseTab.CHATS -> PulseIcons.ChatBubbleIcon(tint = tint, size = 19.dp)
                                PulseTab.SOS -> PulseIcons.SosAlertIcon(tint = tint, size = 19.dp)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = PulseTelemetryType.Badge,
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }
}
