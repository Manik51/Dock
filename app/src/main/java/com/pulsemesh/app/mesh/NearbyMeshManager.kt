package com.pulsemesh.app.mesh

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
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
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

data class NearbyEndpoint(
    val endpointId: String,
    val displayName: String,
    val isConnected: Boolean = false,
    val authDigits: String? = null
)

data class IncomingMeshPacket(
    val fromEndpointId: String,
    val type: String, // "HELLO", "CHAT", "SOS", "GPS", "VOICE", "BUZZ", "CALL_INVITE", "CALL_END", "RELAY", "ACK", "FILE_RECEIVED"
    val body: String
)

/**
 * Offline BLE + Wi-Fi Direct mesh transport powered by Google Nearby Connections (P2P_CLUSTER).
 * Works with zero SIM card, zero internet, and zero manual Wi-Fi Hotspot.
 */
class NearbyMeshManager(context: Context) {
    companion object {
        private const val SERVICE_ID = "com.pulsemesh.blip.mesh.v1"
        private const val TAG = "DockMesh"
        private const val MAX_FILE_BYTES = 25L * 1024L * 1024L
    }

    private val appContext = context.applicationContext
    private val client: ConnectionsClient = Nearby.getConnectionsClient(appContext)

    @Volatile
    private var localName: String = "Dock User"

    @Volatile
    private var identityName: String = "Dock User"

    private val outgoingRequests = mutableSetOf<String>()
    private val pendingFileNames = mutableMapOf<String, String>()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _endpoints = MutableStateFlow<Map<String, NearbyEndpoint>>(emptyMap())
    val endpoints: StateFlow<Map<String, NearbyEndpoint>> = _endpoints.asStateFlow()

    private val _pendingPairing = MutableStateFlow<NearbyEndpoint?>(null)
    val pendingPairing: StateFlow<NearbyEndpoint?> = _pendingPairing.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<IncomingMeshPacket>(extraBufferCapacity = 64)
    val incomingPackets: SharedFlow<IncomingMeshPacket> = _incomingPackets.asSharedFlow()

