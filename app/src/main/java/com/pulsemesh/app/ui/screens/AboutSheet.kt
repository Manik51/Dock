package com.pulsemesh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.ui.components.HairlineHorizontalDivider
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    creatorName: String = "Manik Shil",
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xD8202232),
        contentColor = PulseColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PulseColors.GlassSpecular, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "About Dock",
                    style = PulseTypography.headlineMedium,
                    color = Color.White
                )
                TactileButton(text = "Close", onClick = onDismiss, height = 34.dp)
            }
            HairlineHorizontalDivider()

            LiquidGlassCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "THE MISSION BEHIND DOCK",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.IceCyan
                    )
                    Text(
                        text = "When Every Tower Falls Silent, Your Voice Still Connects.",
                        style = PulseTypography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Natural disasters never send an invitation. In seconds, floods, cyclones, and earthquakes can wipe out mobile towers, power grids, and the internet — leaving families stranded in silence when every single second counts.",
                        style = PulseTypography.bodyMedium,
                        color = PulseColors.TextSecondary
                    )
                    Text(
                        text = "In today's world, communication is the greatest weapon for survival. A single voice message, a shared GPS pin, or an SOS alert can save a life, guide a rescue team, or reunite a family.",
                        style = PulseTypography.bodyMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Dock was built not as just another chat app, but as an unbreakable human lifeline — turning every nearby phone into a bridge of hope with zero SIM card, zero internet, and even in Flight Mode.",
                        style = PulseTypography.bodyMedium,
                        color = PulseColors.AmbientIndigo
                    )
                }
            }

            // 2x2 Core Pillars
            LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "BUILT FOR REAL EMERGENCIES",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.TextMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillarBadge("Zero-SIM Voice", Modifier.weight(1f))
                        PillarBadge("Multi-Hop Relay", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillarBadge("Offline GPS & Map", Modifier.weight(1f))
                        PillarBadge("5% Battery SOS", Modifier.weight(1f))
                    }
                }
            }

            // Developer Card
            LiquidGlassCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(PulseColors.IceCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "MS",
                            style = PulseTypography.titleMedium,
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "DESIGNED & DEVELOPED BY",
                            style = PulseTelemetryType.Badge,
                            color = PulseColors.TextMuted
                        )
                        Text(
                            text = creatorName,
                            style = PulseTypography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Creator of Dock · Built for Humanity & Survival",
                            style = PulseTelemetryType.Badge,
                            color = PulseColors.AmbientIndigo
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PillarBadge(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = PulseTelemetryType.Badge, color = Color.White)
    }
}
