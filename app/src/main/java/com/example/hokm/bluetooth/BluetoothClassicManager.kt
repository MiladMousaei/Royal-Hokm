package com.example.hokm.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class DiscoveredDeviceItem(
    val name: String,
    val address: String,
    val isBonded: Boolean
)

sealed interface BtClientEvent {
    data class Connected(val clientId: String, val deviceName: String, val isReconnect: Boolean) : BtClientEvent
    data class Disconnected(val clientId: String, val deviceName: String, val reason: String) : BtClientEvent
}

/**
 * Multi-client Bluetooth Classic RFCOMM transport layer for HOKM ROYALE – MLD TECH.
 *
 * Supports:
 * - 2 PLAYERS + 2 AI (Host accepts 1 remote client)
 * - 4 PLAYERS BLUETOOTH (Host accepts up to 3 simultaneous remote RFCOMM clients)
 * - Per-client reader coroutine, heartbeat timer, and [MessageDeduplicator]
 * - Automatic re-open of Host accept loop when a client drops mid-match (for reconnect)
 * - Guest single-socket RFCOMM client with active BroadcastReceiver discovery & auto-reconnect
 */
class BluetoothClassicManager(
    private val context: Context
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("8f4b2c1a-7d3e-4e92-a516-4d4c44544543")
        const val SERVICE_NAME = "HOKM_ROYALE_MLD_TECH"
        const val HOST_CLIENT_ID = "HOST"
    }

    private data class ClientSession(
        val clientId: String,
        val deviceName: String,
        val socket: BluetoothSocket,
        val writer: BufferedWriter,
        val deduplicator: MessageDeduplicator = MessageDeduplicator(),
        var readerJob: Job? = null,
        @Volatile var lastHeartbeatAt: Long = System.currentTimeMillis()
    )

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seqCounter = AtomicLong(0L)

    private val _status = MutableStateFlow(BtConnectionStatus.IDLE)
    val status: StateFlow<BtConnectionStatus> = _status.asStateFlow()

    private val _statusDetail = MutableStateFlow("")
    val statusDetail: StateFlow<String> = _statusDetail.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDeviceItem>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDeviceItem>> = _discoveredDevices.asStateFlow()

    private val _peerDeviceName = MutableStateFlow<String?>(null)
    val peerDeviceName: StateFlow<String?> = _peerDeviceName.asStateFlow()

    private val _connectedClientCount = MutableStateFlow(0)
    val connectedClientCount: StateFlow<Int> = _connectedClientCount.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<IncomingBtMessage>(extraBufferCapacity = 128)
    val incomingMessages: SharedFlow<IncomingBtMessage> = _incomingMessages.asSharedFlow()

    private val _clientEvents = MutableSharedFlow<BtClientEvent>(extraBufferCapacity = 32)
    val clientEvents: SharedFlow<BtClientEvent> = _clientEvents.asSharedFlow()

    // Host multi-client socket pool
    private val hostClients = ConcurrentHashMap<String, ClientSession>()
    private var maxRemoteClients: Int = 1
    private var serverSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private var hostHeartbeatJob: Job? = null

    // Guest single-socket state
    private var guestSession: ClientSession? = null
    private var guestHeartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    private var receiverRegistered = false
    private var lastRemoteAddress: String? = null
    private var currentRole: String = "HOST"

    @Volatile
    private var isHostMode = false

    @Volatile
    private var isRoomActive = false

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null && device.address != null) {
                        val displayName = runCatching { device.name }.getOrNull()
                            ?.takeIf { it.isNotBlank() } ?: "دستگاه بلوتوثی"
                        val bonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                        addOrUpdateDevice(DiscoveredDeviceItem(displayName, device.address, bonded))
                        if (_status.value == BtConnectionStatus.SEARCHING) {
                            _status.value = BtConnectionStatus.DEVICE_FOUND
                            _statusDetail.value = "دستگاه پیدا شد: $displayName"
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    if (_status.value == BtConnectionStatus.SEARCHING) {
                        if (_discoveredDevices.value.isNotEmpty()) {
                            _status.value = BtConnectionStatus.DEVICE_FOUND
                            _statusDetail.value = "${_discoveredDevices.value.size} دستگاه پیدا شد"
                        } else {
                            _status.value = BtConnectionStatus.IDLE
                            _statusDetail.value = "دستگاهی پیدا نشد — دوباره جستجو کنید"
                        }
                    }
                }
            }
        }
    }

    fun isBluetoothSupported(): Boolean = adapter != null

    fun isBluetoothEnabled(): Boolean = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun localDeviceName(): String {
        return runCatching { adapter?.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "گوشی من"
    }

    fun connectedClientIds(): Set<String> = hostClients.keys.toSet()

    /**
     * HOST: Opens an RFCOMM listening server socket pool accepting up to [maxClients] simultaneous phones
     * (1 for 2P+2AI, 3 for 4P real multiplayer).
     */
    @SuppressLint("MissingPermission")
    fun startHostRoom(maxClients: Int = 1) {
        val bt = adapter
        if (bt == null) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "این دستگاه از بلوتوث پشتیبانی نمی‌کند"
            return
        }
        if (!bt.isEnabled) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "بلوتوث خاموش است — لطفاً آن را فعال کنید"
            return
        }

        closeSocketsOnly()
        maxRemoteClients = maxClients.coerceIn(1, 3)
        isHostMode = true
        isRoomActive = true
        seqCounter.set(0L)
        currentRole = "HOST"
        _connectedClientCount.value = 0
        _status.value = BtConnectionStatus.WAITING_START
        _statusDetail.value = "اتاق ساخته شد — منتظر اتصال ${maxRemoteClients} بازیکن دیگر..."

        startHostAcceptLoop()
        startHostHeartbeatLoop()
    }

    /**
     * Ensures the Host server socket is accepting whenever a room has fewer than [maxRemoteClients]
     * connected sockets (used both in the lobby and for mid-match player reconnects).
     */
    @SuppressLint("MissingPermission")
    fun resumeHostAcceptingIfNeeded() {
        if (!isHostMode || !isRoomActive) return
        if (hostClients.size >= maxRemoteClients) return
        if (acceptJob?.isActive == true) return
        startHostAcceptLoop()
    }

    @SuppressLint("MissingPermission")
    private fun startHostAcceptLoop() {
        val bt = adapter ?: return
        acceptJob?.cancel()
        acceptJob = scope.launch {
            runCatching {
                bt.cancelDiscovery()
                if (serverSocket == null) {
                    serverSocket = bt.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
                }
                while (isActive && isRoomActive) {
                    if (hostClients.size >= maxRemoteClients) {
                        delay(450L)
                        continue
                    }
                    val socket = runCatching { serverSocket?.accept() }.getOrNull() ?: break
                    val address = runCatching { socket.remoteDevice?.address }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                    val remoteName = runCatching { socket.remoteDevice?.name }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "بازیکن بلوتوثی"

                    val isReconnect = hostClients.containsKey(address)
                    if (isReconnect) {
                        closeSession(hostClients.remove(address))
                    }

                    if (hostClients.size >= maxRemoteClients) {
                        // Room already full
                        runCatching { socket.close() }
                        continue
                    }

                    attachHostClientSocket(clientId = address, socket = socket, remoteName = remoteName, isReconnect = isReconnect)
                }
            }.onFailure { err ->
                if (isActive && isRoomActive && hostClients.isEmpty()) {
                    _status.value = BtConnectionStatus.DISCONNECTED
                    _statusDetail.value = "خطا در انتظار اتصال: ${err.localizedMessage ?: "نامشخص"}"
                }
            }
        }
    }

    private fun attachHostClientSocket(
        clientId: String,
        socket: BluetoothSocket,
        remoteName: String,
        isReconnect: Boolean
    ) {
        val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        val session = ClientSession(
            clientId = clientId,
            deviceName = remoteName,
            socket = socket,
            writer = writer
        )
        hostClients[clientId] = session
        _connectedClientCount.value = hostClients.size
        _peerDeviceName.value = remoteName
        if (_status.value != BtConnectionStatus.IN_GAME) {
            _status.value = if (hostClients.size >= maxRemoteClients) BtConnectionStatus.CONNECTED else BtConnectionStatus.WAITING_START
            _statusDetail.value = "متصل شد: ${hostClients.size}/$maxRemoteClients دستگاه"
        }

        _clientEvents.tryEmit(BtClientEvent.Connected(clientId, remoteName, isReconnect))

        session.readerJob = scope.launch {
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            runCatching {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val env = BtEnvelope.decode(line) ?: continue
                    session.lastHeartbeatAt = System.currentTimeMillis()
                    if (env.type == BtMessageType.HEARTBEAT) continue
                    if (session.deduplicator.shouldAccept(env, senderKey = clientId)) {
                        _incomingMessages.emit(IncomingBtMessage(clientId = clientId, envelope = env))
                    }
                }
            }
            handleHostClientDropped(clientId, "ارتباط با $remoteName قطع شد")
        }
    }

    private fun startHostHeartbeatLoop() {
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = scope.launch {
            while (isActive && isRoomActive) {
                delay(3200L)
                val now = System.currentTimeMillis()
                val snapshot = hostClients.values.toList()
                for (session in snapshot) {
                    sendEnvelopeToSession(
                        session,
                        BtEnvelope(
                            seq = seqCounter.incrementAndGet(),
                            type = BtMessageType.HEARTBEAT,
                            senderRole = currentRole
                        ),
                        onFailure = { handleHostClientDropped(session.clientId, "پاسخی از ${session.deviceName} دریافت نشد") }
                    )
                    if (now - session.lastHeartbeatAt > 14_000L) {
                        handleHostClientDropped(session.clientId, "پاسخی از ${session.deviceName} دریافت نشد")
                    }
                }
            }
        }
    }

    private fun handleHostClientDropped(clientId: String, reason: String) {
        val removed = hostClients.remove(clientId) ?: return
        closeSession(removed)
        _connectedClientCount.value = hostClients.size
        if (_status.value != BtConnectionStatus.IN_GAME && isRoomActive) {
            _status.value = BtConnectionStatus.WAITING_START
            _statusDetail.value = reason
        }
        _clientEvents.tryEmit(BtClientEvent.Disconnected(clientId, removed.deviceName, reason))
        // Keep server socket ready so the dropped phone can reconnect immediately
        resumeHostAcceptingIfNeeded()
    }

    /**
     * GUEST: Loads bonded devices and starts active Bluetooth Classic discovery.
     */
    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val bt = adapter
        if (bt == null) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "این دستگاه از بلوتوث پشتیبانی نمی‌کند"
            return
        }
        if (!bt.isEnabled) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "بلوتوث خاموش است — لطفاً آن را فعال کنید"
            return
        }

        isHostMode = false
        isRoomActive = false
        currentRole = "GUEST"
        registerDiscoveryReceiverIfNeeded()

        val bondedList = runCatching {
            bt.bondedDevices.orEmpty().map { dev ->
                DiscoveredDeviceItem(
                    name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "دستگاه جفت‌شده",
                    address = dev.address,
                    isBonded = true
                )
            }
        }.getOrDefault(emptyList())
        _discoveredDevices.value = bondedList

        _status.value = BtConnectionStatus.SEARCHING
        _statusDetail.value = if (bondedList.isNotEmpty()) {
            "در حال جستجوی میزبان در اطراف..."
        } else {
            "در حال جستجو — مطمئن شوید میزبان اتاق را ایجاد کرده است"
        }

        runCatching {
            if (bt.isDiscovering) bt.cancelDiscovery()
            bt.startDiscovery()
        }
    }

    /**
     * GUEST: Connects to the selected Host Bluetooth device via RFCOMM socket.
     */
    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String, displayName: String) {
        val bt = adapter ?: return
        if (!bt.isEnabled) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "ابتدا بلوتوث را روشن کنید"
            return
        }

        closeSocketsOnly()
        isHostMode = false
        isRoomActive = true
        seqCounter.set(0L)
        currentRole = "GUEST"
        lastRemoteAddress = address
        _status.value = BtConnectionStatus.CONNECTING
        _statusDetail.value = "در حال اتصال به $displayName..."

        scope.launch {
            runCatching {
                bt.cancelDiscovery()
                val device = bt.getRemoteDevice(address)
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                attachGuestSocket(socket, displayName)
            }.onFailure {
                val fallbackOk = runCatching {
                    val device = bt.getRemoteDevice(address)
                    val fallbackSocket = device.createInsecureRfcommSocketToServiceRecord(SERVICE_UUID)
                    fallbackSocket.connect()
                    attachGuestSocket(fallbackSocket, displayName)
                    true
                }.getOrDefault(false)

                if (!fallbackOk) {
                    _status.value = BtConnectionStatus.DISCONNECTED
                    _statusDetail.value = "اتصال ناموفق — مطمئن شوید میزبان اتاق را ایجاد کرده است"
                }
            }
        }
    }

    private fun attachGuestSocket(socket: BluetoothSocket, hostName: String) {
        val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        val session = ClientSession(
            clientId = HOST_CLIENT_ID,
            deviceName = hostName,
            socket = socket,
            writer = writer
        )
        guestSession = session
        _peerDeviceName.value = hostName
        _connectedClientCount.value = 1
        _status.value = BtConnectionStatus.CONNECTED
        _statusDetail.value = "اتصال موفق به $hostName"

        session.readerJob = scope.launch {
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            runCatching {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val env = BtEnvelope.decode(line) ?: continue
                    session.lastHeartbeatAt = System.currentTimeMillis()
                    if (env.type == BtMessageType.HEARTBEAT) continue
                    if (session.deduplicator.shouldAccept(env, senderKey = HOST_CLIENT_ID)) {
                        _incomingMessages.emit(IncomingBtMessage(clientId = HOST_CLIENT_ID, envelope = env))
                    }
                }
            }
            handleGuestSocketLost("ارتباط با میزبان قطع شد")
        }

        guestHeartbeatJob?.cancel()
        guestHeartbeatJob = scope.launch {
            while (isActive && isRoomActive) {
                delay(3200L)
                val gs = guestSession ?: break
                sendEnvelopeToSession(
                    gs,
                    BtEnvelope(
                        seq = seqCounter.incrementAndGet(),
                        type = BtMessageType.HEARTBEAT,
                        senderRole = currentRole
                    ),
                    onFailure = { handleGuestSocketLost("ارتباط ارسال به میزبان قطع شد") }
                )
                if (System.currentTimeMillis() - gs.lastHeartbeatAt > 14_000L) {
                    handleGuestSocketLost("پاسخی از میزبان دریافت نشد")
                    break
                }
            }
        }
    }

    private fun handleGuestSocketLost(reason: String) {
        if (_status.value == BtConnectionStatus.IDLE || _status.value == BtConnectionStatus.DISCONNECTED) return
        closeSession(guestSession)
        guestSession = null
        guestHeartbeatJob?.cancel()
        _connectedClientCount.value = 0
        _status.value = BtConnectionStatus.DISCONNECTED
        _statusDetail.value = reason
    }

    /**
     * Attempts automatic reconnection after an unexpected drop.
     */
    fun attemptReconnect(isHost: Boolean) {
        if (isHost) {
            resumeHostAcceptingIfNeeded()
            return
        }
        if (reconnectJob?.isActive == true) return
        val addr = lastRemoteAddress
        if (addr == null) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "آدرس میزبان در دسترس نیست"
            return
        }

        reconnectJob = scope.launch {
            repeat(3) { attempt ->
                if (!isActive) return@launch
                _status.value = BtConnectionStatus.RECONNECTING
                _statusDetail.value = "تلاش برای اتصال مجدد (${attempt + 1}/۳)..."
                val name = _peerDeviceName.value ?: "میزبان"
                connectToDevice(addr, name)
                delay(3200L)
                if (_status.value == BtConnectionStatus.CONNECTED || _status.value == BtConnectionStatus.IN_GAME) {
                    return@launch
                }
            }
            if (_status.value == BtConnectionStatus.RECONNECTING) {
                _status.value = BtConnectionStatus.DISCONNECTED
                _statusDetail.value = "اتصال مجدد برقرار نشد"
            }
        }
    }

    fun markInGame() {
        _status.value = BtConnectionStatus.IN_GAME
        _statusDetail.value = "بازی در حال اجرا"
    }

    /**
     * Sends a targeted message to one specific remote client (used by Host for private hand projections).
     */
    fun sendTo(clientId: String, type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        val session = hostClients[clientId] ?: return false
        val env = BtEnvelope(
            seq = seqCounter.incrementAndGet(),
            type = type,
            senderRole = currentRole,
            payload = payload
        )
        sendEnvelopeToSession(session, env) {
            handleHostClientDropped(clientId, "خطا در ارسال داده به ${session.deviceName}")
        }
        return true
    }

    /**
     * Broadcasts a message to ALL connected remote clients (Host) or sends to Host (Guest).
     */
    fun broadcast(type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        if (!isHostMode) return send(type, payload)
        val targets = hostClients.values.toList()
        if (targets.isEmpty()) return false
        targets.forEach { session ->
            val env = BtEnvelope(
                seq = seqCounter.incrementAndGet(),
                type = type,
                senderRole = currentRole,
                payload = payload
            )
            sendEnvelopeToSession(session, env) {
                handleHostClientDropped(session.clientId, "خطا در ارسال داده به ${session.deviceName}")
            }
        }
        return true
    }

    /**
     * Convenience sender: sends to Host when Guest, or broadcasts when Host.
     */
    fun send(type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        if (isHostMode) return broadcast(type, payload)
        val gs = guestSession ?: return false
        val env = BtEnvelope(
            seq = seqCounter.incrementAndGet(),
            type = type,
            senderRole = currentRole,
            payload = payload
        )
        sendEnvelopeToSession(gs, env) {
            handleGuestSocketLost("ارتباط ارسال قطع شد")
        }
        return true
    }

    private fun sendEnvelopeToSession(
        session: ClientSession,
        envelope: BtEnvelope,
        onFailure: () -> Unit
    ) {
        scope.launch {
            runCatching {
                synchronized(session.writer) {
                    session.writer.write(envelope.encode())
                    session.writer.newLine()
                    session.writer.flush()
                }
            }.onFailure {
                onFailure()
            }
        }
    }

    private fun closeSession(session: ClientSession?) {
        if (session == null) return
        session.readerJob?.cancel()
        runCatching { session.writer.close() }
        runCatching { session.socket.close() }
    }

    private fun addOrUpdateDevice(item: DiscoveredDeviceItem) {
        val current = _discoveredDevices.value.toMutableList()
        val idx = current.indexOfFirst { it.address == item.address }
        if (idx >= 0) current[idx] = item else current.add(item)
        _discoveredDevices.value = current
    }

    @SuppressLint("MissingPermission")
    private fun registerDiscoveryReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(discoveryReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(discoveryReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    private fun closeSocketsOnly() {
        acceptJob?.cancel()
        acceptJob = null
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = null
        guestHeartbeatJob?.cancel()
        guestHeartbeatJob = null
        hostClients.values.forEach { closeSession(it) }
        hostClients.clear()
        closeSession(guestSession)
        guestSession = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _connectedClientCount.value = 0
    }

    @SuppressLint("MissingPermission")
    fun disconnectAndReset() {
        isRoomActive = false
        reconnectJob?.cancel()
        closeSocketsOnly()
        runCatching { adapter?.cancelDiscovery() }
        _status.value = BtConnectionStatus.IDLE
        _statusDetail.value = ""
        _peerDeviceName.value = null
        seqCounter.set(0L)
    }

    fun release() {
        disconnectAndReset()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(discoveryReceiver) }
            receiverRegistered = false
        }
        scope.cancel()
    }
}