    /** Sets the name other Dock phones see during discovery and inside packets. */
    fun setIdentity(profileName: String) {
        val clean = profileName.trim().ifBlank { "Dock User" }
        identityName = clean
        localName = "${clean.take(12)} · Dock"
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val raw = payload.asBytes()?.toString(StandardCharsets.UTF_8) ?: return
                    val parts = raw.split("|", limit = 2)
                    if (parts.size == 2) {
                        if (parts[0] == "MEDIA_META") {
                            pendingFileNames[endpointId] = parts[1].substringBefore("|")
                        } else {
                            _incomingPackets.tryEmit(
                                IncomingMeshPacket(
                                    fromEndpointId = endpointId,
                                    type = parts[0],
                                    body = parts[1]
                                )
                            )
                        }
                    }
                }
                Payload.Type.FILE -> {
                    val fileName = pendingFileNames.remove(endpointId)
                        ?: "file_${System.currentTimeMillis()}"
                    val savedPath = saveIncomingFile(payload, fileName)
                    if (savedPath != null) {
                        _incomingPackets.tryEmit(
                            IncomingMeshPacket(
                                fromEndpointId = endpointId,
                                type = "FILE_RECEIVED",
                                body = "$fileName|$savedPath"
                            )
                        )
                    }
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private fun saveIncomingFile(payload: Payload, fileName: String): String? {
        return runCatching {
            val payloadFile = payload.asFile() ?: return null
            val src = payloadFile.asJavaFile() ?: return null
            val dir = File(appContext.filesDir, "received").apply { mkdirs() }
            val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file" }
            val outFile = File(dir, "${System.currentTimeMillis()}_$safe")
            src.inputStream().use { inp ->
                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
            }
            runCatching { payloadFile.close() }
            outFile.absolutePath
        }.getOrNull()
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
            if (outgoingRequests.contains(endpointId)) {
                // We asked for this connection, so we accept it automatically.
                client.acceptConnection(endpointId, payloadCallback)
            } else {
                _pendingPairing.value = endpoint
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            outgoingRequests.remove(endpointId)
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val existing = _endpoints.value[endpointId] ?: NearbyEndpoint(endpointId, "Dock Peer")
                    _endpoints.value = _endpoints.value + (endpointId to existing.copy(isConnected = true))
                    if (_pendingPairing.value?.endpointId == endpointId) {
                        _pendingPairing.value = null
                    }
                    sendPacket(endpointId, "HELLO", identityName)
                }
                else -> {
                    Log.w(TAG, "Connection failed: ${result.status.statusMessage}")
                    _endpoints.value = _endpoints.value - endpointId
                    if (_pendingPairing.value?.endpointId == endpointId) {
                        _pendingPairing.value = null
                    }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            _endpoints.value = _endpoints.value - endpointId
            outgoingRequests.remove(endpointId)
            pendingFileNames.remove(endpointId)
            if (_pendingPairing.value?.endpointId == endpointId) {
                _pendingPairing.value = null
            }
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            Log.d(TAG, "Endpoint FOUND: $endpointId (${info.endpointName})")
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

        Log.d(TAG, "Starting NearbyMeshManager as '$localName' on $SERVICE_ID")
        client.startAdvertising(localName, SERVICE_ID, connectionLifecycleCallback, advOptions)
            .addOnSuccessListener { Log.d(TAG, "Advertising started") }
            .addOnFailureListener { e -> Log.e(TAG, "Advertising failed: ${e.message}") }

        client.startDiscovery(SERVICE_ID, discoveryCallback, discOptions)
            .addOnSuccessListener {
                Log.d(TAG, "Discovery started")
                _isScanning.value = true
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Discovery failed: ${e.message}")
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
        outgoingRequests.add(endpointId)
        client.requestConnection(localName, endpointId, connectionLifecycleCallback)
            .addOnFailureListener { e ->
                Log.e(TAG, "requestConnection failed: ${e.message}")
                outgoingRequests.remove(endpointId)
            }
    }

    fun acceptPairing(endpointId: String) {
        client.acceptConnection(endpointId, payloadCallback)
        _pendingPairing.value = null
    }

    fun rejectPairing(endpointId: String) {
        client.rejectConnection(endpointId)
        _pendingPairing.value = null
    }

    fun connectedEndpointIds(): List<String> =
        _endpoints.value.values.filter { it.isConnected }.map { it.endpointId }

    fun hasConnectedPeer(): Boolean =
        _endpoints.value.values.any { it.isConnected }

    fun sendPacket(endpointId: String, type: String, body: String): Boolean {
        return runCatching {
            val bytes = "$type|$body".toByteArray(StandardCharsets.UTF_8)
            client.sendPayload(endpointId, Payload.fromBytes(bytes))
            true
        }.getOrDefault(false)
    }

    fun broadcastPacket(type: String, body: String) {
        val ids = connectedEndpointIds()
        if (ids.isEmpty()) return
        ids.forEach { id ->
            runCatching {
                val bytes = "$type|$body".toByteArray(StandardCharsets.UTF_8)
                client.sendPayload(id, Payload.fromBytes(bytes))
            }
        }
    }

    /**
     * Sends an offline Image, Audio, or Video file (max 25 MB) directly over Wi-Fi Direct.
     * Returns false when no friend is connected or the file is too large.
     */
    fun sendMediaFile(pfd: ParcelFileDescriptor, fileName: String, sizeBytes: Long): Boolean {
        if (sizeBytes <= 0L || sizeBytes > MAX_FILE_BYTES) return false
        val target = connectedEndpointIds().firstOrNull() ?: return false
        return runCatching {
            val meta = "MEDIA_META|$fileName|$sizeBytes".toByteArray(StandardCharsets.UTF_8)
            client.sendPayload(target, Payload.fromBytes(meta))
            client.sendPayload(target, Payload.fromFile(pfd))
            true
        }.getOrDefault(false)
    }

    fun stopMesh() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        _isScanning.value = false
        _endpoints.value = emptyMap()
        _pendingPairing.value = null
        outgoingRequests.clear()
        pendingFileNames.clear()
    }
}
