package com.card108.app.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.card108.shared.protocol.GameJson
import com.card108.shared.protocol.LanRoomAnnouncement
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual-mode LAN room discovery using BOTH:
 * 1) Android NSD (mDNS `_card108._tcp.`)
 * 2) UDP Broadcast (port 8766) — works reliably even on phone hotspots!
 */
class LanDiscoveryManager(private val context: Context) {

    companion object {
        const val NSD_SERVICE_TYPE = "_card108._tcp."
        const val DEFAULT_WS_PORT = 8765
        const val UDP_DISCOVERY_PORT = 8766
        private const val ROOM_TTL_MS = 6000L
    }

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _discoveredRooms = MutableStateFlow<List<LanRoomAnnouncement>>(emptyList())
    val discoveredRooms: StateFlow<List<LanRoomAnnouncement>> = _discoveredRooms.asStateFlow()

    private val roomsMap = ConcurrentHashMap<String, LanRoomAnnouncement>()
    private var scope: CoroutineScope? = null
    private var broadcastJob: Job? = null
    private var listenJob: Job? = null
    private var pruneJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun getLocalIpAddress(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    fun startAdvertising(announcementProvider: () -> LanRoomAnnouncement) {
        stopAdvertising()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = s

        // 1. Android NSD registration
        val initial = announcementProvider()
        runCatching {
            val info = NsdServiceInfo().apply {
                serviceName = "Card108_${initial.hostName.take(10)}"
                serviceType = NSD_SERVICE_TYPE
                port = initial.port
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
            }
            registrationListener = listener
            nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }

        // 2. UDP broadcast every 1.2s
        broadcastJob = s.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply { broadcast = true }
                val broadcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive) {
                    val packetData = announcementProvider().copy(
                        hostIp = getLocalIpAddress(),
                        timestampMs = System.currentTimeMillis()
                    )
                    val bytes = GameJson.encodeToString(packetData).toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(bytes, bytes.size, broadcastAddr, UDP_DISCOVERY_PORT)
                    runCatching { socket.send(packet) }

                    // Also send to subnet broadcast if possible (helpful for hotspots)
                    getSubnetBroadcastAddress()?.let { subAddr ->
                        runCatching {
                            socket.send(DatagramPacket(bytes, bytes.size, subAddr, UDP_DISCOVERY_PORT))
                        }
                    }
                    delay(1200L)
                }
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    fun stopAdvertising() {
        broadcastJob?.cancel()
        broadcastJob = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
    }

    fun startDiscovery() {
        stopDiscovery()
        roomsMap.clear()
        _discoveredRooms.value = emptyList()

        val s = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }

        // Acquire multicast lock for NSD/UDP on Android Wi-Fi
        runCatching {
            multicastLock = wifiManager?.createMulticastLock("card108_lan_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        // 1. UDP listener
        listenJob = s.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(java.net.InetSocketAddress(UDP_DISCOVERY_PORT))
                    soTimeout = 1500
                }
                val buffer = ByteArray(2048)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    val ok = runCatching { socket.receive(packet); true }.getOrDefault(false)
                    if (ok && packet.length > 0) {
                        val json = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val ann = runCatching {
                            GameJson.decodeFromString<LanRoomAnnouncement>(json)
                        }.getOrNull()
                        if (ann != null) {
                            val resolvedIp = ann.hostIp.takeIf { it.isNotBlank() && it != "127.0.0.1" }
                                ?: packet.address.hostAddress.orEmpty()
                            if (resolvedIp.isNotBlank()) {
                                val updated = ann.copy(
                                    hostIp = resolvedIp,
                                    timestampMs = System.currentTimeMillis()
                                )
                                roomsMap["$resolvedIp:${updated.port}"] = updated
                                emitRooms()
                            }
                        }
                    }
                }
            } finally {
                runCatching { socket?.close() }
            }
        }

        // 2. Android NSD discovery
        runCatching {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) = Unit
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (service.serviceType.contains("card108")) {
                        runCatching {
                            nsdManager?.resolveService(service, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo?, code: Int) = Unit
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    val ip = info.host?.hostAddress ?: return
                                    val key = "$ip:${info.port}"
                                    if (!roomsMap.containsKey(key)) {
                                        roomsMap[key] = LanRoomAnnouncement(
                                            roomName = info.serviceName,
                                            hostName = info.serviceName.removePrefix("Card108_"),
                                            hostIp = ip,
                                            port = info.port,
                                            playerCount = 1,
                                            maxPlayers = 4,
                                            deckSize = com.card108.shared.model.DeckSize.DECK_36,
                                            inProgress = false,
                                            timestampMs = System.currentTimeMillis()
                                        )
                                        emitRooms()
                                    }
                                }
                            })
                        }
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo?) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            }
            discoveryListener = listener
            nsdManager?.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }

        // 3. Prune stale rooms
        pruneJob = s.launch {
            while (isActive) {
                delay(2000L)
                val now = System.currentTimeMillis()
                val removed = roomsMap.entries.removeIf { now - it.value.timestampMs > ROOM_TTL_MS }
                if (removed) emitRooms()
            }
        }
    }

    fun stopDiscovery() {
        listenJob?.cancel()
        listenJob = null
        pruneJob?.cancel()
        pruneJob = null
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    fun releaseAll() {
        stopAdvertising()
        stopDiscovery()
        scope?.cancel()
        scope = null
    }

    private fun emitRooms() {
        _discoveredRooms.value = roomsMap.values
            .sortedByDescending { it.timestampMs }
            .toList()
    }

    private fun getSubnetBroadcastAddress(): InetAddress? {
        return runCatching {
            val ip = getLocalIpAddress()
            val parts = ip.split(".")
            if (parts.size == 4) {
                InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255")
            } else null
        }.getOrNull()
    }
}
