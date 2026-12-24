package com.pulsemesh.app.mesh

import android.content.Context
import android.os.Build
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets

data class NearbyEndpoint(
    val endpointId: String,
    val displayName: String,
    val isConnected: Boolean = false,
    val authDigits: String? = null
)

data class IncomingMeshPacket(
    val fromEndpointId: String,
    val type: String, // "CHAT", "SOS", "GPS", "VOICE_SHOUT"
    val body: String
)

/**
 * Offline BLE + Wi-Fi Direct mesh transport powered by Google Nearby Connections (P2P_CLUSTER).
 * Works with zero SIM card, zero internet, and zero manual Wi-Fi Hotspot.
 */
class NearbyMeshManager(context: Context) {
    companion object {
        private const val SERVICE_ID = "com.pulsemesh.blip.mesh.v1"
    }

    private val client: ConnectionsClient = Nearby.getConnectionsClient(context)
    private val localName: String = "${Build.MODEL.take(12)} · BLIP"

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _endpoints = MutableStateFlow<Map<String, NearbyEndpoint>>(emptyMap())
    val endpoints: StateFlow<Map<String, NearbyEndpoint>> = _endpoints.asStateFlow()

    private val _pendingPairing = MutableStateFlow<NearbyEndpoint?>(null)
    val pendingPairing: StateFlow<NearbyEndpoint?> = _pendingPairing.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<IncomingMeshPacket>(extraBufferCapacity = 32)
    val incomingPackets: SharedFlow<IncomingMeshPacket> = _incomingPackets.asSharedFlow()

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val raw = payload.asBytes()?.toString(StandardCharsets.UTF_8) ?: return
                    val parts = raw.split("|", limit = 2)
                    if (parts.size == 2) {
                        _incomingPackets.tryEmit(
                            IncomingMeshPacket(
                                fromEndpointId = endpointId,
                                type = parts[0],
                                body = parts[1]
                            )
                        )
                    }
                }
                Payload.Type.FILE -> {
                    _incomingPackets.tryEmit(
                        IncomingMeshPacket(
                            fromEndpointId = endpointId,
                            type = "FILE_RECEIVED",
                            body = "Offline file received"
                        )
                    )
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val endpoint = NearbyEndpoint(
                endpointId = endpointId,
                displayName = info.endpointName,
                isConnected = false,
                authDigits = info.authenticationDigits
            )
            _endpoints.value = _endpoints.value + (endpointId to endpoint)
            _pendingPairing.value = endpoint
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val existing = _endpoints.value[endpointId] ?: NearbyEndpoint(endpointId, "BLIP Peer")
                    _endpoints.value = _endpoints.value + (endpointId to existing.copy(isConnected = true))
                    if (_pendingPairing.value?.endpointId == endpointId) {
                        _pendingPairing.value = null
                    }
                }
                else -> {
                    _endpoints.value = _endpoints.value - endpointId
                    if (_pendingPairing.value?.endpointId == endpointId) {
                        _pendingPairing.value = null
                    }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            _endpoints.value = _endpoints.value - endpointId
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            android.util.Log.d("DockMesh", "Endpoint FOUND: $endpointId (${info.endpointName})")
            if (!_endpoints.value.containsKey(endpointId)) {
                _endpoints.value = _endpoints.value + (
                    endpointId to NearbyEndpoint(endpointId = endpointId, displayName = info.endpointName)
                )
            }
        }

        override fun onEndpointLost(endpointId: String) {
            val existing = _endpoints.value[endpointId]
            if (existing?.isConnected == false) {
                _endpoints.value = _endpoints.value - endpointId
            }
        }
    }

    fun startMesh() {
        if (_isScanning.value) return
        val advOptions = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        val discOptions = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()

        android.util.Log.d("DockMesh", "Starting NearbyMeshManager as '$localName' on $SERVICE_ID")
        client.startAdvertising(localName, SERVICE_ID, connectionLifecycleCallback, advOptions)
            .addOnSuccessListener { android.util.Log.d("DockMesh", "Advertising started") }
            .addOnFailureListener { e -> android.util.Log.e("DockMesh", "Advertising failed: ${e.message}") }

        client.startDiscovery(SERVICE_ID, discoveryCallback, discOptions)
            .addOnSuccessListener {
                android.util.Log.d("DockMesh", "Discovery started")
                _isScanning.value = true
            }
            .addOnFailureListener { e ->
                android.util.Log.e("DockMesh", "Discovery failed: ${e.message}")
                _isScanning.value = false
            }
    }

    fun restartScan() {
        client.stopAdvertising()
        client.stopDiscovery()
        _isScanning.value = false
        startMesh()
    }

    fun requestPair(endpointId: String) {
        client.requestConnection(localName, endpointId, connectionLifecycleCallback)
    }

    fun acceptPairing(endpointId: String) {
        client.acceptConnection(endpointId, payloadCallback)
        _pendingPairing.value = null
    }

    fun rejectPairing(endpointId: String) {
        client.rejectConnection(endpointId)
        _pendingPairing.value = null
    }

    fun broadcastPacket(type: String, body: String) {
        val connectedIds = _endpoints.value.values.filter { it.isConnected }.map { it.endpointId }
        if (connectedIds.isEmpty()) return
        val bytes = "$type|$body".toByteArray(StandardCharsets.UTF_8)
        client.sendPayload(connectedIds, Payload.fromBytes(bytes))
    }

    /**
     * Sends an offline Image, Audio, or Video file (max 25 MB) directly over Wi-Fi Direct.
     */
    fun sendMediaFile(pfd: android.os.ParcelFileDescriptor, fileName: String, sizeBytes: Long): Boolean {
        val maxBytes = 25L * 1024L * 1024L
        if (sizeBytes <= 0L || sizeBytes > maxBytes) return false
        val connectedIds = _endpoints.value.values.filter { it.isConnected }.map { it.endpointId }
        if (connectedIds.isEmpty()) return true // Queued / local UI preview when no peer connected yet
        broadcastPacket("MEDIA_META", "$fileName|$sizeBytes")
        client.sendPayload(connectedIds, Payload.fromFile(pfd))
        return true
    }

    fun stopMesh() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        _isScanning.value = false
        _endpoints.value = emptyMap()
        _pendingPairing.value = null
    }
}
