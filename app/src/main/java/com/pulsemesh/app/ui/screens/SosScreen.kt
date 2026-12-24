package com.pulsemesh.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.location.GpsFix
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.ui.components.HairlineHorizontalDivider
import com.pulsemesh.app.ui.components.HairlineVerticalDivider
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.PulseTopBar
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseMotion
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SosScreen(
    peers: List<MeshPeer>,
    isSosArmed: Boolean,
    onSetSosArmed: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    gpsFix: GpsFix = GpsFix(),
    modifier: Modifier = Modifier
) {
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val statusColor by animateColorAsState(
        targetValue = if (isSosArmed) PulseColors.SignalRed else PulseColors.TextSecondary,
        animationSpec = PulseMotion.mechanicalTween(180),
        label = "sosColor"
    )

    Column(modifier = modifier.fillMaxSize()) {
        PulseTopBar(
            title = "Emergency SOS",
            metaRow = "Works without SIM or Internet  ·  Reaches up to 4 friends away",
            onOpenSettings = onOpenSettings,
            rightContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(
                            if (isSosArmed) Color(0x38FF453A) else Color(0x2830D158),
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (isSosArmed) PulseColors.SignalRed else PulseColors.SignalGreen.copy(alpha = 0.5f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    StatusDot(
                        color = if (isSosArmed) PulseColors.SignalRed else PulseColors.SignalGreen,
                        size = 5.dp,
                        pulsing = isSosArmed
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSosArmed) "Sending Help" else "Ready",
                        style = PulseTelemetryType.Badge,
                        color = if (isSosArmed) PulseColors.SignalRed else PulseColors.TextPrimary
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2x2 Easy-to-Understand Status Grid
            LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().height(74.dp)) {
                        TelemetryCell(
                            label = "CONNECTION",
                            value = if (peers.isNotEmpty()) "${peers.size} friend online" else "Scanning",
                            subValue = "Bluetooth + Wi-Fi",
                            modifier = Modifier.weight(1f)
                        )
                        HairlineVerticalDivider()
                        TelemetryCell(
                            label = "REACH",
                            value = "4 friend hops",
                            subValue = "Multi-hop relay",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HairlineHorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth().height(74.dp)) {
                        TelemetryCell(
                            label = "YOUR LOCATION",
                            value = if (gpsFix.hasRealFix) "GPS Ready" else "Locating...",
                            subValue = if (gpsFix.hasRealFix) "±${gpsFix.accuracyMeters.toInt()}m accuracy" else "Turn GPS on",
                            modifier = Modifier.weight(1f)
                        )
                        HairlineVerticalDivider()
                        TelemetryCell(
                            label = "FLIGHT MODE",
                            value = "Supported",
                            subValue = "No SIM Needed",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Nearby Friends Direction List
            LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x22FFFFFF))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("FRIEND", style = PulseTelemetryType.SpecLabel, color = PulseColors.TextSecondary, modifier = Modifier.weight(1.4f))
                        Text("DIRECTION", style = PulseTelemetryType.SpecLabel, color = PulseColors.TextSecondary, modifier = Modifier.weight(0.9f))
                        Text("DISTANCE", style = PulseTelemetryType.SpecLabel, color = PulseColors.TextSecondary, modifier = Modifier.weight(0.8f))
                    }
                    HairlineHorizontalDivider()
                    peers.forEachIndexed { idx, peer ->
                        if (idx > 0) HairlineHorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = peer.fullName,
                                style = PulseTelemetryType.SpecValue,
                                color = PulseColors.TextPrimary,
                                modifier = Modifier.weight(1.4f)
                            )
                            Text(
                                text = if (peer.hasPosition) "${peer.compassBearing} · ${peer.azimuthDeg.roundToInt()}°" else "—",
                                style = PulseTelemetryType.SpecValue,
                                color = PulseColors.IceCyan,
                                modifier = Modifier.weight(0.9f)
                            )
                            Text(
                                text = if (peer.hasPosition) "${peer.distanceMeters.roundToInt()}m away" else "GPS pending",
                                style = PulseTelemetryType.SpecValue,
                                color = PulseColors.TextSecondary,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                }
            }

            // Liquid Glass SOS Hold Button Card
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                borderTopColor = if (isSosArmed) PulseColors.SignalRed else PulseColors.GlassSpecular,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Emergency Alert",
                            style = PulseTelemetryType.TopBarTitle,
                            color = PulseColors.TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(
                                color = if (isSosArmed) PulseColors.SignalRed else PulseColors.TextMuted,
                                size = 6.dp,
                                pulsing = isSosArmed
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSosArmed) "Active" else "Off",
                                style = PulseTelemetryType.Badge,
                                color = statusColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isSosArmed) {
                            "Sending your GPS location to all nearby friends. Tap below to stop."
                        } else {
                            "Press and hold for 1.5 seconds to send your location to all nearby friends."
                        },
                        style = PulseTelemetryType.MetaStrip,
                        color = if (isSosArmed) PulseColors.TextPrimary else PulseColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val btnShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(btnShape)
                            .background(if (isSosArmed) PulseColors.SignalRed else Color(0x33FF453A))
                            .border(
                                1.dp,
                                if (isSosArmed || isHolding) PulseColors.SignalRed else Color(0x66FF453A),
                                btnShape
                            )
                            .pointerInput(isSosArmed) {
                                detectTapGestures(
                                    onTap = {
                                        if (isSosArmed) {
                                            onSetSosArmed(false)
                                            holdProgress = 0f
                                        }
                                    },
                                    onPress = {
                                        if (!isSosArmed) {
                                            isHolding = true
                                            holdProgress = 0f
                                            val job = scope.launch {
                                                val steps = 30
                                                for (i in 1..steps) {
                                                    delay(50)
                                                    holdProgress = i / steps.toFloat()
                                                }
                                                onSetSosArmed(true)
                                                isHolding = false
                                            }
                                            val released = tryAwaitRelease()
                                            if (released && holdProgress < 1f) {
                                                job.cancel()
                                                isHolding = false
                                                holdProgress = 0f
                                            }
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isSosArmed && holdProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(holdProgress)
                                    .align(Alignment.CenterStart)
                                    .background(PulseColors.SignalRed.copy(alpha = 0.85f))
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(
                                color = if (isSosArmed) PulseColors.TextPrimary else PulseColors.SignalRed,
                                size = 7.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSosArmed) "Tap to Stop SOS" else "Hold for SOS (1.5s)",
                                style = PulseTelemetryType.TopBarTitle,
                                color = PulseColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    subValue: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = PulseTelemetryType.SpecLabel, color = PulseColors.TextMuted)
        Text(text = value, style = PulseTelemetryType.SpecValue, color = PulseColors.TextPrimary, maxLines = 1)
        Text(text = subValue, style = PulseTelemetryType.Badge, color = PulseColors.TextSecondary, maxLines = 1)
    }
}
