package com.pulsemesh.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.pulsemesh.app.mesh.NearbyEndpoint
import com.pulsemesh.app.model.FriendRequest
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.model.MockMeshData
import com.pulsemesh.app.ui.components.HairlineHorizontalDivider
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.PulseTopBar
import com.pulsemesh.app.ui.components.SegmentedSwitch
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography
import kotlin.math.roundToInt

@Composable
fun FriendsScreen(
    peers: List<MeshPeer>,
    discoveredEndpoints: List<NearbyEndpoint> = emptyList(),
    friendRequests: List<FriendRequest>,
    dropInMode: DropInConsentMode,
    onChangeDropInMode: (DropInConsentMode) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onRejectRequest: (String) -> Unit,
    onPairEndpoint: (String) -> Unit = {},
    onOpenNameDrop: () -> Unit,
    onCallPeer: (MeshPeer) -> Unit,
    onMessagePeer: (MeshPeer) -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        PulseTopBar(
            title = "Friends & Pairing",
            metaRow = "${peers.size} friends nearby  ·  Public ID: DOCK-9F4A-C812",
            onOpenSettings = onOpenSettings
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 0. Live Nearby Friends Radar
            item {
                var isRadarActive by remember { mutableStateOf(true) }
                val infiniteRadar = rememberInfiniteTransition(label = "friendsRadar")
                val sweepAngle by infiniteRadar.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2800, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "friendsSweep"
                )
                LiquidGlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Live Nearby Radar", style = PulseTypography.titleSmall, color = Color.White)
                                Text(
                                    text = "${peers.size} connected · ${discoveredEndpoints.size} detected",
                                    style = PulseTelemetryType.Badge,
                                    color = PulseColors.TextSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isRadarActive) PulseColors.SignalGreen.copy(alpha = 0.18f) else Color(0x1EFFFFFF))
                                    .clickable { isRadarActive = !isRadarActive }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                StatusDot(
                                    color = if (isRadarActive) PulseColors.SignalGreen else PulseColors.TextMuted,
                                    size = 6.dp,
                                    pulsing = isRadarActive
                                )
                                Text(
                                    text = if (isRadarActive) "ON" else "OFF",
                                    style = PulseTelemetryType.Badge,
                                    color = if (isRadarActive) PulseColors.SignalGreen else PulseColors.TextSecondary
                                )
                            }
                        }

                        if (isRadarActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(180.dp)) {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    val maxR = size.minDimension * 0.46f

                                    // Range rings (100m, 300m, 500m)
                                    listOf(0.34f, 0.67f, 1.0f).forEach { frac ->
                                        drawCircle(
                                            color = PulseColors.IceCyan.copy(alpha = 0.25f),
                                            radius = maxR * frac,
                                            center = c,
                                            style = Stroke(width = 1.dp.toPx())
                                        )
                                    }
                                    // Crosshairs
                                    drawLine(
                                        color = Color(0x18FFFFFF),
                                        start = Offset(c.x - maxR, c.y),
                                        end = Offset(c.x + maxR, c.y),
                                        strokeWidth = 1f
                                    )
                                    drawLine(
                                        color = Color(0x18FFFFFF),
                                        start = Offset(c.x, c.y - maxR),
                                        end = Offset(c.x, c.y + maxR),
                                        strokeWidth = 1f
                                    )

                                    // Rotating sweep beam
                                    rotate(degrees = sweepAngle, pivot = c) {
                                        drawArc(
                                            brush = Brush.sweepGradient(
                                                0.0f to Color.Transparent,
                                                0.75f to Color.Transparent,
                                                0.94f to PulseColors.IceCyan.copy(alpha = 0.16f),
                                                1.0f to PulseColors.SignalGreen.copy(alpha = 0.42f),
                                                center = c
                                            ),
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = true,
                                            topLeft = Offset(c.x - maxR, c.y - maxR),
                                            size = Size(maxR * 2f, maxR * 2f)
                                        )
                                    }

                                    // You (center dot)
                                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = c)
                                    drawCircle(color = PulseColors.IceCyan, radius = 3.5.dp.toPx(), center = c)

                                    // Connected friends blips with Avatar & Name
                                    peers.forEach { peer ->
                                        val normDist = if (peer.hasPosition) (peer.distanceMeters / 500f).coerceIn(0.22f, 0.88f) else 0.55f
                                        val rad = (peer.azimuthDeg - 90f) * (PI / 180.0)
                                        val px = c.x + (maxR * normDist * cos(rad)).toFloat()
                                        val py = c.y + (maxR * normDist * sin(rad)).toFloat()
                                        drawCircle(
                                            color = PulseColors.SignalGreen.copy(alpha = 0.28f),
                                            radius = 14.dp.toPx(),
                                            center = Offset(px, py)
                                        )
                                        drawCircle(
                                            color = PulseColors.SignalGreen,
                                            radius = 10.dp.toPx(),
                                            center = Offset(px, py)
                                        )
                                        val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.WHITE
                                            textSize = 11.dp.toPx()
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            isFakeBoldText = true
                                        }
                                        drawContext.canvas.nativeCanvas.drawText(
                                            peer.fullName.take(10),
                                            px,
                                            py + 22.dp.toPx(),
                                            labelPaint
                                        )
                                    }

                                    // Discovered nearby unpaired devices with Name
                                    discoveredEndpoints.forEachIndexed { idx, ep ->
                                        val angle = ((idx * 137 + 45) % 360) * (PI / 180.0)
                                        val dist = maxR * 0.62f
                                        val dx = c.x + (dist * cos(angle)).toFloat()
                                        val dy = c.y + (dist * sin(angle)).toFloat()
                                        drawCircle(
                                            color = Color(0x44FBBF24),
                                            radius = 13.dp.toPx(),
                                            center = Offset(dx, dy)
                                        )
                                        drawCircle(
                                            color = Color(0xFFFBBF24),
                                            radius = 9.dp.toPx(),
                                            center = Offset(dx, dy)
                                        )
                                        val epPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.parseColor("#FDE68A")
                                            textSize = 10.dp.toPx()
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            isFakeBoldText = true
                                        }
                                        drawContext.canvas.nativeCanvas.drawText(
                                            ep.displayName.take(12),
                                            dx,
                                            dy + 20.dp.toPx(),
                                            epPaint
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. Friend Requests
            item {
                LiquidGlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Friend Requests (${friendRequests.size})",
                            style = PulseTypography.titleSmall,
                            color = Color.White
                        )
                        HairlineHorizontalDivider()
                        if (friendRequests.isEmpty()) {
                            Text(
                                text = "No pending friend requests",
                                style = PulseTelemetryType.MetaStrip,
                                color = PulseColors.TextMuted
                            )
                        } else {
                            friendRequests.forEach { req ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(req.fullName, style = PulseTypography.titleSmall, color = Color.White)
                                        Text("${req.distanceMeters}m away", style = PulseTelemetryType.Badge, color = PulseColors.TextSecondary)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TactileButton(
                                            text = "Accept",
                                            onClick = { onAcceptRequest(req.id) },
                                            height = 32.dp,
                                            backgroundColor = PulseColors.SignalGreen,
                                            contentColor = Color(0xFF0A0C12)
                                        )
                                        TactileButton(
                                            text = "Decline",
                                            onClick = { onRejectRequest(req.id) },
                                            height = 32.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Real Discovered Nearby Dock Devices
            item {
                LiquidGlassCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Nearby Dock Devices (${discoveredEndpoints.size})",
                            style = PulseTypography.titleSmall,
                            color = Color.White
                        )
                        HairlineHorizontalDivider()
                        if (discoveredEndpoints.isEmpty()) {
                            Text(
                                text = "Scanning Bluetooth & Wi-Fi Direct... Make sure your friend also opened Dock.",
                                style = PulseTelemetryType.Badge,
                                color = PulseColors.TextMuted
                            )
                        } else {
                            discoveredEndpoints.forEach { ep ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusDot(
                                            color = if (ep.isConnected) PulseColors.SignalGreen else PulseColors.IceCyan,
                                            size = 6.dp,
                                            pulsing = !ep.isConnected
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(ep.displayName, style = PulseTypography.titleSmall, color = Color.White)
                                            Text(
                                                text = if (ep.isConnected) "Connected" else "Ready to Pair",
                                                style = PulseTelemetryType.Badge,
                                                color = PulseColors.TextSecondary
                                            )
                                        }
                                    }
                                    if (!ep.isConnected) {
                                        TactileButton(
                                            text = "Pair",
                                            onClick = { onPairEndpoint(ep.endpointId) },
                                            height = 32.dp,
                                            backgroundColor = PulseColors.IceCyan,
                                            contentColor = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Connected Friends List
            items(peers, key = { it.id }) { peer ->
                LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x280A84FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(peer.callsign, style = PulseTelemetryType.Badge, color = Color.White)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusDot(color = PulseColors.SignalGreen, size = 6.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(peer.fullName, style = PulseTypography.titleSmall, color = Color.White)
                                }
                                Text(
                                    if (peer.hasPosition) {
                                        "${peer.distanceMeters.roundToInt()}m away · ${if (peer.relayVia == null) "Direct" else "Via ${peer.relayVia}"}"
                                    } else {
                                        "Connected · waiting for friend's GPS"
                                    },
                                    style = PulseTelemetryType.Badge,
                                    color = PulseColors.TextSecondary
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TactileButton(text = "Chat", onClick = { onMessagePeer(peer) }, height = 34.dp)
                            TactileButton(text = "Call", onClick = { onCallPeer(peer) }, height = 34.dp)
                        }
                    }
                }
            }
        }
    }
}
