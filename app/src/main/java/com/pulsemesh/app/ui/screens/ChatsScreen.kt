package com.pulsemesh.app.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.model.CampfireRoom
import androidx.compose.ui.platform.LocalContext
import com.pulsemesh.app.model.ChatMessage
import com.pulsemesh.app.model.ChatThread
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.model.MockMeshData
import com.pulsemesh.app.ui.components.HairlineWaveform
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.PulseIcons
import com.pulsemesh.app.ui.components.PulseTopBar
import com.pulsemesh.app.ui.components.SegmentedSwitch
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseMotion
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class ChatsSubTab(val label: String) {
    CHATS("Messages"),
    ROOMS("Voice Rooms")
}

@Composable
fun ChatsScreen(
    threads: List<ChatThread>,
    rooms: List<CampfireRoom>,
    peers: List<MeshPeer>,
    activeThreadId: String?,
    onOpenThread: (String?) -> Unit,
    onSendMessage: (threadId: String, text: String) -> Unit,
    onSendVoiceNote: (threadId: String, file: java.io.File, durationSec: Int) -> Unit,
    onToggleJoinRoom: (roomId: String) -> Unit,
    onCallPeer: (MeshPeer) -> Unit,
    onBuzzPeer: (MeshPeer) -> Unit,
    onOpenSettings: () -> Unit,
    onFindFriends: () -> Unit = {},
    onNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableStateOf(ChatsSubTab.CHATS) }
    val activeThread = threads.firstOrNull { it.peerId == activeThreadId }

    AnimatedContent(
        targetState = activeThread,
        transitionSpec = {
            if (targetState != null) {
                (scaleIn(initialScale = 0.84f, animationSpec = PulseMotion.mechanicalSpring()) +
                    slideInVertically(PulseMotion.mechanicalSpring()) { it / 5 } +
                    fadeIn(PulseMotion.mechanicalTween(200)))
                    .togetherWith(
                        scaleOut(targetScale = 0.92f, animationSpec = PulseMotion.mechanicalTween(180)) +
                            fadeOut(PulseMotion.mechanicalTween(160))
                    )
            } else {
                (scaleIn(initialScale = 0.92f, animationSpec = PulseMotion.mechanicalSpring()) +
                    fadeIn(PulseMotion.mechanicalTween(200)))
                    .togetherWith(
                        scaleOut(targetScale = 0.84f, animationSpec = PulseMotion.mechanicalTween(180)) +
                            slideOutHorizontally(PulseMotion.mechanicalTween(180)) { it / 4 } +
                            fadeOut(PulseMotion.mechanicalTween(150))
                    )
            }
        },
        label = "chatNav",
        modifier = modifier.fillMaxSize()
    ) { thread ->
        if (thread == null) {
            Column(modifier = Modifier.fillMaxSize()) {
                PulseTopBar(
                    title = "Messages",
                    onOpenSettings = onOpenSettings
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    SegmentedSwitch(
                        options = ChatsSubTab.entries,
                        selected = subTab,
                        onSelect = { subTab = it },
                        labelFor = { it.label },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (subTab == ChatsSubTab.CHATS) {
                    if (threads.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassCard(
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(PulseColors.IceCyan.copy(alpha = 0.16f))
                                            .border(1.dp, PulseColors.IceCyan.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PulseIcons.ChatBubbleIcon(tint = PulseColors.IceCyan, size = 24.dp)
                                    }
                                    Text(
                                        text = "No Offline Chats Yet",
                                        style = PulseTypography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Pair with a nearby friend over Bluetooth or Wi-Fi Direct to chat, call, and share files up to 25 MB without SIM or internet.",
                                        style = PulseTypography.bodyMedium,
                                        color = PulseColors.TextSecondary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    TactileButton(
                                        text = "Scan Nearby Friends",
                                        onClick = onFindFriends,
                                        height = 44.dp,
                                        backgroundColor = PulseColors.IceCyan,
                                        pressedBackgroundColor = Color(0xFF0066CC),
                                        contentColor = Color.White,
                                        borderColor = PulseColors.IceCyan,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(threads, key = { it.peerId }) { item ->
                                ThreadRow(
                                    thread = item,
                                    onClick = { onOpenThread(item.peerId) }
                                )
                            }
                        }
                    }
                } else {
                    CampfireRoomsList(
                        rooms = rooms,
                        onToggleJoin = onToggleJoinRoom
                    )
                }
            }
        } else {
            val peer = peers.firstOrNull { it.fullName == thread.peerName || it.id == thread.peerId } ?: MeshPeer(
                id = thread.peerId,
                callsign = thread.callsign,
                fullName = thread.peerName,
                distanceMeters = 0f,
                rssiDbm = -50,
                azimuthDeg = 0f,
                compassBearing = "N",
                hopCount = 1,
                relayVia = null,
                latencyMs = 20,
                keyFingerprint = "OFFLINE"
            )
            ConversationView(
                thread = thread,
                peer = peer,
                onBack = { onOpenThread(null) },
                onCall = { onCallPeer(peer) },
                onBuzz = { onBuzzPeer(peer) },
                onSendMessage = { text -> onSendMessage(thread.peerId, text) },
                onSendVoiceNote = { file, dur -> onSendVoiceNote(thread.peerId, file, dur) },
                onNotice = onNotice
            )
        }
    }
}

@Composable
private fun ThreadRow(
    thread: ChatThread,
    onClick: () -> Unit
) {
    val friendlyBadge = when (thread.hopBadge) {
        "DIRECT" -> "Direct"
        "VIA RD" -> "Via Rahul"
        "GROUP" -> "Group"
        else -> thread.hopBadge
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x2438BDF8))
                        .border(1.dp, PulseColors.Hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = thread.callsign,
                        style = PulseTelemetryType.TopBarTitle,
                        color = PulseColors.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = thread.peerName,
                            style = PulseTypography.titleMedium,
                            color = PulseColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0x18FFFFFF), RoundedCornerShape(8.dp))
                                .border(1.dp, PulseColors.HairlineSubtle, RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = friendlyBadge,
                                style = PulseTelemetryType.Badge,
                                color = PulseColors.TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = thread.lastPreview,
                        style = PulseTypography.bodyMedium,
                        color = PulseColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = thread.timestamp,
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.TextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (thread.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .background(PulseColors.IceCyan, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = thread.unreadCount.toString(),
                            style = PulseTelemetryType.Badge,
                            color = PulseColors.ObsidianBg
                        )
                    }
                } else if (thread.ackLabel != null) {
                    Text(
                        text = "Delivered",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CampfireRoomsList(
    rooms: List<CampfireRoom>,
    onToggleJoin: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LiquidGlassCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Group Voice Rooms  ·  Talk live with nearby friends",
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        items(rooms, key = { it.id }) { room ->
            LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(
                                color = if (room.isJoined) PulseColors.SignalRed else PulseColors.SignalGreen,
                                size = 6.dp,
                                pulsing = room.isJoined
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = room.name,
                                style = PulseTypography.titleMedium,
                                color = PulseColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${room.participantCount} friends inside" +
                                (room.activeSpeaker?.let { " · $it speaking" } ?: ""),
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HairlineWaveform(
                            amplitudes = room.meterLevels,
                            progress = if (room.activeSpeaker != null) 0.65f else 0.1f,
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(18.dp),
                            activeColor = if (room.isJoined) PulseColors.SignalRed else PulseColors.IceCyan,
                            inactiveColor = PulseColors.TextMuted
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    TactileButton(
                        text = if (room.isJoined) "Leave" else "Join",
                        onClick = { onToggleJoin(room.id) },
                        height = 36.dp,
                        backgroundColor = if (room.isJoined) Color(0x38FF453A) else PulseColors.GraphiteElevated,
                        borderColor = if (room.isJoined) PulseColors.SignalRed else PulseColors.GlassSpecular,
                        leadingDotColor = if (room.isJoined) PulseColors.SignalRed else null
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationView(
    thread: ChatThread,
    peer: MeshPeer,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onBuzz: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendVoiceNote: (java.io.File, Int) -> Unit,
    onNotice: (String) -> Unit = {}
) {
    var draft by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var showAttachTray by remember { mutableStateOf(false) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }

    val listState = rememberLazyListState()
    val context = LocalContext.current
    val audioEngine = com.pulsemesh.app.service.BlipForegroundService.audioEngine

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var fileName = "attachment"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst()) {
                    if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: "attachment"
                    if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx)
                }
            }
            val maxBytes = 25L * 1024L * 1024L
            if (sizeBytes > maxBytes) {
                onNotice("File too large ($fileName > 25 MB limit)")
            } else if (sizeBytes <= 0L) {
                onNotice("Could not read file size")
            } else {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                val sent = if (pfd != null) {
                    com.pulsemesh.app.service.BlipForegroundService.meshManager
                        ?.sendMediaFile(pfd, fileName, sizeBytes) == true
                } else false
                if (sent) {
                    val mb = String.format(java.util.Locale.US, "%.1f MB", sizeBytes / (1024f * 1024f))
                    onSendMessage("[FILE] $fileName ($mb)")
                } else {
                    onNotice("File not sent. Connect a nearby friend first.")
                }
            }
        }
    }

    LaunchedEffect(thread.messages.size) {
        if (thread.messages.isNotEmpty()) {
            listState.animateScrollToItem(thread.messages.size)
        }
    }

    LaunchedEffect(playingMessageId) {
        val id = playingMessageId
        val msg = thread.messages.firstOrNull { it.id == id }
        if (id != null && msg != null) {
            val dur = (msg.voiceDurationSec ?: 1).coerceAtLeast(1)
            playbackProgress = 0f
            val path = msg.voiceFilePath
            if (path != null) {
                val file = java.io.File(path)
                if (file.exists()) {
                    audioEngine?.playAudioFile(file)
                } else {
                    onNotice("Voice file is missing on this phone")
                    playingMessageId = null
                    return@LaunchedEffect
                }
            }
            while (playingMessageId == id && playbackProgress < 1f) {
                delay(100)
                playbackProgress += 0.1f / dur
            }
            audioEngine?.stopPlayback()
            if (playingMessageId == id) playingMessageId = null
            playbackProgress = 0f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Floating Liquid Glass Conversation Header
        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x1EFFFFFF))
                            .border(1.dp, PulseColors.Hairline, CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        PulseIcons.BackArrowIcon(tint = PulseColors.TextPrimary, size = 16.dp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = thread.peerName,
                            style = PulseTypography.titleMedium,
                            color = PulseColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(color = PulseColors.SignalGreen, size = 5.dp, pulsing = true)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (peer.hasPosition) "${peer.distanceMeters.roundToInt()}m away · Private" else "Direct · Private",
                                style = PulseTelemetryType.Badge,
                                color = PulseColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TactileButton(text = "Call", onClick = onCall, height = 34.dp)
                    TactileButton(text = "Ring", onClick = onBuzz, height = 34.dp)
                }
            }
        }

        // Messages list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Private & Encrypted  ·  Works without Internet",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.TextSecondary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            items(thread.messages, key = { it.id }) { msg ->
                AnimatedVisibility(
                    visible = true,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 2 } + scaleIn(
                        initialScale = 0.78f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) + fadeIn(tween(180))
                ) {
                    MessageBubble(
                        message = msg,
                        isPlaying = playingMessageId == msg.id,
                        playProgress = if (playingMessageId == msg.id) playbackProgress else 0f,
                        onTogglePlay = {
                            audioEngine?.stopPlayback()
                            playingMessageId = if (playingMessageId == msg.id) null else msg.id
                        }
                    )
                }
            }
        }

        // Attach Tray (All Files <= 25MB + Send Live Location)
        AnimatedVisibility(
            visible = showAttachTray,
            enter = slideInVertically(PulseMotion.mechanicalSpring()) { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileButton(
                        text = "Attach File (<=25MB)",
                        onClick = {
                            showAttachTray = false
                            mediaPicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f),
                        height = 38.dp
                    )
                    TactileButton(
                        text = "Live Location",
                        onClick = {
                            showAttachTray = false
                            val fix = com.pulsemesh.app.service.BlipForegroundService.gpsTracker?.fix?.value
                            if (fix != null && fix.hasRealFix) {
                                onSendMessage("[LIVE GPS] ${fix.formattedCoords()}")
                            } else {
                                onNotice("GPS location not ready yet")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        height = 38.dp,
                        backgroundColor = PulseColors.IceCyan,
                        contentColor = Color.White
                    )
                }
            }
        }

        // Floating Liquid Glass Composer
        LiquidGlassCard(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Plus button -> toggles Attach File (PDF/DOCX/Media <=25MB) & Live Location
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (showAttachTray) PulseColors.IceCyan else Color(0x22FFFFFF))
                        .border(1.dp, PulseColors.Hairline, CircleShape)
                        .clickable { showAttachTray = !showAttachTray },
                    contentAlignment = Alignment.Center
                ) {
                    PulseIcons.PlusIcon(tint = Color.White, size = 16.dp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(Color(0x55060911), RoundedCornerShape(16.dp))
                        .border(1.dp, PulseColors.Hairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = if (isRecording) "Recording voice note..." else "Message...",
                            style = PulseTypography.bodyMedium,
                            color = if (isRecording) PulseColors.SignalRed else PulseColors.TextMuted
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = PulseTypography.bodyMedium.copy(color = PulseColors.TextPrimary),
                        cursorBrush = SolidColor(PulseColors.IceCyan),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val trimmed = draft.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendMessage(trimmed)
                                    draft = ""
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Hold-to-record voice note button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isRecording) Color(0x44FF453A) else Color(0x22FFFFFF))
                        .border(
                            1.dp,
                            if (isRecording) PulseColors.SignalRed else PulseColors.Hairline,
                            CircleShape
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    val audio = com.pulsemesh.app.service.BlipForegroundService.audioEngine
                                    val started = audio?.startVoiceNoteRecording() == true
                                    if (started) {
                                        isRecording = true
                                        tryAwaitRelease()
                                        isRecording = false
                                        val result = audio?.stopVoiceNoteRecording()
                                        if (result != null) {
                                            val (file, dur) = result
                                            onSendVoiceNote(file, dur)
                                        } else {
                                            onNotice("Voice note too short")
                                        }
                                    } else {
                                        onNotice("Microphone not available")
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    StatusDot(
                        color = PulseColors.SignalRed,
                        size = if (isRecording) 11.dp else 8.dp
                    )
                }

                TactileButton(
                    text = "Send",
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed)
                            draft = ""
                        }
                    },
                    height = 40.dp,
                    backgroundColor = PulseColors.IceCyan,
                    pressedBackgroundColor = PulseColors.IceCyan.copy(alpha = 0.8f),
                    contentColor = PulseColors.ObsidianBg,
                    borderColor = PulseColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(peerName: String) {
    val infinite = rememberInfiniteTransition(label = "typingDots")
    val dot1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 140, easing = LinearEasing), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 280, easing = LinearEasing), RepeatMode.Reverse),
        label = "d3"
    )

    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
        LiquidGlassCard(shape = RoundedCornerShape(18.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.offset(y = dot1.dp).size(6.dp).clip(CircleShape).background(PulseColors.IceCyan))
                Box(modifier = Modifier.offset(y = dot2.dp).size(6.dp).clip(CircleShape).background(PulseColors.AmbientIndigo))
                Box(modifier = Modifier.offset(y = dot3.dp).size(6.dp).clip(CircleShape).background(Color.White))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${peerName.split(" ").first()} typing...",
                    style = PulseTelemetryType.Badge,
                    color = PulseColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isPlaying: Boolean,
    playProgress: Float,
    onTogglePlay: () -> Unit
) {
    val isOutgoing = message.senderId == MockMeshData.ownCallsign
    val bubbleShape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
    ) {
        LiquidGlassCard(
            shape = bubbleShape,
            containerColor = if (isOutgoing) Color(0x4438BDF8) else PulseColors.GraphitePanel,
            borderTopColor = if (isOutgoing) Color(0x6638BDF8) else PulseColors.GlassSpecular,
            modifier = Modifier.widthIn(max = 285.dp)
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.voiceDurationSec != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .border(1.dp, PulseColors.Hairline, CircleShape)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            PulseIcons.PlayPauseIcon(isPlaying = isPlaying, tint = PulseColors.TextPrimary, size = 14.dp)
                        }
                        HairlineWaveform(
                            amplitudes = message.voiceWaveform,
                            progress = if (isPlaying) playProgress else 0.35f,
                            modifier = Modifier
                                .width(130.dp)
                                .height(24.dp),
                            activeColor = PulseColors.IceCyan,
                            inactiveColor = PulseColors.TextMuted
                        )
                        Text(
                            text = "0:${message.voiceDurationSec.toString().padStart(2, '0')}",
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextSecondary
                        )
                    }
                } else {
                    Text(
                        text = message.text.orEmpty(),
                        style = PulseTypography.bodyLarge,
                        color = PulseColors.TextPrimary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isOutgoing) "${message.timestamp} · ${message.deliveryState}" else message.timestamp,
            style = PulseTelemetryType.Badge,
            color = PulseColors.TextMuted
        )
    }
}
