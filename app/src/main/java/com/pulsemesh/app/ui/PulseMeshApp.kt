package com.pulsemesh.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.pulsemesh.app.location.GeoMath
import com.pulsemesh.app.location.GpsFix
import kotlinx.coroutines.isActive
import com.pulsemesh.app.model.CampfireRoom
import com.pulsemesh.app.model.ChatMessage
import com.pulsemesh.app.model.ChatThread
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.model.MockMeshData
import com.pulsemesh.app.data.UserProfile
import com.pulsemesh.app.service.BlipForegroundService
import com.pulsemesh.app.ui.components.LiquidGlassBackdrop
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.MeshPermissionGate
import com.pulsemesh.app.ui.components.PulseBottomNav
import com.pulsemesh.app.ui.components.PulseIcons
import com.pulsemesh.app.ui.components.PulseTab
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.screens.AboutSheet
import com.pulsemesh.app.ui.screens.ChatsScreen
import com.pulsemesh.app.ui.screens.DropInConsentMode
import com.pulsemesh.app.ui.screens.FriendsScreen
import com.pulsemesh.app.ui.screens.MapScreen
import com.pulsemesh.app.ui.screens.RadarScreen
import com.pulsemesh.app.ui.screens.SettingsSheet
import com.pulsemesh.app.ui.screens.SosScreen
import com.pulsemesh.app.ui.screens.VoiceCallOverlay
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseMeshTheme
import com.pulsemesh.app.ui.theme.PulseMotion
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import kotlinx.coroutines.delay

