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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.service.BlipForegroundService
import com.pulsemesh.app.ui.components.HairlineWaveform
import com.pulsemesh.app.ui.components.LiquidGlassBackdrop
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun VoiceCallOverlay(
    peer: MeshPeer,
    isDropIn: Boolean,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val audio = BlipForegroundService.audioEngine
    val mesh = BlipForegroundService.meshManager

    var elapsedSec by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(true) }
    var liveLevels by remember { mutableStateOf(List(36) { 0.12f }) }

    val infinite = rememberInfiniteTransition(label = "callAura")
    val auraPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    // Real offline call audio: capture the mic, stream VOICE frames to connected peers
    // and play the frames they send back. Everything stops when the call closes.
    DisposableEffect(peer.id) {
        audio?.activeCall = true
        audio?.isMuted = false
        audio?.loudspeakerAllowed = true
        audio?.setSpeakerphone(true)
        audio?.startTransmitting(scope) { b64 ->
            mesh?.broadcastPacket("VOICE", b64)
        }
        onDispose {
            audio?.stopTransmitting()
            audio?.exitCallAudio()
        }
    }

    LaunchedEffect(isMuted) {
        audio?.isMuted = isMuted
    }

    LaunchedEffect(isSpeaker) {
        audio?.setSpeakerphone(isSpeaker)
    }

    LaunchedEffect(peer.id) {
        while (true) {
            delay(1000)
            elapsedSec += 1
        }
    }

    // Live waveform driven by the real microphone loudness
    LaunchedEffect(isMuted) {
        while (true) {
            delay(90)
            val level = if (isMuted) {
                0.08f
            } else {
                (0.12f + (audio?.lastLevel ?: 0f) * 0.82f).coerceIn(0.1f, 0.95f)
            }
            liveLevels = liveLevels.drop(1) + level
        }
    }

    val mins = (elapsedSec / 60).toString().padStart(2, '0')
    val secs = (elapsedSec % 60).toString().padStart(2, '0')

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Floating Glass Call Header
            LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDropIn) "Walkie-Talkie" else "Offline Voice Call",
                        style = PulseTelemetryType.TopBarTitle,
                        color = PulseColors.TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color(0x2830D158), RoundedCornerShape(10.dp))
                            .border(1.dp, PulseColors.SignalGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        StatusDot(color = PulseColors.SignalGreen, size = 6.dp, pulsing = true)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mesh?.hasConnectedPeer() == true) "Connected" else "Waiting",
                            style = PulseTelemetryType.Badge,
                            color = PulseColors.TextPrimary
                        )
                    }
                }
            }

            // Center Caller Aura + Timer + Live Waveform
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (isMuted) PulseColors.TextMuted else PulseColors.IceCyan).copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            ),
                            radius = (size.minDimension / 2f) * auraPulse
                        )
                    }
                    LiquidGlassCard(
                        shape = CircleShape,
                        modifier = Modifier.size(84.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = peer.callsign,
                                style = PulseTypography.headlineMedium,
                                color = PulseColors.TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = peer.fullName,
                    style = PulseTypography.displayLarge,
                    color = PulseColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$mins:$secs",
                    style = PulseTelemetryType.CallTimer,
                    color = PulseColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (peer.hasPosition) {
                        "${peer.distanceMeters.roundToInt()}m away · Direct connection"
                    } else {
                        "Direct connection · GPS pending"
                    },
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.IceCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Offline Audio  ·  Direct device link",
                    style = PulseTelemetryType.Badge,
                    color = PulseColors.TextSecondary
                )

                Spacer(modifier = Modifier.height(28.dp))

                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HairlineWaveform(
                            amplitudes = liveLevels,
                            progress = if (isMuted) 0f else 0.72f,
                            modifier = Modifier.fillMaxSize(),
                            activeColor = PulseColors.IceCyan,
                            inactiveColor = PulseColors.TextMuted,
                            markerRedAtTip = !isMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isMuted) "Microphone Muted" else "Speaking Live",
                    style = PulseTelemetryType.Badge,
                    color = if (isMuted) PulseColors.TextMuted else PulseColors.SignalRed
                )
            }

            // Bottom Liquid Glass Controls Dock
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TactileButton(
                            text = if (isMuted) "Muted" else "Mute",
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.weight(1f),
                            height = 50.dp,
                            backgroundColor = if (isMuted) Color(0x44FF453A) else PulseColors.GraphiteElevated,
                            borderColor = if (isMuted) PulseColors.SignalRed else PulseColors.GlassSpecular,
                            leadingDotColor = if (isMuted) PulseColors.SignalRed else null
                        )
                        TactileButton(
                            text = if (isSpeaker) "Speaker On" else "Speaker",
                            onClick = { isSpeaker = !isSpeaker },
                            modifier = Modifier.weight(1f),
                            height = 50.dp,
                            backgroundColor = if (isSpeaker) Color(0x3838BDF8) else PulseColors.GraphiteElevated,
                            borderColor = if (isSpeaker) PulseColors.IceCyan else PulseColors.GlassSpecular,
                            leadingDotColor = if (isSpeaker) PulseColors.SignalGreen else null
                        )
                        TactileButton(
                            text = "End",
                            onClick = onEndCall,
                            modifier = Modifier.weight(1f),
                            height = 50.dp,
                            backgroundColor = PulseColors.SignalRed,
                            pressedBackgroundColor = PulseColors.SignalRed.copy(alpha = 0.85f),
                            contentColor = PulseColors.TextPrimary,
                            borderColor = Color(0x88FFFFFF)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No Internet or SIM Needed",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.TextMuted
                    )
                }
            }
        }
    }
}
