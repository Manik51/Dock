package com.pulsemesh.app.mesh

import java.util.UUID

data class RelayEnvelope(
    val id: String,
    val type: String, // "CHAT", "SOS", "GPS", "VOICE"
    val senderName: String,
    val ttl: Int,
    val payload: String
)

/**
 * Multi-hop TTL-limited mesh relay router with UUID deduplication ring buffer
 * and Store-and-Forward Mule Queue for out-of-range delivery.
 */
class MeshRelayRouter(private val maxCacheSize: Int = 512) {

    private val seenIds = ArrayDeque<String>(maxCacheSize)
    private val seenSet = HashSet<String>(maxCacheSize)
    private val muleQueue = mutableListOf<RelayEnvelope>()

    @Synchronized
    fun createEnvelope(type: String, senderName: String, payload: String, ttl: Int = 4): RelayEnvelope {
        val env = RelayEnvelope(
            id = UUID.randomUUID().toString().take(12),
            type = type,
            senderName = senderName,
            ttl = ttl,
            payload = payload
        )
        markSeen(env.id)
        return env
    }

    @Synchronized
    fun shouldProcessAndRelay(raw: String): Pair<RelayEnvelope, RelayEnvelope?>? {
        val env = decode(raw) ?: return null
        if (seenSet.contains(env.id)) return null
        markSeen(env.id)

        val nextHop = if (env.ttl > 1) env.copy(ttl = env.ttl - 1) else null
        return env to nextHop
    }

    @Synchronized
    fun enqueueForMule(envelope: RelayEnvelope) {
        if (muleQueue.size >= 64) {
            muleQueue.removeAt(0)
        }
        muleQueue.add(envelope)
    }

    @Synchronized
    fun drainMuleQueue(): List<RelayEnvelope> {
        val copy = muleQueue.toList()
        muleQueue.clear()
        return copy
    }

    fun encode(env: RelayEnvelope): String =
        "${env.id}::${env.type}::${env.senderName}::${env.ttl}::${env.payload}"

    fun decode(raw: String): RelayEnvelope? {
        val parts = raw.split("::", limit = 5)
        if (parts.size < 5) return null
        val ttl = parts[3].toIntOrNull() ?: return null
        return RelayEnvelope(
            id = parts[0],
            type = parts[1],
            senderName = parts[2],
            ttl = ttl,
            payload = parts[4]
        )
    }

    private fun markSeen(id: String) {
        if (seenIds.size >= maxCacheSize) {
            val oldest = seenIds.removeFirst()
            seenSet.remove(oldest)
        }
        seenIds.addLast(id)
        seenSet.add(id)
    }
}
