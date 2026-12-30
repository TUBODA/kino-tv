package com.kino.tv.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

@Serializable
data class DiscoveredServer(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "Jellyfin",
    @SerialName("Address") val address: String = "",
    @SerialName("EndpointAddress") val endpointAddress: String? = null
) {
    val resolvedAddress: String
        get() = ServerUrlNormalizer.cleanUrl(address)
            ?: endpointAddress?.let { ServerUrlNormalizer.cleanUrl(it) }
            ?: address.trimEnd('/')
}

/**
 * Discovers Jellyfin servers on the local network using Jellyfin's official UDP broadcast protocol
 * (port 7359, ASCII payload `"who is JellyfinServer?"`).
 */
class UdpServerDiscovery(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
) {
    companion object {
        const val DISCOVERY_PORT = 7359
        const val DISCOVERY_MESSAGE = "who is JellyfinServer?"
        private const val RECEIVE_BUFFER_BYTES = 2048
    }

    fun discover(timeoutMs: Long = 2_500L): Flow<DiscoveredServer> = flow {
        val seenIds = mutableSetOf<String>()
        val socket = runCatching {
            DatagramSocket().apply {
                broadcast = true
                soTimeout = 400
            }
        }.getOrNull() ?: return@flow

        try {
            val payload = DISCOVERY_MESSAGE.toByteArray(Charsets.UTF_8)
            val targets = collectBroadcastTargets()
            for (target in targets) {
                runCatching {
                    socket.send(DatagramPacket(payload, payload.size, target, DISCOVERY_PORT))
                }
            }

            val deadline = System.currentTimeMillis() + timeoutMs
            val buffer = ByteArray(RECEIVE_BUFFER_BYTES)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                    val raw = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                    val parsed = parseDiscoveryResponse(raw, packet.address?.hostAddress)
                    if (parsed != null && seenIds.add(parsed.id.ifBlank { parsed.resolvedAddress })) {
                        emit(parsed)
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue waiting until deadline
                }
            }
        } finally {
            runCatching { socket.close() }
        }
    }.flowOn(Dispatchers.IO)

    fun parseDiscoveryResponse(rawJson: String, senderHost: String? = null): DiscoveredServer? {
        val decoded = runCatching { json.decodeFromString<DiscoveredServer>(rawJson.trim()) }.getOrNull()
            ?: return null
        if (decoded.address.isBlank() && decoded.endpointAddress.isNullOrBlank()) {
            val fallback = senderHost?.let { "http://$it:${ServerUrlNormalizer.DEFAULT_HTTP_PORT}" }
                ?: return null
            return decoded.copy(address = fallback)
        }
        return decoded
    }

    private fun collectBroadcastTargets(): List<InetAddress> {
        val targets = LinkedHashSet<InetAddress>()
        runCatching { targets += InetAddress.getByName("255.255.255.255") }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.interfaceAddresses) {
                    addr.broadcast?.let { targets += it }
                }
            }
        }
        return targets.toList()
    }
}
