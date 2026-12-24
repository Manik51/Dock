package com.pulsemesh.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.ui.components.HairlineHorizontalDivider
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.PulseTopBar
import com.pulsemesh.app.ui.components.SegmentedSwitch
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RadioTxMode(val label: String) {
    TX("Visible"),
    QUIET("Hidden")
}

enum class RadarRange(val label: String, val maxMeters: Float) {
    R150("150m", 150f),
    R500("500m", 500f),
    R1000("1km", 1000f)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    peers: List<MeshPeer>,
    selectedPeerId: String,
    onSelectPeer: (MeshPeer) -> Unit,
    onCallPeer: (MeshPeer) -> Unit,
    onMessagePeer: (MeshPeer) -> Unit,
    onDropInPeer: (MeshPeer) -> Unit,
    onBuzzPeer: (MeshPeer) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var txMode by remember { mutableStateOf(RadioTxMode.TX) }
    var radarRange by remember { mutableStateOf(RadarRange.R500) }
    var actionSheetPeer by remember { mutableStateOf<MeshPeer?>(null) }

    val selectedPeer = peers.firstOrNull { it.id == selectedPeerId } ?: peers.first()

    val infiniteTransition = rememberInfiniteTransition(label = "radarSweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweepAngle"
    )
    val sonarPulse by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonarPulse"
    )

    val textMeasurer = rememberTextMeasurer()

    Column(modifier = modifier.fillMaxSize()) {
        PulseTopBar(
            title = "Nearby Radar",
            metaRow = "${peers.size} friends around you  ·  Tap any dot to connect",
            onOpenSettings = onOpenSettings,
            rightContent = {
                SegmentedSwitch(
                    options = RadioTxMode.entries,
                    selected = txMode,
                    onSelect = { txMode = it },
                    labelFor = { it.label },
                    accentForSelected = { mode ->
                        if (mode == RadioTxMode.TX) PulseColors.IceCyan else PulseColors.TextMuted
                    }
                )
            }
        )

        // Centered Liquid Glass Sonar Dial
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                val peerScreenPositions = remember(peers, radarRange, constraints.maxWidth) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val center = Offset(w / 2f, h / 2f)
                    val maxRadius = (minOf(w, h) / 2f) * 0.78f

                    peers.associate { peer ->
                        val normDist = (peer.distanceMeters / radarRange.maxMeters).coerceIn(0.16f, 0.95f)
                        val rad = (peer.azimuthDeg - 90f) * (PI.toFloat() / 180f)
                        val px = center.x + cos(rad) * maxRadius * normDist
                        val py = center.y + sin(rad) * maxRadius * normDist
                        peer.id to Offset(px, py)
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(peers, radarRange) {
                            detectTapGestures { tapOffset ->
                                val hit = peers.minByOrNull { peer ->
                                    val pos = peerScreenPositions[peer.id] ?: Offset.Zero
                                    hypot(tapOffset.x - pos.x, tapOffset.y - pos.y)
                                }
                                if (hit != null) {
                                    val pos = peerScreenPositions[hit.id] ?: Offset.Zero
                                    if (hypot(tapOffset.x - pos.x, tapOffset.y - pos.y) <= 44.dp.toPx()) {
                                        onSelectPeer(hit)
                                        actionSheetPeer = hit
                                    }
                                }
                            }
                        }
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = (size.minDimension / 2f) * 0.78f
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                    // Subtle frosted dial disc
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2838BDF8), Color(0x14161E2E), Color.Transparent),
                            center = center,
                            radius = maxRadius
                        ),
                        radius = maxRadius,
                        center = center
                    )

                    // Expanding sonar ring in TX mode
                    if (txMode == RadioTxMode.TX) {
                        drawCircle(
                            color = PulseColors.IceCyan.copy(alpha = (1f - sonarPulse) * 0.35f),
                            radius = maxRadius * sonarPulse,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    // Crosshair axes
                    drawLine(PulseColors.HairlineSubtle, Offset(center.x, center.y - maxRadius), Offset(center.x, center.y + maxRadius), 1f)
                    drawLine(PulseColors.HairlineSubtle, Offset(center.x - maxRadius, center.y), Offset(center.x + maxRadius, center.y), 1f)

                    val ringFractions = listOf(0.33f, 0.66f, 1.0f)
                    val ringLabels = when (radarRange) {
                        RadarRange.R150 -> listOf("50m", "100m", "150m")
                        RadarRange.R500 -> listOf("150m", "300m", "500m")
                        RadarRange.R1000 -> listOf("330m", "660m", "1KM")
                    }
                    ringFractions.forEachIndexed { idx, frac ->
                        val r = maxRadius * frac
                        drawCircle(
                            color = if (idx == 2) PulseColors.Hairline else PulseColors.HairlineSubtle,
                            radius = r,
                            center = center,
                            style = Stroke(width = 1.1f)
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = ringLabels[idx],
                            topLeft = Offset(center.x + 4.dp.toPx(), center.y - r + 2.dp.toPx()),
                            style = PulseTelemetryType.Badge.copy(color = PulseColors.TextMuted)
                        )
                    }

                    for (deg in 0 until 360 step 15) {
                        val isMajor = deg % 30 == 0
                        val rad = (deg - 90f) * (PI.toFloat() / 180f)
                        val inner = maxRadius * (if (isMajor) 0.96f else 0.985f)
                        val outer = maxRadius * 1.015f
                        drawLine(
                            color = if (isMajor) PulseColors.TextSecondary.copy(alpha = 0.6f) else PulseColors.HairlineSubtle,
                            start = Offset(center.x + cos(rad) * inner, center.y + sin(rad) * inner),
                            end = Offset(center.x + cos(rad) * outer, center.y + sin(rad) * outer),
                            strokeWidth = if (isMajor) 1.3f else 1f
                        )
                        if (isMajor) {
                            val labelR = maxRadius * 1.10f
                            val labelText = when (deg) {
                                0 -> "N 000°"
                                90 -> "E 090°"
                                180 -> "S 180°"
                                270 -> "W 270°"
                                else -> deg.toString().padStart(3, '0') + "°"
                            }
                            val isCardinal = deg % 90 == 0
                            val measured = textMeasurer.measure(
                                labelText,
                                style = PulseTelemetryType.Badge.copy(
                                    color = if (isCardinal) PulseColors.IceCyan else PulseColors.TextMuted
                                )
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    center.x + cos(rad) * labelR - measured.size.width / 2f,
                                    center.y + sin(rad) * labelR - measured.size.height / 2f
                                )
                            )
                        }
                    }

                    // Rotating liquid-cyan sweep cone
                    if (txMode == RadioTxMode.TX) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.16f to PulseColors.IceCyan.copy(alpha = 0.20f),
                                0.17f to Color.Transparent,
                                center = center
                            ),
                            startAngle = sweepAngle - 90f - 58f,
                            sweepAngle = 60f,
                            useCenter = true,
                            topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                            size = Size(maxRadius * 2f, maxRadius * 2f)
                        )
                        val beamRad = (sweepAngle - 90f) * (PI.toFloat() / 180f)
                        drawLine(
                            color = PulseColors.IceCyan.copy(alpha = 0.7f),
                            start = center,
                            end = Offset(center.x + cos(beamRad) * maxRadius, center.y + sin(beamRad) * maxRadius),
                            strokeWidth = 1.6f
                        )
                    }

                    // Dashed relay lines
                    peers.forEach { peer ->
                        val pos = peerScreenPositions[peer.id] ?: return@forEach
                        val parentPos = if (peer.relayVia != null) {
                            val relay = peers.firstOrNull { it.callsign == peer.relayVia }
                            relay?.let { peerScreenPositions[it.id] } ?: center
                        } else {
                            center
                        }
                        drawLine(
                            color = PulseColors.IceCyan.copy(alpha = 0.4f),
                            start = parentPos,
                            end = pos,
                            strokeWidth = 1.2f,
                            pathEffect = dashEffect
                        )
                    }

                    // Center reticle
                    drawCircle(PulseColors.TextPrimary, radius = 4.dp.toPx(), center = center)

                    // Peer blips
                    peers.forEach { peer ->
                        val pos = peerScreenPositions[peer.id] ?: return@forEach
                        val isSelected = peer.id == selectedPeer.id
                        if (isSelected) {
                            drawCircle(PulseColors.SignalRed.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = pos)
                            drawCircle(PulseColors.SignalRed, radius = 5.dp.toPx(), center = pos)
                        } else {
                            drawCircle(PulseColors.IceCyan.copy(alpha = 0.25f), radius = 8.dp.toPx(), center = pos)
                            drawCircle(PulseColors.TextPrimary, radius = 4.dp.toPx(), center = pos)
                        }

                        val tag = "${peer.callsign} ${peer.distanceMeters.roundToInt()}m"
                        drawText(
                            textMeasurer = textMeasurer,
                            text = tag,
                            topLeft = Offset(pos.x + 8.dp.toPx(), pos.y - 6.dp.toPx()),
                            style = PulseTelemetryType.Badge.copy(
                                color = if (isSelected) PulseColors.TextPrimary else PulseColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        // Bottom Liquid Glass Telemetry Card & Range Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${selectedPeer.fullName} · ${selectedPeer.distanceMeters.roundToInt()}m away · ${if (selectedPeer.hopCount == 1) "Direct" else "Via ${selectedPeer.relayVia}"} · Strong Signal",
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Range",
                    style = PulseTelemetryType.SpecLabel,
                    color = PulseColors.TextSecondary
                )
                SegmentedSwitch(
                    options = RadarRange.entries,
                    selected = radarRange,
                    onSelect = { radarRange = it },
                    labelFor = { it.label }
                )
            }
        }
    }

    actionSheetPeer?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { actionSheetPeer = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xEC111827),
            contentColor = PulseColors.TextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PulseColors.GlassSpecular, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = PulseColors.IceCyan, size = 7.dp, pulsing = true)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = target.fullName,
                            style = PulseTypography.titleMedium,
                            color = PulseColors.TextPrimary
                        )
                    }
                    Text(
                        text = "${target.distanceMeters.roundToInt()}m away",
                        style = PulseTelemetryType.MetaStrip,
                        color = PulseColors.IceCyan
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (target.relayVia == null) "Direct Connection · Verified Friend" else "Connected via ${target.relayVia} · Verified Friend",
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                HairlineHorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TactileButton(
                        text = "Voice Call",
                        onClick = {
                            actionSheetPeer = null
                            onCallPeer(target)
                        },
                        modifier = Modifier.weight(1f),
                        backgroundColor = PulseColors.IceCyan,
                        pressedBackgroundColor = PulseColors.IceCyan.copy(alpha = 0.8f),
                        contentColor = PulseColors.ObsidianBg,
                        borderColor = PulseColors.TextPrimary
                    )
                    TactileButton(
                        text = "Message",
                        onClick = {
                            actionSheetPeer = null
                            onMessagePeer(target)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TactileButton(
                        text = "Walkie-Talkie",
                        onClick = {
                            actionSheetPeer = null
                            onDropInPeer(target)
                        },
                        modifier = Modifier.weight(1f),
                        leadingDotColor = PulseColors.SignalRed
                    )
                    TactileButton(
                        text = "Ring / Buzz",
                        onClick = {
                            actionSheetPeer = null
                            onBuzzPeer(target)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}
