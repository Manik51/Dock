package com.pulsemesh.app.model

import androidx.compose.runtime.Immutable

@Immutable
data class MeshPeer(
    val id: String,
    val callsign: String,
    val fullName: String,
    val distanceMeters: Float,
    val rssiDbm: Int,
    val azimuthDeg: Float,
    val compassBearing: String,
    val hopCount: Int,
    val relayVia: String?,
    val latencyMs: Int,
    val mapX: Float = 0.5f,
    val mapY: Float = 0.5f,
    val latitude: Double = 22.8336,
    val longitude: Double = 88.6341,
    val keyFingerprint: String,
    val isOnline: Boolean = true,
    val hasPosition: Boolean = false
)

@Immutable
data class ChatMessage(
    val id: String,
    val senderId: String, // "YOU" or peer id
    val text: String? = null,
    val voiceDurationSec: Int? = null,
    val voiceWaveform: List<Float> = emptyList(),
    val timestamp: String,
    val deliveryState: String, // e.g. "Delivered", "Sending...", "Received"
    val voiceFilePath: String? = null
)

@Immutable
data class ChatThread(
    val peerId: String,
    val peerName: String,
    val callsign: String,
    val hopBadge: String, // "DIRECT", "VIA RD", "GROUP"
    val lastPreview: String,
    val timestamp: String,
    val unreadCount: Int,
    val ackLabel: String?,
    val messages: List<ChatMessage>
)

@Immutable
data class CampfireRoom(
    val id: String,
    val name: String,
    val channel: String,
    val participantCount: Int,
    val hopRadius: Int,
    val isJoined: Boolean,
    val activeSpeaker: String?,
    val meterLevels: List<Float>
)

@Immutable
data class FriendRequest(
    val id: String,
    val fullName: String,
    val callsign: String,
    val fingerprint: String,
    val distanceMeters: Int
)

object MockMeshData {
    val ownCallsign = "YOU"
    val ownFingerprint = "X25519 · 9F4A:C812:03E7:B9D1"
    val ownGpsCoords = "22.8336° N, 88.6341° E"
    val ownGpsAccuracy = "±3.2M · 3D FIX"

    val peers: List<MeshPeer> = emptyList()

    val sampleWaveform = listOf(
        0.18f, 0.35f, 0.62f, 0.88f, 0.45f, 0.29f, 0.74f, 0.95f, 0.66f, 0.40f,
        0.22f, 0.58f, 0.81f, 0.52f, 0.31f, 0.69f, 0.90f, 0.48f, 0.25f, 0.37f,
        0.60f, 0.77f, 0.44f, 0.20f, 0.55f, 0.83f, 0.39f, 0.16f
    )

    val initialThreads: List<ChatThread> = emptyList()

    val initialRooms: List<CampfireRoom> = emptyList()

    val initialFriendRequests: List<FriendRequest> = emptyList()
}