@Composable
fun PulseMeshApp() {
    val context = LocalContext.current
    var meshStarted by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("dock_prefs", Context.MODE_PRIVATE) }
    // Shared engines are created in MainActivity before this screen composes.
    val meshManager = BlipForegroundService.meshManager
    val gpsTracker = BlipForegroundService.gpsTracker
    val relayRouter = BlipForegroundService.relayRouter
    val audioEngine = BlipForegroundService.audioEngine
    val localStore = BlipForegroundService.localStore
    val pendingNearby by (meshManager?.pendingPairing?.collectAsState() ?: remember { mutableStateOf(null) })
    val endpointsMap by (meshManager?.endpoints?.collectAsState() ?: remember { mutableStateOf(emptyMap()) })
    val gpsFix by (gpsTracker?.fix?.collectAsState() ?: remember { mutableStateOf(GpsFix()) })

    var selectedTab by remember { mutableStateOf(PulseTab.MAP) }
    var peerLocations by remember { mutableStateOf<Map<String, Pair<Double, Double>>>(emptyMap()) }
    var peerNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val peers = remember(endpointsMap, peerLocations, peerNames, gpsFix) {
        endpointsMap.values.filter { it.isConnected }.map { ep ->
            val loc = peerLocations[ep.endpointId]
            val dist = if (loc != null && gpsFix.hasRealFix) {
                GeoMath.distanceMeters(gpsFix.latitude, gpsFix.longitude, loc.first, loc.second)
            } else 0f
            val bearing = if (loc != null && gpsFix.hasRealFix) {
                GeoMath.bearingDeg(gpsFix.latitude, gpsFix.longitude, loc.first, loc.second)
            } else 0f
            val displayName = peerNames[ep.endpointId] ?: ep.displayName
            MeshPeer(
                id = ep.endpointId,
                callsign = displayName.take(2).uppercase(),
                fullName = displayName,
                distanceMeters = dist,
                rssiDbm = -52,
                azimuthDeg = bearing,
                compassBearing = GeoMath.compassLabel(bearing),
                hopCount = 1,
                relayVia = null,
                latencyMs = 0,
                latitude = loc?.first ?: gpsFix.latitude,
                longitude = loc?.second ?: gpsFix.longitude,
                keyFingerprint = ep.authDigits ?: "VERIFIED",
                hasPosition = loc != null
            )
        }
    }
    var selectedPeerId by remember { mutableStateOf<String?>(null) }

    var threads by remember {
        mutableStateOf(
            (localStore?.loadAllThreadMessages() ?: emptyMap()).map { (name, msgs) ->
                val last = msgs.lastOrNull()
                ChatThread(
                    peerId = name,
                    peerName = name,
                    callsign = name.take(2).uppercase(),
                    hopBadge = "DIRECT",
                    lastPreview = last?.text
                        ?: last?.voiceDurationSec?.let { "Voice note (0:${it.toString().padStart(2, '0')})" }
                        ?: "",
                    timestamp = last?.timestamp ?: "",
                    unreadCount = 0,
                    ackLabel = null,
                    messages = msgs
                )
            }
        )
    }
    var activeThreadId by remember { mutableStateOf<String?>(null) }
    var groupVoiceJoined by remember { mutableStateOf(false) }
    var groupMembers by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var groupTick by remember { mutableStateOf(0L) }

    var activeCallPeer by remember { mutableStateOf<MeshPeer?>(null) }
    var isDropInCall by remember { mutableStateOf(false) }

    var isSosArmed by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    var showLogin by remember { mutableStateOf(false) }
    var showWaveMenu by remember { mutableStateOf(false) }
    var showNameDrop by remember { mutableStateOf(false) }
    var telemetryToast by remember { mutableStateOf<String?>(null) }
    var userProfile by remember {
        mutableStateOf(localStore?.loadProfile() ?: UserProfile())
    }
    var friendRequests by remember { mutableStateOf(MockMeshData.initialFriendRequests) }
    var dropInMode by remember {
        mutableStateOf(
            if (prefs.getBoolean("drop_in_allow", false)) DropInConsentMode.ALLOW
            else DropInConsentMode.QUIET
        )
    }
    var pendingQrNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var qrRequestedEndpoints by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Real nearby group voice channel shared over connected peers
    val rooms = remember(groupVoiceJoined, groupMembers, groupTick) {
        val activeCount = groupMembers.count { System.currentTimeMillis() - it.value < 16_000L }
        listOf(
            CampfireRoom(
                id = "group_nearby",
                name = "Nearby Voice Channel",
                channel = "ALL",
                participantCount = activeCount + if (groupVoiceJoined) 1 else 0,
                hopRadius = 1,
                isJoined = groupVoiceJoined,
                activeSpeaker = null,
                meterLevels = MockMeshData.sampleWaveform
            )
        )
    }

    fun nowTime(): String =
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())

    fun toast(msg: String) {
        telemetryToast = msg
    }

    fun nameFor(endpointId: String): String =
        peerNames[endpointId]
            ?: endpointsMap[endpointId]?.displayName?.removeSuffix(" · Dock")?.removeSuffix(" · BLIP")
            ?: "Dock Friend"

    fun openThreadFor(name: String) {
        if (threads.none { it.peerId == name }) {
            threads = threads + ChatThread(
                peerId = name,
                peerName = name,
                callsign = name.take(2).uppercase(),
                hopBadge = "DIRECT",
                lastPreview = "Connected offline",
                timestamp = nowTime(),
                unreadCount = 0,
                ackLabel = null,
                messages = emptyList()
            )
        }
        activeThreadId = name
        selectedTab = PulseTab.CHATS
    }

    fun appendIncoming(name: String, msg: ChatMessage) {
        val isOpen = selectedTab == PulseTab.CHATS && activeThreadId == name
        val preview = msg.text
            ?: msg.voiceDurationSec?.let { "Voice note (0:${it.toString().padStart(2, '0')})" }
            ?: "[File]"
        val existing = threads.firstOrNull { it.peerId == name }
        threads = if (existing != null) {
            if (existing.messages.any { it.id == msg.id }) threads
            else threads.map { t ->
                if (t.peerId == name) t.copy(
                    lastPreview = preview,
                    timestamp = msg.timestamp,
                    unreadCount = if (isOpen) 0 else t.unreadCount + 1,
                    messages = t.messages + msg
                ) else t
            }
        } else {
            threads + ChatThread(
                peerId = name,
                peerName = name,
                callsign = name.take(2).uppercase(),
                hopBadge = "DIRECT",
                lastPreview = preview,
                timestamp = msg.timestamp,
                unreadCount = if (isOpen) 0 else 1,
                ackLabel = null,
                messages = listOf(msg)
            )
        }
    }

    fun sendChatMessage(threadId: String, text: String) {
        val connected = meshManager?.hasConnectedPeer() == true
        val router = relayRouter
        val env = router?.createEnvelope("CHAT", userProfile.name.ifBlank { "Dock User" }, text, ttl = 4)
        val msg = ChatMessage(
            id = env?.id ?: "msg_${System.currentTimeMillis()}",
            senderId = MockMeshData.ownCallsign,
            text = text,
            timestamp = nowTime(),
            deliveryState = if (env != null && connected) "Sending..." else "Not sent · No friend connected"
        )
        localStore?.saveMessage(threadId, msg)
        if (env != null && router != null && connected) {
            meshManager?.broadcastPacket("RELAY", router.encode(env))
        } else {
            toast("No friend connected. Pair a nearby device first.")
        }
        threads = threads.map { t ->
            if (t.peerId == threadId) t.copy(
                lastPreview = text,
                timestamp = msg.timestamp,
                ackLabel = if (connected) "ACK" else null,
                messages = t.messages + msg
            ) else t
        }
    }

    fun sendVoiceNoteFile(threadId: String, file: java.io.File, durationSec: Int) {
        val connected = meshManager?.hasConnectedPeer() == true
        val msg = ChatMessage(
            id = "vn_${System.currentTimeMillis()}",
            senderId = MockMeshData.ownCallsign,
            voiceDurationSec = durationSec,
            voiceWaveform = MockMeshData.sampleWaveform,
            timestamp = nowTime(),
            deliveryState = if (connected) "Sending..." else "Not sent · No friend connected",
            voiceFilePath = file.absolutePath
        )
        localStore?.saveMessage(threadId, msg)
        threads = threads.map { t ->
            if (t.peerId == threadId) t.copy(
                lastPreview = "Voice note (0:${durationSec.toString().padStart(2, '0')})",
                timestamp = msg.timestamp,
                ackLabel = if (connected) "ACK" else null,
                messages = t.messages + msg
            ) else t
        }
        if (!connected) {
            toast("No friend connected. Voice note saved on this phone only.")
            return
        }
        val pfd = runCatching {
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        }.getOrNull()
        if (pfd != null) {
            val fileName = "voice_note_${durationSec}s_${System.currentTimeMillis()}.wav"
            val sent = meshManager?.sendMediaFile(pfd, fileName, file.length()) ?: false
            if (!sent) runCatching { pfd.close() }
        }
    }

    fun startCall(peer: MeshPeer, dropIn: Boolean) {
        if (activeCallPeer != null) return
        if (groupVoiceJoined) groupVoiceJoined = false
        isDropInCall = dropIn
        activeCallPeer = peer
        meshManager?.sendPacket(peer.id, "CALL_INVITE", userProfile.name.ifBlank { "Dock User" })
    }

    fun endCall() {
        activeCallPeer?.let {
            meshManager?.sendPacket(it.id, "CALL_END", userProfile.name.ifBlank { "Dock User" })
        }
        activeCallPeer = null
    }

    LaunchedEffect(Unit) {
        delay(2400)
        showSplash = false
        if (!userProfile.isLocked) {
            showLogin = true
        }
    }

    LaunchedEffect(meshStarted) {
        if (meshStarted) {
            gpsTracker?.start()
            meshManager?.setIdentity(userProfile.name)
        }
    }

    // Share live GPS with connected peers every 3 seconds
    LaunchedEffect(meshStarted) {
        if (!meshStarted) return@LaunchedEffect
        while (isActive) {
            val fix = gpsTracker?.fix?.value
            if (fix != null && fix.hasRealFix && meshManager?.hasConnectedPeer() == true) {
                meshManager?.broadcastPacket(
                    "GPS",
                    "${fix.latitude}|${fix.longitude}|${userProfile.name.ifBlank { "Dock User" }}"
                )
            }
            delay(3000)
        }
    }

    // Keep the group member list fresh
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            val now = System.currentTimeMillis()
            groupMembers = groupMembers.filterValues { now - it < 16_000L }
            groupTick = now
        }
    }

    // Join / leave the nearby group voice channel
    LaunchedEffect(groupVoiceJoined) {
        val myName = userProfile.name.ifBlank { "Dock User" }
        if (!groupVoiceJoined) return@LaunchedEffect
        audioEngine?.activeCall = true
        audioEngine?.loudspeakerAllowed = true
        audioEngine?.setSpeakerphone(true)
        audioEngine?.startTransmitting(this) { b64 ->
            meshManager?.broadcastPacket("VOICE", b64)
        }
        try {
            while (isActive) {
                meshManager?.broadcastPacket("ROOM_JOIN", myName)
                delay(5000)
            }
        } finally {
            audioEngine?.stopTransmitting()
            audioEngine?.exitCallAudio()
            meshManager?.broadcastPacket("ROOM_LEAVE", myName)
        }
    }

    // Auto pair with a friend whose QR code was scanned
    LaunchedEffect(endpointsMap, pendingQrNames) {
        if (pendingQrNames.isEmpty()) return@LaunchedEffect
        endpointsMap.values.forEach { ep ->
            if (!ep.isConnected && ep.endpointId !in qrRequestedEndpoints) {
                val matched = pendingQrNames.any { n -> ep.displayName.contains(n, ignoreCase = true) }
                if (matched) {
                    qrRequestedEndpoints = qrRequestedEndpoints + ep.endpointId
                    meshManager?.requestPair(ep.endpointId)
                    toast("Pairing with ${ep.displayName}...")
                }
            }
        }
    }

    // Receive real mesh packets from connected and relayed peers
    LaunchedEffect(meshStarted) {
        if (!meshStarted) return@LaunchedEffect
        meshManager?.incomingPackets?.collect { pkt ->
            when (pkt.type) {
                "HELLO" -> {
                    val n = pkt.body.split("|").firstOrNull()?.trim().orEmpty()
                    if (n.isNotEmpty()) peerNames = peerNames + (pkt.fromEndpointId to n)
                }
                "GPS" -> {
                    val parts = pkt.body.split("|")
                    val lat = parts.getOrNull(0)?.toDoubleOrNull()
                    val lng = parts.getOrNull(1)?.toDoubleOrNull()
                    if (lat != null && lng != null) {
                        peerLocations = peerLocations + (pkt.fromEndpointId to (lat to lng))
                        val n = parts.getOrNull(2)?.trim().orEmpty()
                        if (n.isNotEmpty()) peerNames = peerNames + (pkt.fromEndpointId to n)
                    }
                }
                "ACK" -> {
                    val envId = pkt.body.trim()
                    localStore?.markDelivered(envId)
                    threads = threads.map { t ->
                        t.copy(messages = t.messages.map { m ->
                            if (m.id == envId) m.copy(deliveryState = "Delivered") else m
                        })
                    }
                }
                "BUZZ" -> {
                    val from = pkt.body.ifBlank { nameFor(pkt.fromEndpointId) }
                    vibrateDevice(context)
                    toast("$from is ringing you")
                }
                "CALL_INVITE" -> {
                    if (activeCallPeer == null) {
                        val fromName = pkt.body.ifBlank { nameFor(pkt.fromEndpointId) }
                        val ep = peers.firstOrNull { it.id == pkt.fromEndpointId } ?: MeshPeer(
                            id = pkt.fromEndpointId,
                            callsign = fromName.take(2).uppercase(),
                            fullName = fromName,
                            distanceMeters = 0f,
                            rssiDbm = -52,
                            azimuthDeg = 0f,
                            compassBearing = "N",
                            hopCount = 1,
                            relayVia = null,
                            latencyMs = 0,
                            keyFingerprint = "VERIFIED"
                        )
                        activeCallPeer = ep
                        isDropInCall = true
                        toast("Incoming walkie call from $fromName")
                    }
                }
                "CALL_END" -> {
                    if (activeCallPeer?.id == pkt.fromEndpointId) activeCallPeer = null
                }
                "ROOM_JOIN" -> {
                    val member = pkt.body.trim()
                    if (member.isNotEmpty() && member != userProfile.name) {
                        groupMembers = groupMembers + (member to System.currentTimeMillis())
                    }
                }
                "ROOM_LEAVE" -> {
                    val member = pkt.body.trim()
                    if (member.isNotEmpty()) groupMembers = groupMembers - member
                }
                "FILE_RECEIVED" -> {
                    val parts = pkt.body.split("|", limit = 2)
                    val fileName = parts.getOrNull(0) ?: "file"
                    val path = parts.getOrNull(1)
                    if (fileName.startsWith("voice_note_") && path != null) {
                        val dur = fileName.removePrefix("voice_note_").substringBefore("s").toIntOrNull() ?: 1
                        val sender = nameFor(pkt.fromEndpointId)
                        val msg = ChatMessage(
                            id = "v_${System.nanoTime()}",
                            senderId = sender,
                            voiceDurationSec = dur,
                            voiceWaveform = MockMeshData.sampleWaveform,
                            timestamp = nowTime(),
                            deliveryState = "Received",
                            voiceFilePath = path
                        )
                        localStore?.saveMessage(sender, msg)
                        appendIncoming(sender, msg)
                        toast("Voice note from $sender")
                    } else {
                        toast("File received: $fileName")
                    }
                }
                "RELAY" -> {
                    val router = relayRouter ?: return@collect
                    val processed = router.shouldProcessAndRelay(pkt.body) ?: return@collect
                    val env = processed.first
                    val nextHop = processed.second
                    if (nextHop != null && meshManager?.hasConnectedPeer() == true) {
                        meshManager?.broadcastPacket("RELAY", router.encode(nextHop))
                    }
                    if (env.type == "CHAT" || env.type == "SOS") {
                        val senderName = env.senderName.ifBlank { nameFor(pkt.fromEndpointId) }
                        val incoming = ChatMessage(
                            id = env.id,
                            senderId = senderName,
                            text = if (env.type == "SOS") "[SOS] ${env.payload}" else env.payload,
                            timestamp = nowTime(),
                            deliveryState = "Received"
                        )
                        localStore?.saveMessage(senderName, incoming)
                        appendIncoming(senderName, incoming)
                        meshManager?.broadcastPacket("ACK", env.id)
                        if (env.type == "SOS") {
                            vibrateDevice(context)
                            toast("SOS from $senderName: ${env.payload}")
                        }
                    }
                }
            }
        }
    }

    // Listen for BLE Proximity Bump events (>= -42 dBm) to trigger NameDrop automatically
    LaunchedEffect(meshStarted) {
        if (meshStarted) {
            BlipForegroundService.bumpDetector?.bumpEvents?.collect {
                showNameDrop = true
            }
        }
    }

    // SOS loop: broadcast live coordinates every 10 seconds while armed
    LaunchedEffect(isSosArmed) {
        if (!isSosArmed) return@LaunchedEffect
        while (isActive) {
            val fix = gpsTracker?.fix?.value
            val loc = if (fix != null && fix.hasRealFix) {
                String.format(
                    java.util.Locale.US,
                    "%.5f,%.5f (±%dm)",
                    fix.latitude,
                    fix.longitude,
                    fix.accuracyMeters.toInt()
                )
            } else "location not ready"
            val router = relayRouter
            val env = router?.createEnvelope(
                "SOS",
                userProfile.name.ifBlank { "Dock User" },
                "SOS! I need help. My location: $loc",
                ttl = 4
            )
            if (env != null && router != null && meshManager?.hasConnectedPeer() == true) {
                meshManager?.broadcastPacket("RELAY", router.encode(env))
            }
            delay(10_000)
        }
    }

    LaunchedEffect(telemetryToast) {
        if (telemetryToast != null) {
            delay(2400)
            telemetryToast = null
        }
    }

    val unreadCount = threads.sumOf { it.unreadCount }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseColors.ObsidianBg)
    ) {
        LiquidGlassBackdrop(isSosArmed = isSosArmed)

        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        (slideInHorizontally(PulseMotion.mechanicalSpring()) { if (forward) it / 3 else -it / 3 } +
                            scaleIn(initialScale = 0.90f, animationSpec = PulseMotion.mechanicalSpring()) +
                            fadeIn(PulseMotion.mechanicalTween(220)))
                            .togetherWith(
                                slideOutHorizontally(PulseMotion.mechanicalTween(200)) { if (forward) -it / 4 else it / 4 } +
                                    scaleOut(targetScale = 0.94f, animationSpec = PulseMotion.mechanicalTween(200)) +
                                    fadeOut(PulseMotion.mechanicalTween(160))
                            )
                    },
                    label = "tabTransition"
                ) { tab ->
                    when (tab) {
                        PulseTab.MAP -> MapScreen(
                            peers = peers,
                            selectedPeerId = selectedPeerId,
                            gpsFix = gpsFix,
                            onSelectPeer = { selectedPeerId = it.id },
                            onCallPeer = { peer -> startCall(peer, false) },
                            onMessagePeer = { peer ->
                                selectedPeerId = peer.id
                                openThreadFor(peer.fullName)
                            },
                            onOpenSettings = { showSettings = true },
                            onOpenMenu = { showWaveMenu = true },
                            onOpenNameDrop = { showNameDrop = true }
                        )

                        PulseTab.RADAR -> FriendsScreen(
                            peers = peers,
                            discoveredEndpoints = endpointsMap.values.toList(),
                            friendRequests = friendRequests,
                            dropInMode = dropInMode,
                            onChangeDropInMode = {
                                dropInMode = it
                                audioEngine?.loudspeakerAllowed = (it == DropInConsentMode.ALLOW)
                                prefs.edit().putBoolean("drop_in_allow", it == DropInConsentMode.ALLOW).apply()
                            },
                            onAcceptRequest = { reqId ->
                                friendRequests = friendRequests.filterNot { it.id == reqId }
                                toast("Friend added safely")
                            },
                            onRejectRequest = { reqId ->
                                friendRequests = friendRequests.filterNot { it.id == reqId }
                                toast("Request declined")
                            },
                            onPairEndpoint = { epId ->
                                meshManager?.requestPair(epId)
                                toast("Pairing request sent...")
                            },
                            onOpenNameDrop = { showNameDrop = true },
                            onCallPeer = { peer -> startCall(peer, false) },
                            onMessagePeer = { peer -> openThreadFor(peer.fullName) },
                            onOpenSettings = { showSettings = true }
                        )

                        PulseTab.CHATS -> ChatsScreen(
                            threads = threads,
                            rooms = rooms,
                            peers = peers,
                            activeThreadId = activeThreadId,
                            onOpenThread = { threadId ->
                                activeThreadId = threadId
                                if (threadId != null) {
                                    threads = threads.map {
                                        if (it.peerId == threadId) it.copy(unreadCount = 0) else it
                                    }
                                }
                            },
                            onSendMessage = { threadId, text -> sendChatMessage(threadId, text) },
                            onSendVoiceNote = { threadId, file, durationSec ->
                                sendVoiceNoteFile(threadId, file, durationSec)
                            },
                            onToggleJoinRoom = { _ ->
                                if (activeCallPeer != null) {
                                    toast("End the active call first")
                                } else {
                                    groupVoiceJoined = !groupVoiceJoined
                                    toast(if (groupVoiceJoined) "Joined Nearby Voice Channel" else "Left voice channel")
                                }
                            },
                            onCallPeer = { peer ->
                                val target = peers.firstOrNull { it.fullName == peer.fullName || it.id == peer.id } ?: peer
                                startCall(target, false)
                            },
                            onBuzzPeer = { peer ->
                                meshManager?.broadcastPacket("BUZZ", userProfile.name.ifBlank { "Dock User" })
                                toast("Ringing ${peer.fullName}...")
                            },
                            onOpenSettings = { showSettings = true },
                            onFindFriends = { selectedTab = PulseTab.RADAR },
                            onNotice = { toast(it) }
                        )

                        PulseTab.SOS -> SosScreen(
                            peers = peers,
                            isSosArmed = isSosArmed,
                            onSetSosArmed = { armed ->
                                isSosArmed = armed
                                toast(
                                    if (armed) "SOS Active - Sending your location to nearby friends"
                                    else "SOS Stopped"
                                )
                            },
                            onOpenSettings = { showSettings = true },
                            gpsFix = gpsFix
                        )
                    }
                }
            }

            // Hide bottom bar when inside an active conversation for focused instrument layout
            if (!(selectedTab == PulseTab.CHATS && activeThreadId != null)) {
                PulseBottomNav(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    unreadChatsCount = unreadCount,
                    isSosArmed = isSosArmed
                )
            }
        }

        // Full-Screen Live Offline Voice Call Overlay
        AnimatedVisibility(
            visible = activeCallPeer != null,
            enter = slideInVertically(PulseMotion.mechanicalTween(240)) { it } + fadeIn(PulseMotion.mechanicalTween(180)),
            exit = slideOutVertically(PulseMotion.mechanicalTween(220)) { it } + fadeOut(PulseMotion.mechanicalTween(160))
        ) {
            activeCallPeer?.let { peer ->
                VoiceCallOverlay(
                    peer = peer,
                    isDropIn = isDropInCall,
                    onEndCall = { endCall() }
                )
            }
        }

        // Settings & Mutual Handshake Sheet
        if (showSettings) {
            SettingsSheet(
                userProfile = userProfile,
                friendRequests = friendRequests,
                dropInMode = dropInMode,
                onChangeDropInMode = {
                    dropInMode = it
                    audioEngine?.loudspeakerAllowed = (it == DropInConsentMode.ALLOW)
                    prefs.edit().putBoolean("drop_in_allow", it == DropInConsentMode.ALLOW).apply()
                },
                onAcceptRequest = { reqId ->
                    friendRequests = friendRequests.filterNot { it.id == reqId }
                    telemetryToast = "Friend added safely"
                },
                onRejectRequest = { reqId ->
                    friendRequests = friendRequests.filterNot { it.id == reqId }
                    telemetryToast = "Request declined"
                },
                onUpdatePhotoUri = { uriStr ->
                    val updated = userProfile.copy(photoUri = uriStr)
                    userProfile = updated
                    localStore?.saveProfile(updated)
                    telemetryToast = "Profile photo updated"
                },
                onQrScanned = { scanned ->
                    val parts = scanned.split("|")
                    val scannedName = if (parts.size >= 2 && parts[0] == "DOCK") parts[1].trim() else scanned.trim()
                    if (scannedName.isNotEmpty()) {
                        pendingQrNames = (pendingQrNames + scannedName).distinct()
                        telemetryToast = "Friend QR scanned: $scannedName · keep phones close to pair"
                    } else {
                        telemetryToast = "Unknown QR code"
                    }
                    showSettings = false
                    selectedTab = PulseTab.RADAR
                    meshManager?.restartScan()
                },
                onSimulateQrScan = {},
                onDismiss = { showSettings = false }
            )
        }

        // Video 2: Liquid Wave Full-Screen Menu Reveal
        LiquidWaveMenuOverlay(
            visible = showWaveMenu,
            onClose = { showWaveMenu = false },
            onSelectTab = { tab ->
                selectedTab = tab
                showWaveMenu = false
            },
            onOpenSettings = {
                showWaveMenu = false
                showSettings = true
            },
            onOpenAbout = {
                showWaveMenu = false
                showAbout = true
            }
        )

        if (showAbout) {
            AboutSheet(
                creatorName = "Manik Shil",
                onDismiss = { showAbout = false }
            )
        }

        // Video 4: NameDrop Starfield Pairing Overlay (triggered manually or by real Nearby discovery)
        AnimatedVisibility(
            visible = showNameDrop || pendingNearby != null,
            enter = fadeIn(PulseMotion.mechanicalTween(220)),
            exit = fadeOut(PulseMotion.mechanicalTween(180))
        ) {
            val activeCandidate = pendingNearby ?: endpointsMap.values.firstOrNull { !it.isConnected }
            NameDropPairingOverlay(
                nearbyPeer = activeCandidate,
                onAccept = {
                    if (pendingNearby != null) {
                        meshManager?.acceptPairing(pendingNearby!!.endpointId)
                        telemetryToast = "Friend added & Offline Map synced"
                    } else if (activeCandidate != null) {
                        meshManager?.requestPair(activeCandidate.endpointId)
                        telemetryToast = "Pairing request sent to ${activeCandidate.displayName}"
                    }
                    showNameDrop = false
                },
                onDecline = {
                    pendingNearby?.let { meshManager?.rejectPairing(it.endpointId) }
                    showNameDrop = false
                },
                onOpenFriends = {
                    showNameDrop = false
                    selectedTab = PulseTab.RADAR
                }
            )
        }

        // Phase 2 Runtime Permission Gate -> starts BlipForegroundService automatically
        if (!showSplash && !showLogin) {
            MeshPermissionGate(
                onPermissionsGranted = {
                    if (!meshStarted) {
                        meshStarted = true
                        BlipForegroundService.start(context)
                    }
                }
            )
        }

        // Animated Login / Profile Setup Page after Splash
        AnimatedVisibility(
            visible = !showSplash && showLogin,
            enter = fadeIn(PulseMotion.mechanicalTween(320)) + slideInVertically { it / 8 },
            exit = fadeOut(PulseMotion.mechanicalTween(260))
        ) {
            DockLoginOverlay(
                initialProfile = userProfile,
                onComplete = { saved ->
                    userProfile = saved
                    localStore?.saveProfile(saved)
                    meshManager?.setIdentity(saved.name)
                    if (meshStarted) meshManager?.restartScan()
                    showLogin = false
                }
            )
        }

        // Animated Walkie Buddy Splash Screen (Blinks, Smiles, Winks)
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(PulseMotion.mechanicalTween(320)) + scaleOut(targetScale = 1.08f)
        ) {
            DockSplashOverlay()
        }

        // Floating Liquid Glass toast
        AnimatedVisibility(
            visible = telemetryToast != null,
            enter = fadeIn(PulseMotion.mechanicalTween(160)),
            exit = fadeOut(PulseMotion.mechanicalTween(160)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp, start = 16.dp, end = 16.dp)
        ) {
            telemetryToast?.let { msg ->
                LiquidGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    borderTopColor = PulseColors.IceCyan,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        StatusDot(color = PulseColors.IceCyan, size = 6.dp, pulsing = true)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockSplashOverlay() {
    var phase by remember { mutableStateOf(0) } // 0: open, 1: blink, 2: smile, 3: wink
    LaunchedEffect(Unit) {
        delay(450); phase = 1 // blink
        delay(220); phase = 0 // open
        delay(350); phase = 2 // big smile
        delay(450); phase = 3 // wink
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF141B2E), Color(0xFF0A0C12), Color(0xFF06070A))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Antenna + Amber Bobble
                    drawLine(
                        Color(0xFFFF5A36),
                        Offset(w * 0.36f, h * 0.14f),
                        Offset(w * 0.36f, h * 0.34f),
                        strokeWidth = 10.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    drawCircle(Color(0xFFFFB800), radius = 7.dp.toPx(), center = Offset(w * 0.36f, h * 0.12f))
                    // Walkie Buddy Squircle Body
                    drawRoundRect(
                        color = Color(0xFFFF5A36),
                        topLeft = Offset(w * 0.16f, h * 0.26f),
                        size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.68f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx(), 24.dp.toPx())
                    )
                    // Left Eye (always open, blinks at phase 1)
                    if (phase == 1) {
                        drawLine(Color.White, Offset(w * 0.31f, h * 0.52f), Offset(w * 0.45f, h * 0.52f), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                    } else {
                        drawCircle(Color.White, radius = 9.5.dp.toPx(), center = Offset(w * 0.38f, h * 0.52f))
                        drawCircle(Color(0xFF18181F), radius = 4.dp.toPx(), center = Offset(w * 0.40f, h * 0.53f))
                    }
                    // Right Eye (blinks at phase 1, winks at phase 3)
                    if (phase == 1 || phase == 3) {
                        drawLine(Color.White, Offset(w * 0.55f, h * 0.52f), Offset(w * 0.69f, h * 0.52f), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                    } else {
                        drawCircle(Color.White, radius = 9.5.dp.toPx(), center = Offset(w * 0.62f, h * 0.52f))
                        drawCircle(Color(0xFF18181F), radius = 4.dp.toPx(), center = Offset(w * 0.64f, h * 0.53f))
                    }
                    // Smile (curves up at phase 2 & 3)
                    if (phase >= 2) {
                        drawArc(
                            color = Color(0xFF18181F),
                            startAngle = 15f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(w * 0.34f, h * 0.62f),
                            size = androidx.compose.ui.geometry.Size(w * 0.32f, h * 0.18f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )
                    } else {
                        drawLine(Color(0xFF18181F), Offset(w * 0.38f, h * 0.72f), Offset(w * 0.62f, h * 0.72f), 5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Dock",
                style = com.pulsemesh.app.ui.theme.PulseTypography.displayLarge,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Zero-Network Lifeline · Manik Shil",
                style = PulseTelemetryType.Badge,
                color = PulseColors.TextSecondary
            )
        }
    }
}

@Composable
private fun DockLoginOverlay(
    initialProfile: UserProfile,
    onComplete: (UserProfile) -> Unit
) {
    var name by remember { mutableStateOf(initialProfile.name) }
    var age by remember { mutableStateOf(initialProfile.age) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("CREATE YOUR PROFILE", style = PulseTelemetryType.Badge, color = PulseColors.IceCyan)
                Text("Welcome to Dock", style = com.pulsemesh.app.ui.theme.PulseTypography.headlineMedium, color = Color.White)
                Text(
                    "Name and age are set once and locked permanently. You can change your profile picture anytime.",
                    style = com.pulsemesh.app.ui.theme.PulseTypography.bodyMedium,
                    color = PulseColors.TextSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        textStyle = com.pulsemesh.app.ui.theme.PulseTypography.bodyLarge.copy(color = Color.White),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (name.isEmpty()) {
                        Text(
                            "Your name",
                            style = com.pulsemesh.app.ui.theme.PulseTypography.bodyLarge,
                            color = PulseColors.TextMuted
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = age,
                        onValueChange = { input -> age = input.filter { it.isDigit() }.take(3) },
                        textStyle = com.pulsemesh.app.ui.theme.PulseTypography.bodyLarge.copy(color = Color.White),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (age.isEmpty()) {
                        Text(
                            "Age",
                            style = com.pulsemesh.app.ui.theme.PulseTypography.bodyLarge,
                            color = PulseColors.TextMuted
                        )
                    }
                }
                TactileButton(
                    text = "Continue to Dock",
                    onClick = {
                        onComplete(
                            initialProfile.copy(
                                name = name.trim(),
                                age = age.trim(),
                                isLocked = true
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    backgroundColor = PulseColors.IceCyan,
                    contentColor = Color.White,
                    enabled = name.isNotBlank() && age.isNotBlank()
                )
            }
        }
    }
}

@Composable
private fun LiquidWaveMenuOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    onSelectTab: (PulseTab) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val revealProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = PulseMotion.mechanicalSpring(),
        label = "waveReveal"
    )
    if (revealProgress <= 0.01f && !visible) return

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 1.1f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xF025273D), Color(0xF2161724), Color(0xF512121A)),
                    center = Offset(size.width * 0.5f, size.height * 0.3f),
                    radius = maxR
                ),
                radius = maxR * revealProgress,
                center = Offset(36.dp.toPx(), 48.dp.toPx())
            )
        }
        if (revealProgress > 0.45f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0x1EFFFFFF))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(14.dp)) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = Color.White,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height),
                                strokeWidth = stroke,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(size.width, 0f),
                                end = Offset(0f, size.height),
                                strokeWidth = stroke,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    listOf(
                        "Live Offline Map" to { onSelectTab(PulseTab.MAP) },
                        "Nearby Friends" to { onSelectTab(PulseTab.RADAR) },
                        "Chats & Voice Rooms" to { onSelectTab(PulseTab.CHATS) },
                        "Emergency SOS" to { onSelectTab(PulseTab.SOS) },
                        "Profile, QR & Battery" to onOpenSettings,
                        "About Dock" to onOpenAbout
                    ).forEach { (label, action) ->
                        Text(
                            text = label,
                            style = com.pulsemesh.app.ui.theme.PulseTypography.headlineMedium,
                            color = Color.White,
                            modifier = Modifier.clickable { action() }
                        )
                    }
                }
                Text(
                    text = "Dock · Zero SIM · Offline",
                    style = PulseTelemetryType.Badge,
                    color = PulseColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun NameDropPairingOverlay(
    nearbyPeer: com.pulsemesh.app.mesh.NearbyEndpoint?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenFriends: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "starfield")
    val starPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "starPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030406))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Warm golden-blue top-edge waterfall aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x99FBBF24),
                        Color(0x6638BDF8),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, 0f),
                    radius = size.width * 0.72f
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.5f, 0f)
            )

            // Dense upward-converging starfield particles
            for (i in 0 until 72) {
                val xFrac = ((i * 19 + 7) % 100) / 100f
                val offset = (starPhase + (i * 0.13f)) % 1f
                val y = size.height * (0.85f - offset * 0.85f)
                val alpha = kotlin.math.sin(offset * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
                val radius = if (i % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    radius = radius,
                    center = Offset(size.width * xFrac, y)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 44.dp)
            ) {
                Text(
                    text = if (nearbyPeer != null) "NEARBY DOCK DEVICE" else "SCANNING NEARBY",
                    style = PulseTelemetryType.Badge,
                    color = Color(0xFFFDE68A)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = nearbyPeer?.displayName ?: "No Nearby Friend Yet",
                    style = com.pulsemesh.app.ui.theme.PulseTypography.displayLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (nearbyPeer != null) {
                        "ID: ${nearbyPeer.endpointId} · ${nearbyPeer.authDigits ?: "READY TO PAIR"}"
                    } else {
                        "Keep Bluetooth & Wi-Fi ON on both phones"
                    },
                    style = PulseTelemetryType.MetaStrip,
                    color = PulseColors.TextSecondary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TactileButton(
                        text = if (nearbyPeer != null) "Decline" else "Close",
                        onClick = onDecline,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        backgroundColor = Color(0x28FFFFFF),
                        contentColor = Color.White
                    )
                    TactileButton(
                        text = if (nearbyPeer != null) "Accept & Pair" else "Open Friends",
                        onClick = if (nearbyPeer != null) onAccept else onOpenFriends,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        backgroundColor = Color.White,
                        pressedBackgroundColor = Color(0xFFE2E8F0),
                        contentColor = Color(0xFF090A0F),
                        borderColor = Color.White
                    )
                }
                Text(
                    text = "Accepting shares your Public Key & Offline Map",
                    style = PulseTelemetryType.Badge,
                    color = PulseColors.TextSecondary
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090B, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewMapScreen() {
    PulseMeshTheme {
        MapScreen(
            peers = emptyList(),
            selectedPeerId = null,
            gpsFix = com.pulsemesh.app.location.GpsFix(),
            onSelectPeer = {},
            onCallPeer = {},
            onMessagePeer = {},
            onOpenSettings = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090B, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewRadarScreen() {
    PulseMeshTheme { RadarScreen(MockMeshData.peers, "rd", {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090B, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewChatsScreen() {
    PulseMeshTheme { ChatsScreen(MockMeshData.initialThreads, MockMeshData.initialRooms, MockMeshData.peers, "rd", {}, {_,_->}, {_,_,_->}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090B, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewVoiceCallOverlay() {
    PulseMeshTheme {
        VoiceCallOverlay(
            MeshPeer("p1", "RD", "Rahul Das", 38f, -52, 114f, "SE", 1, null, 18, keyFingerprint = "4B19"),
            false,
            {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090B, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewSosScreen() {
    PulseMeshTheme { SosScreen(MockMeshData.peers, false, {}, {}, gpsFix = GpsFix()) }
}

private fun vibrateDevice(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            @Suppress("DEPRECATION")
            v?.vibrate(300)
        }
    } catch (_: Exception) {
    }
}
