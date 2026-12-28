package com.example.hokm.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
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

enum class PairingStrategy {
    CONNECT_DIRECT,
    REQUEST_BOND,
    AWAIT_EXISTING_BOND
}

enum class BondOutcome {
    BONDED,
    REJECTED_OR_FAILED,
    TIMEOUT,
    START_FAILED
}

/**
 * Hybrid Bluetooth Classic RFCOMM + BLE Room Beacon transport layer for HOKM ROYALE – MLD TECH.
 *
 * Root-cause fixes included:
 * 1. Dual RFCOMM server sockets on Host:
 *    - Secure socket ([SERVICE_UUID]) for standard authenticated gameplay.
 *    - Insecure socket ([INFO_PROBE_UUID]) for zero-popup `ROOM_INFO_REQUEST` metadata probes
 *      and fallback unpaired connection on OEM stacks that reject secure-to-insecure probes.
 * 2. Full Android 12s Classic Discovery window (`ACTION_FOUND` + `ACTION_UUID` SDP) —
 *    no longer prematurely cancelled at 4.2s.
 * 3. Parallel BLE Advertising (Host, compact 9-byte manufacturer payload in ScanResponse)
 *    & BLE Scanning (Guest) so unpaired phones detect active HOKM ROYALE rooms instantly.
 * 4. Real `ACTION_SCAN_MODE_CHANGED` & `ACTION_REQUEST_DISCOVERABLE` (300s) tracking so
 *    denying discoverability shows a clear warning instead of falsely advertising the room.
 * 5. `ACTION_BOND_STATE_CHANGED` tracking so standard Android pairing displays
 *    `WAITING_CONFIRMATION` ("در انتظار تأیید اتصال").
 * 6. Structured `Log` diagnostics (`TAG = "HokmBtManager"`) on every lifecycle step.
 */
class BluetoothClassicManager(
    private val context: Context
) {
    companion object {
        const val TAG = "HokmBtManager"
        val SERVICE_UUID: UUID = BleRoomBeacon.CLASSIC_SERVICE_UUID
        val INFO_PROBE_UUID: UUID = BleRoomBeacon.INFO_PROBE_UUID
        const val SERVICE_NAME = BleRoomBeacon.CLASSIC_SERVICE_NAME
        const val INFO_PROBE_SERVICE_NAME = BleRoomBeacon.INFO_PROBE_SERVICE_NAME
        const val HOST_CLIENT_ID = "HOST"
        const val DISCOVERABLE_DURATION_SEC = 300
        private const val CLASSIC_DISCOVERY_TIMEOUT_MS = 12_500L
        private const val PROBE_SOCKET_TIMEOUT_MS = 3_500L
        const val BOND_TIMEOUT_MS = 35_000L

        internal fun decidePairingStrategy(bondState: Int): PairingStrategy = when (bondState) {
            BluetoothDevice.BOND_BONDED -> PairingStrategy.CONNECT_DIRECT
            BluetoothDevice.BOND_BONDING -> PairingStrategy.AWAIT_EXISTING_BOND
            else -> PairingStrategy.REQUEST_BOND
        }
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

    private val _permissionDeniedMessage = MutableStateFlow<String?>(null)
    val permissionDeniedMessage: StateFlow<String?> = _permissionDeniedMessage.asStateFlow()

    private val _isBluetoothEnabledState = MutableStateFlow(false)
    val isBluetoothEnabledState: StateFlow<Boolean> = _isBluetoothEnabledState.asStateFlow()

    private val _isDiscoverable = MutableStateFlow(false)
    val isDiscoverable: StateFlow<Boolean> = _isDiscoverable.asStateFlow()

    private val _discoverableRejected = MutableStateFlow(false)
    val discoverableRejected: StateFlow<Boolean> = _discoverableRejected.asStateFlow()

    private val _isBleSupported = MutableStateFlow(false)
    val isBleSupported: StateFlow<Boolean> = _isBleSupported.asStateFlow()

    private val _isBleAdvertising = MutableStateFlow(false)
    val isBleAdvertising: StateFlow<Boolean> = _isBleAdvertising.asStateFlow()

    private val _bleStatusMessage = MutableStateFlow<String?>(null)
    val bleStatusMessage: StateFlow<String?> = _bleStatusMessage.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDeviceItem>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDeviceItem>> = _discoveredDevices.asStateFlow()

    private val _discoveredDeviceCount = MutableStateFlow(0)
    val discoveredDeviceCount: StateFlow<Int> = _discoveredDeviceCount.asStateFlow()

    private val _discoveredRooms = MutableStateFlow<List<RoomInfoSnapshot>>(emptyList())
    val discoveredRooms: StateFlow<List<RoomInfoSnapshot>> = _discoveredRooms.asStateFlow()

    private val _isProbingRooms = MutableStateFlow(false)
    val isProbingRooms: StateFlow<Boolean> = _isProbingRooms.asStateFlow()

    private val _peerDeviceName = MutableStateFlow<String?>(null)
    val peerDeviceName: StateFlow<String?> = _peerDeviceName.asStateFlow()

    private val _connectedClientCount = MutableStateFlow(0)
    val connectedClientCount: StateFlow<Int> = _connectedClientCount.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<IncomingBtMessage>(extraBufferCapacity = 128)
    val incomingMessages: SharedFlow<IncomingBtMessage> = _incomingMessages.asSharedFlow()

    private val _clientEvents = MutableSharedFlow<BtClientEvent>(extraBufferCapacity = 32)
    val clientEvents: SharedFlow<BtClientEvent> = _clientEvents.asSharedFlow()

    // Host multi-client socket pool (secure gameplay + insecure info/fallback)
    private val hostClients = ConcurrentHashMap<String, ClientSession>()
    private var maxRemoteClients: Int = 1
    private var serverSocket: BluetoothServerSocket? = null
    private var insecureServerSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private var insecureAcceptJob: Job? = null
    private var hostHeartbeatJob: Job? = null
    private var bleAdvertiser: BluetoothLeAdvertiser? = null
    @Volatile
    private var hostRoomInfoProvider: (() -> RoomInfoSnapshot?)? = null

    // Guest single-socket & hybrid discovery/probing state
    private var guestSession: ClientSession? = null
    private var guestHeartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var discoveryWatchdogJob: Job? = null
    private var probeJob: Job? = null
    private var bleScanner: BluetoothLeScanner? = null
    private var isBleScanning = false

    private val probeCandidates = ConcurrentHashMap<String, DiscoveredDeviceItem>()
    private val probedAddresses = ConcurrentHashMap.newKeySet<String>()
    private val bleMatchedAddresses = ConcurrentHashMap.newKeySet<String>()
    private val sdpMatchedAddresses = ConcurrentHashMap.newKeySet<String>()
    private val sdpRequestedAddresses = ConcurrentHashMap.newKeySet<String>()
    private val isConnectingGuard = AtomicBoolean(false)
    private val discoveryFinishedFlag = AtomicBoolean(false)
    private val sawBondingState = AtomicBoolean(false)
    @Volatile
    private var pendingConnectAddress: String? = null
    @Volatile
    private var pendingBondDeferred: CompletableDeferred<BondOutcome>? = null

    private var receiverRegistered = false
    private var stateReceiverRegistered = false
    private var lastRemoteAddress: String? = null
    private var currentRole: String = "HOST"

    @Volatile
    private var isHostMode = false

    @Volatile
    private var isRoomActive = false

    @Volatile
    private var lastErrorWasSecurityException = false

    @Volatile
    private var lastPermissionErrorText: String? = null

    private val bleAdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            Log.d(TAG, "BLE advertising started successfully for HOKM ROYALE room")
            _isBleAdvertising.value = true
            _bleStatusMessage.value = null
            if (isHostMode && isRoomActive && _connectedClientCount.value == 0 && !_discoverableRejected.value) {
                _statusDetail.value = "اتاق فعال و قابل کشف است (کلاسیک + BLE) — منتظر بازیکن..."
            }
        }

        override fun onStartFailure(errorCode: Int) {
            Log.w(TAG, "BLE advertising failed with errorCode=$errorCode")
            _isBleAdvertising.value = false
            _bleStatusMessage.value = "پخش BLE در این دستگاه فعال نشد (کد $errorCode) — از جست‌وجوی کلاسیک استفاده می‌شود."
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            val res = result ?: return
            handleBleScanResult(res)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            results?.forEach { handleBleScanResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.w(TAG, "BLE scan failed with errorCode=$errorCode")
            isBleScanning = false
            _bleStatusMessage.value = "اسکن BLE در این دستگاه با خطا مواجه شد (کد $errorCode) — جست‌وجوی کلاسیک ادامه دارد."
        }
    }

    private val stateChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    Log.d(TAG, "ACTION_STATE_CHANGED -> $state")
                    when (state) {
                        BluetoothAdapter.STATE_ON -> {
                            _isBluetoothEnabledState.value = true
                            _isDiscoverable.value = isAdapterDiscoverable()
                            _isBleSupported.value = checkBleAdvertiseOrScanSupport()
                        }
                        BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                            _isBluetoothEnabledState.value = false
                            _isDiscoverable.value = false
                            _isBleAdvertising.value = false
                        }
                    }
                }
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val scanMode = intent.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, BluetoothAdapter.SCAN_MODE_NONE)
                    val discoverable = scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
                    Log.d(TAG, "ACTION_SCAN_MODE_CHANGED -> mode=$scanMode discoverable=$discoverable")
                    _isDiscoverable.value = discoverable
                    if (discoverable) {
                        _discoverableRejected.value = false
                    }
                }
            }
        }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                        reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                        return
                    }
                    val device = extractBluetoothDevice(intent) ?: return
                    try {
                        @SuppressLint("MissingPermission")
                        val address = device.address
                        if (address.isNullOrBlank()) return
                        @SuppressLint("MissingPermission")
                        val rawName = device.name
                        val displayName = rawName?.takeIf { it.isNotBlank() } ?: "دستگاه بلوتوثی"
                        @SuppressLint("MissingPermission")
                        val bonded = device.bondState == BluetoothDevice.BOND_BONDED
                        Log.d(TAG, "ACTION_FOUND name='$displayName' addr=$address bonded=$bonded")

                        val item = DiscoveredDeviceItem(displayName, address, bonded)
                        addOrUpdateDevice(item)
                        registerCandidate(item)

                        // Check cached SDP UUIDs immediately (if available)
                        @SuppressLint("MissingPermission")
                        val cachedUuids = device.uuids?.map { it.uuid }.orEmpty()
                        if (SERVICE_UUID in cachedUuids || INFO_PROBE_UUID in cachedUuids) {
                            Log.d(TAG, "SDP cached UUID MATCH for $address ($displayName)")
                            sdpMatchedAddresses.add(address)
                        } else if (!bonded && sdpRequestedAddresses.add(address)) {
                            // Request SDP record asynchronously without blocking inquiry
                            runCatching {
                                @SuppressLint("MissingPermission")
                                val fetched = device.fetchUuidsWithSdp()
                                Log.d(TAG, "fetchUuidsWithSdp($address) -> $fetched")
                            }
                        }

                        if (!isHostMode && !isConnectingGuard.get() && _status.value == BtConnectionStatus.SEARCHING) {
                            if (_discoveredRooms.value.isNotEmpty()) {
                                _status.value = BtConnectionStatus.ROOM_FOUND
                                _statusDetail.value = "${_discoveredRooms.value.size} اتاق بازی پیدا شد"
                            } else {
                                _statusDetail.value = "دستگاه پیدا شد (${_discoveredDeviceCount.value}) — در حال جست‌وجوی اتاق‌ها..."
                            }
                        }
                    } catch (sec: SecurityException) {
                        Log.e(TAG, "ACTION_FOUND SecurityException", sec)
                        reportSecurityException(sec)
                    }
                }

                BluetoothDevice.ACTION_UUID -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
                    try {
                        @SuppressLint("MissingPermission")
                        val address = device.address ?: return
                        val uuids = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID, ParcelUuid::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID)
                        }?.mapNotNull { (it as? ParcelUuid)?.uuid }.orEmpty()
                        if (SERVICE_UUID in uuids || INFO_PROBE_UUID in uuids) {
                            Log.d(TAG, "ACTION_UUID MATCH HOKM ROYALE on $address")
                            sdpMatchedAddresses.add(address)
                            if (!isHostMode && !isConnectingGuard.get() && _discoveredRooms.value.isEmpty()) {
                                _status.value = BtConnectionStatus.CHECKING_SERVICE
                                _statusDetail.value = "سرویس بازی شناسایی شد — در حال دریافت نام اتاق..."
                            }
                        }
                    } catch (_: Throwable) {
                        // Ignore SDP parse errors on non-game devices
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
                    try {
                        @SuppressLint("MissingPermission")
                        val addr = device.address ?: return
                        val prevState = intent.getIntExtra(
                            BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE,
                            BluetoothDevice.ERROR
                        )
                        val bondState = intent.getIntExtra(
                            BluetoothDevice.EXTRA_BOND_STATE,
                            BluetoothDevice.ERROR
                        )
                        Log.d(TAG, "ACTION_BOND_STATE_CHANGED addr=$addr prev=$prevState new=$bondState")
                        handleBondStateChanged(addr, prevState, bondState)
                    } catch (_: Throwable) {
                        // Non-fatal
                    }
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    Log.d(TAG, "ACTION_DISCOVERY_FINISHED devices=${_discoveredDeviceCount.value} bleMatches=${bleMatchedAddresses.size} sdpMatches=${sdpMatchedAddresses.size}")
                    discoveryFinishedFlag.set(true)
                    discoveryWatchdogJob?.cancel()
                    if (!isHostMode && !isConnectingGuard.get()) {
                        stopBleScan()
                        startProbeWorkerIfNeeded()
                    }
                }
            }
        }
    }

    init {
        registerStateReceiverIfNeeded()
        _isBluetoothEnabledState.value = isBluetoothEnabled()
        _isDiscoverable.value = isAdapterDiscoverable()
        _isBleSupported.value = checkBleAdvertiseOrScanSupport()
        Log.d(TAG, "init btSupported=${isBluetoothSupported()} enabled=${_isBluetoothEnabledState.value} bleSupported=${_isBleSupported.value}")
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun checkBleAdvertiseOrScanSupport(): Boolean {
        val bt = adapter ?: return false
        return runCatching { bt.bluetoothLeScanner != null || bt.bluetoothLeAdvertiser != null }.getOrDefault(false)
    }

    fun isBluetoothSupported(): Boolean = adapter != null

    fun hasConnectPermission(): Boolean = BluetoothPermissionHelper.hasConnectPermission(context)

    fun hasScanPermission(): Boolean = BluetoothPermissionHelper.hasScanPermission(context)

    fun hasAdvertisePermission(): Boolean = BluetoothPermissionHelper.hasAdvertisePermission(context)

    fun hasAllLobbyPermissions(): Boolean = BluetoothPermissionHelper.hasAllLobbyPermissions(context)

    /**
     * Checks live adapter scanMode to verify whether other phones can actually see this Host.
     */
    fun isAdapterDiscoverable(): Boolean {
        val bt = adapter ?: return false
        if (!BluetoothPermissionHelper.hasBluetoothStatePermission(context)) return false
        return try {
            @SuppressLint("MissingPermission")
            val mode = bt.scanMode
            mode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
        } catch (_: Throwable) {
            false
        }
    }

    fun refreshState() {
        val prevSecurityErr = lastErrorWasSecurityException
        var freshSecurityErr = false
        val bt = adapter
        val enabledNow = if (bt == null || !BluetoothPermissionHelper.hasBluetoothStatePermission(context)) {
            false
        } else {
            try {
                @SuppressLint("MissingPermission")
                val enabled = bt.isEnabled
                enabled
            } catch (sec: SecurityException) {
                freshSecurityErr = true
                reportSecurityException(sec)
                false
            } catch (_: Throwable) {
                try {
                    @SuppressLint("MissingPermission")
                    val onState = bt.state == BluetoothAdapter.STATE_ON
                    onState
                } catch (sec: SecurityException) {
                    freshSecurityErr = true
                    reportSecurityException(sec)
                    false
                } catch (_: Throwable) {
                    false
                }
            }
        }
        _isBluetoothEnabledState.value = enabledNow
        _isDiscoverable.value = if (enabledNow) isAdapterDiscoverable() else false
        _isBleSupported.value = if (enabledNow) checkBleAdvertiseOrScanSupport() else false

        if (!freshSecurityErr && !prevSecurityErr && BluetoothPermissionHelper.hasAllLobbyPermissions(context)) {
            val staleText = lastPermissionErrorText
            _permissionDeniedMessage.value = null
            lastPermissionErrorText = null
            if (staleText != null && _statusDetail.value == staleText &&
                (_status.value == BtConnectionStatus.IDLE || _status.value == BtConnectionStatus.DISCONNECTED)
            ) {
                _statusDetail.value = ""
            }
        }
    }

    fun clearPermissionError() {
        lastErrorWasSecurityException = false
        lastPermissionErrorText = null
        _permissionDeniedMessage.value = null
    }

    fun reportPermissionDenied(missing: List<String> = BluetoothPermissionHelper.missingLobbyPermissions(context)) {
        reportMissingPermissions(missing)
    }

    private fun reportMissingPermissions(missing: List<String>) {
        val message = BluetoothPermissionHelper.describeMissingPermissionsPersian(missing)
        Log.w(TAG, "Missing permissions: $missing")
        lastErrorWasSecurityException = false
        lastPermissionErrorText = message
        _permissionDeniedMessage.value = message
        if (_status.value != BtConnectionStatus.CONNECTED && _status.value != BtConnectionStatus.IN_GAME) {
            _status.value = BtConnectionStatus.CHECKING_PERMISSIONS
            _statusDetail.value = message
        }
    }

    private fun reportSecurityException(err: Throwable) {
        val missing = BluetoothPermissionHelper.missingLobbyPermissions(context)
        val message = BluetoothPermissionHelper.describeSecurityExceptionPersian(err, missing)
        Log.e(TAG, "Bluetooth SecurityException: ${err.message}", err)
        lastErrorWasSecurityException = true
        lastPermissionErrorText = message
        _permissionDeniedMessage.value = message
        if (_status.value != BtConnectionStatus.CONNECTED && _status.value != BtConnectionStatus.IN_GAME) {
            _status.value = BtConnectionStatus.SEARCH_FAILED
            _statusDetail.value = message
        }
    }

    /**
     * Safely checks whether the Bluetooth adapter is enabled without crashing if permission is missing.
     */
    fun isBluetoothEnabled(): Boolean {
        val bt = adapter ?: run {
            _isBluetoothEnabledState.value = false
            return false
        }
        if (!BluetoothPermissionHelper.hasBluetoothStatePermission(context)) {
            _isBluetoothEnabledState.value = false
            return false
        }
        return try {
            @SuppressLint("MissingPermission")
            val enabled = bt.isEnabled
            _isBluetoothEnabledState.value = enabled
            enabled
        } catch (sec: SecurityException) {
            reportSecurityException(sec)
            _isBluetoothEnabledState.value = false
            false
        } catch (_: Throwable) {
            try {
                @SuppressLint("MissingPermission")
                val enabled = bt.state == BluetoothAdapter.STATE_ON
                _isBluetoothEnabledState.value = enabled
                enabled
            } catch (sec: SecurityException) {
                reportSecurityException(sec)
                _isBluetoothEnabledState.value = false
                false
            } catch (_: Throwable) {
                _isBluetoothEnabledState.value = false
                false
            }
        }
    }

    fun localDeviceName(): String {
        val bt = adapter ?: return "گوشی من"
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return "گوشی من"
        return try {
            @SuppressLint("MissingPermission")
            val name = bt.name
            name?.takeIf { it.isNotBlank() } ?: "گوشی من"
        } catch (sec: SecurityException) {
            reportSecurityException(sec)
            "گوشی من"
        } catch (_: Throwable) {
            "گوشی من"
        }
    }

    /**
     * Safely reads currently paired/bonded devices if permission is granted.
     */
    fun loadBondedDevices(): List<DiscoveredDeviceItem> {
        val bt = adapter ?: return emptyList()
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return emptyList()
        }
        return try {
            @SuppressLint("MissingPermission")
            val bonded = bt.bondedDevices.orEmpty()
            bonded.mapNotNull { dev ->
                try {
                    @SuppressLint("MissingPermission")
                    val address = dev.address ?: return@mapNotNull null
                    @SuppressLint("MissingPermission")
                    val name = dev.name?.takeIf { it.isNotBlank() } ?: "دستگاه جفت‌شده"
                    DiscoveredDeviceItem(name = name, address = address, isBonded = true)
                } catch (sec: SecurityException) {
                    reportSecurityException(sec)
                    null
                }
            }
        } catch (sec: SecurityException) {
            reportSecurityException(sec)
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun connectedClientIds(): Set<String> = hostClients.keys.toSet()

    /**
     * HOST: Opens BOTH secure gameplay RFCOMM server socket ([SERVICE_UUID]) AND insecure
     * metadata-probe/fallback RFCOMM server socket ([INFO_PROBE_UUID]), and starts BLE
     * advertising so nearby unpaired phones can discover the room immediately.
     */
    fun startHostRoom(
        maxClients: Int = 1,
        roomInfoProvider: (() -> RoomInfoSnapshot?)? = null
    ): Boolean {
        _status.value = BtConnectionStatus.CHECKING_PERMISSIONS
        val bt = adapter
        if (bt == null) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "این دستگاه از بلوتوث پشتیبانی نمی‌کند"
            return false
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
        _status.value = BtConnectionStatus.PREPARING_BLUETOOTH
        if (!isBluetoothEnabled()) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "بلوتوث خاموش است — لطفاً آن را فعال کنید"
            return false
        }

        clearPermissionError()
        closeSocketsOnly()
        stopBleAdvertising()
        stopBleScan()
        maxRemoteClients = maxClients.coerceIn(1, 3)
        hostRoomInfoProvider = roomInfoProvider
        isHostMode = true
        isRoomActive = true
        _discoverableRejected.value = false
        seqCounter.set(0L)
        currentRole = "HOST"
        _connectedClientCount.value = 0

        Log.d(TAG, "Starting Host room: maxClients=$maxRemoteClients uuid=$SERVICE_UUID probeUuid=$INFO_PROBE_UUID")
        startHostAcceptLoop()
        startHostInsecureAcceptLoop()
        startHostHeartbeatLoop()
        startBleAdvertising()

        val discoverableNow = isAdapterDiscoverable()
        _isDiscoverable.value = discoverableNow
        _status.value = BtConnectionStatus.WAITING_START
        _statusDetail.value = if (discoverableNow || _isBleAdvertising.value) {
            "اتاق ساخته شد — منتظر اتصال ${maxRemoteClients} بازیکن دیگر..."
        } else {
            "در انتظار تأیید قابل‌شناسایی شدن گوشی برای دیده شدن اتاق..."
        }
        return true
    }

    /**
     * Handles the result of `BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE`.
     * Never silently pretends the room is discoverable if the user rejected the request.
     */
    fun onDiscoverableResult(approved: Boolean, durationSec: Int) {
        Log.d(TAG, "onDiscoverableResult approved=$approved durationSec=$durationSec scanModeDiscoverable=${isAdapterDiscoverable()}")
        if (approved) {
            _discoverableRejected.value = false
            _isDiscoverable.value = isAdapterDiscoverable() || durationSec > 0
            refreshHostBeacon()
            if (isHostMode && isRoomActive && _connectedClientCount.value < maxRemoteClients) {
                _status.value = BtConnectionStatus.WAITING_START
                _statusDetail.value = if (_isBleAdvertising.value) {
                    "اتاق فعال و قابل کشف است (کلاسیک + BLE، تا $durationSec ثانیه)"
                } else {
                    "اتاق فعال و قابل شناسایی است (تا $durationSec ثانیه) — منتظر بازیکن..."
                }
            }
        } else {
            _discoverableRejected.value = true
            _isDiscoverable.value = isAdapterDiscoverable()
            if (isHostMode && isRoomActive) {
                _statusDetail.value = if (_isBleAdvertising.value) {
                    "قابل‌شناسایی شدن کلاسیک رد شد؛ تنها دستگاه‌های دارای BLE ممکن است اتاق را ببینند."
                } else {
                    "درخواست قابل‌شناسایی شدن رد شد! اتاق در حال حاضر توسط سایر گوشی‌ها قابل پیدا شدن نیست."
                }
            }
        }
    }

    fun updateHostRoomInfoProvider(provider: (() -> RoomInfoSnapshot?)?) {
        hostRoomInfoProvider = provider
    }

    fun refreshHostBeacon() {
        if (!isHostMode || !isRoomActive) return
        startBleAdvertising()
    }

    /**
     * Starts / refreshes legacy-safe BLE Advertising (21B primary UUID + 13B manufacturer payload).
     */
    private fun startBleAdvertising() {
        val bt = adapter ?: return
        if (!BluetoothPermissionHelper.hasAdvertisePermission(context)) {
            Log.w(TAG, "Skipping BLE advertising — BLUETOOTH_ADVERTISE missing")
            _isBleAdvertising.value = false
            return
        }
        val advertiser = try {
            @SuppressLint("MissingPermission")
            bt.bluetoothLeAdvertiser
        } catch (err: Throwable) {
            Log.w(TAG, "bluetoothLeAdvertiser unavailable: ${err.message}")
            null
        }
        if (advertiser == null) {
            _isBleSupported.value = false
            _isBleAdvertising.value = false
            _bleStatusMessage.value = "این گوشی از پخش BLE پشتیبانی نمی‌کند — کشف کلاسیک فعال است."
            Log.w(TAG, "BLE advertising unsupported on this device")
            return
        }

        val info = hostRoomInfoProvider?.invoke() ?: return
        val beaconBytes = BleRoomBeacon.encodePayload(info)
        Log.d(
            TAG,
            "Starting BLE advertise roomId=${info.roomId} primary=${BleRoomBeacon.primaryAdvertiseByteCount()}B scanResp=${BleRoomBeacon.scanResponseByteCount(beaconBytes)}B count=${info.playerCount}/${info.capacity} hands=${info.targetMatchPoints}"
        )

        stopBleAdvertising()
        bleAdvertiser = advertiser

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(false)
            .setTimeout(0)
            .build()

        val advertiseData = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addManufacturerData(BleRoomBeacon.MANUFACTURER_ID_MLD_TECH, beaconBytes)
            .build()

        try {
            @SuppressLint("MissingPermission")
            advertiser.startAdvertising(settings, advertiseData, scanResponse, bleAdvertiseCallback)
        } catch (sec: SecurityException) {
            Log.e(TAG, "BLE startAdvertising SecurityException", sec)
            _isBleAdvertising.value = false
        } catch (err: Throwable) {
            Log.w(TAG, "BLE startAdvertising failed: ${err.message}", err)
            _isBleAdvertising.value = false
            _bleStatusMessage.value = "پخش BLE شروع نشد: ${err.localizedMessage ?: "نامشخص"}"
        }
    }

    private fun stopBleAdvertising() {
        val adv = bleAdvertiser ?: return
        bleAdvertiser = null
        _isBleAdvertising.value = false
        if (!BluetoothPermissionHelper.hasAdvertisePermission(context)) return
        runCatching {
            @SuppressLint("MissingPermission")
            adv.stopAdvertising(bleAdvertiseCallback)
            Log.d(TAG, "BLE advertising stopped")
        }
    }

    /**
     * Ensures BOTH Host RFCOMM server sockets are accepting whenever the room is active.
     */
    fun resumeHostAcceptingIfNeeded() {
        if (!isHostMode || !isRoomActive) return
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return
        }
        if (acceptJob?.isActive != true) startHostAcceptLoop()
        if (insecureAcceptJob?.isActive != true) startHostInsecureAcceptLoop()
    }

    private fun startHostAcceptLoop() {
        val bt = adapter ?: return
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return
        }
        acceptJob?.cancel()
        acceptJob = scope.launch {
            try {
                cancelDiscoverySafely(bt)
                if (serverSocket == null) {
                    @SuppressLint("MissingPermission")
                    val created = bt.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
                    serverSocket = created
                    Log.d(TAG, "Secure BluetoothServerSocket CREATED for $SERVICE_NAME / $SERVICE_UUID")
                }
                while (isActive && isRoomActive) {
                    val socket = try {
                        serverSocket?.accept()
                    } catch (sec: SecurityException) {
                        reportSecurityException(sec)
                        break
                    } catch (err: Throwable) {
                        Log.w(TAG, "Secure serverSocket.accept() ended: ${err.message}")
                        null
                    } ?: break
                    dispatchAcceptedSocket(socket, "SECURE")
                }
            } catch (sec: SecurityException) {
                reportSecurityException(sec)
            } catch (err: Throwable) {
                Log.e(TAG, "Secure serverSocket creation/listen FAILED: ${err.javaClass.simpleName}: ${err.message}", err)
                if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                    reportSecurityException(err)
                } else if (isActive && isRoomActive && hostClients.isEmpty() && insecureServerSocket == null) {
                    _status.value = BtConnectionStatus.DISCONNECTED
                    _statusDetail.value = "خطا در ایجاد سرویس بلوتوث: ${err.localizedMessage ?: "نامشخص"}"
                }
            }
        }
    }

    /**
     * Dedicated INSECURE RFCOMM server socket answering `ROOM_INFO_REQUEST` probes without
     * triggering pairing dialogs on non-bonded phones, and accepting fallback gameplay sockets.
     */
    private fun startHostInsecureAcceptLoop() {
        val bt = adapter ?: return
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
        insecureAcceptJob?.cancel()
        insecureAcceptJob = scope.launch {
            try {
                if (insecureServerSocket == null) {
                    @SuppressLint("MissingPermission")
                    val created = bt.listenUsingInsecureRfcommWithServiceRecord(INFO_PROBE_SERVICE_NAME, INFO_PROBE_UUID)
                    insecureServerSocket = created
                    Log.d(TAG, "Insecure BluetoothServerSocket CREATED for $INFO_PROBE_SERVICE_NAME / $INFO_PROBE_UUID")
                }
                while (isActive && isRoomActive) {
                    val socket = try {
                        insecureServerSocket?.accept()
                    } catch (sec: SecurityException) {
                        Log.e(TAG, "Insecure accept SecurityException", sec)
                        break
                    } catch (err: Throwable) {
                        Log.w(TAG, "Insecure serverSocket.accept() ended: ${err.message}")
                        null
                    } ?: break
                    dispatchAcceptedSocket(socket, "INSECURE")
                }
            } catch (err: Throwable) {
                Log.w(TAG, "Insecure serverSocket listen failed: ${err.javaClass.simpleName}: ${err.message}")
            }
        }
    }

    private fun dispatchAcceptedSocket(socket: BluetoothSocket, channel: String) {
        val address = try {
            @SuppressLint("MissingPermission")
            val addr = socket.remoteDevice?.address
            addr?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        } catch (sec: SecurityException) {
            reportSecurityException(sec)
            UUID.randomUUID().toString()
        }
        val remoteName = try {
            @SuppressLint("MissingPermission")
            val name = socket.remoteDevice?.name
            name?.takeIf { it.isNotBlank() } ?: "بازیکن بلوتوثی"
        } catch (_: SecurityException) {
            "بازیکن بلوتوثی"
        }
        Log.d(TAG, "Accepted $channel socket from '$remoteName' ($address)")
        scope.launch {
            handleIncomingAcceptedSocket(address, remoteName, socket)
        }
    }

    private suspend fun handleIncomingAcceptedSocket(
        address: String,
        remoteName: String,
        socket: BluetoothSocket
    ) {
        val reader = try {
            BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
        } catch (_: Throwable) {
            runCatching { socket.close() }
            return
        }
        val writer = try {
            BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        } catch (_: Throwable) {
            runCatching { socket.close() }
            return
        }

        val watchdog = scope.launch {
            delay(3000L)
            runCatching { socket.close() }
        }
        val firstLine = try {
            reader.readLine()
        } catch (_: Throwable) {
            null
        } finally {
            watchdog.cancel()
        }

        if (firstLine == null) {
            runCatching { socket.close() }
            return
        }
        val firstEnv = BtEnvelope.decode(firstLine)
        if (firstEnv == null) {
            runCatching { socket.close() }
            return
        }

        if (firstEnv.type == BtMessageType.ROOM_INFO_REQUEST) {
            val info = hostRoomInfoProvider?.invoke()
            Log.d(TAG, "Answering ROOM_INFO_REQUEST for $address with room='${info?.roomName}'")
            if (info != null) {
                val reply = BtEnvelope(
                    seq = seqCounter.incrementAndGet(),
                    type = BtMessageType.ROOM_INFO_RESPONSE,
                    senderRole = currentRole,
                    payload = info.toPayload()
                )
                runCatching {
                    writer.write(reply.encode())
                    writer.newLine()
                    writer.flush()
                }
            }
            delay(160L)
            runCatching { writer.close() }
            runCatching { socket.close() }
            return
        }

        val isReconnect = hostClients.containsKey(address)
        if (isReconnect) {
            closeSession(hostClients.remove(address))
        }

        if (hostClients.size >= maxRemoteClients && firstEnv.type != BtMessageType.RECONNECT) {
            val reject = BtEnvelope(
                seq = seqCounter.incrementAndGet(),
                type = BtMessageType.ERROR_REJECT,
                senderRole = currentRole,
                payload = mapOf("reason" to "ظرفیت اتاق تکمیل است")
            )
            runCatching {
                writer.write(reject.encode())
                writer.newLine()
                writer.flush()
            }
            delay(100L)
            runCatching { writer.close() }
            runCatching { socket.close() }
            return
        }

        attachHostClientSocket(
            clientId = address,
            socket = socket,
            remoteName = remoteName,
            isReconnect = isReconnect || firstEnv.type == BtMessageType.RECONNECT,
            existingReader = reader,
            existingWriter = writer,
            initialEnvelope = firstEnv
        )
    }

    private fun attachHostClientSocket(
        clientId: String,
        socket: BluetoothSocket,
        remoteName: String,
        isReconnect: Boolean,
        existingReader: BufferedReader? = null,
        existingWriter: BufferedWriter? = null,
        initialEnvelope: BtEnvelope? = null
    ) {
        val writer = existingWriter ?: BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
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
            _statusDetail.value = "اتصال موفق: ${hostClients.size}/$maxRemoteClients دستگاه"
        }

        _clientEvents.tryEmit(BtClientEvent.Connected(clientId, remoteName, isReconnect))

        session.readerJob = scope.launch {
            var permissionStopped = false
            try {
                if (initialEnvelope != null && initialEnvelope.type != BtMessageType.HEARTBEAT) {
                    if (session.deduplicator.shouldAccept(initialEnvelope, senderKey = clientId)) {
                        _incomingMessages.emit(IncomingBtMessage(clientId = clientId, envelope = initialEnvelope))
                    }
                }
                val reader = existingReader ?: BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (isActive) {
                    if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                        reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                        permissionStopped = true
                        break
                    }
                    val line = reader.readLine() ?: break
                    val env = BtEnvelope.decode(line) ?: continue
                    session.lastHeartbeatAt = System.currentTimeMillis()
                    if (env.type == BtMessageType.HEARTBEAT) continue
                    if (session.deduplicator.shouldAccept(env, senderKey = clientId)) {
                        _incomingMessages.emit(IncomingBtMessage(clientId = clientId, envelope = env))
                    }
                }
            } catch (sec: SecurityException) {
                reportSecurityException(sec)
                permissionStopped = true
            } catch (err: Throwable) {
                if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                    reportSecurityException(err)
                    permissionStopped = true
                }
            }
            if (!permissionStopped) {
                handleHostClientDropped(clientId, "ارتباط با $remoteName قطع شد")
            }
        }
    }

    private fun startHostHeartbeatLoop() {
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = scope.launch {
            while (isActive && isRoomActive) {
                delay(3200L)
                if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                    reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                    continue
                }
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
        resumeHostAcceptingIfNeeded()
        refreshHostBeacon()
    }

    /**
     * GUEST: Runs BOTH:
     * 1. Full ~12s Bluetooth Classic Discovery (`ACTION_FOUND` + `ACTION_UUID` SDP)
     * 2. Parallel BLE Scan for HOKM ROYALE beacons (`SERVICE_UUID` + manufacturer ID `0x4D4C`)
     * Then probes discovered devices (BLE/SDP hits FIRST!) over insecure [INFO_PROBE_UUID]
     * to fetch the Host's exact real `roomName`, `hostName`, `roomId`, player count, and target hands.
     */
    fun startDiscovery(): Boolean {
        _status.value = BtConnectionStatus.CHECKING_PERMISSIONS
        _statusDetail.value = BtConnectionStatus.CHECKING_PERMISSIONS.persianLabel
        val bt = adapter
        if (bt == null) {
            _status.value = BtConnectionStatus.SEARCH_FAILED
            _statusDetail.value = "این دستگاه از بلوتوث پشتیبانی نمی‌کند"
            return false
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context) ||
            !BluetoothPermissionHelper.hasScanPermission(context)
        ) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
        _status.value = BtConnectionStatus.PREPARING_BLUETOOTH
        _statusDetail.value = BtConnectionStatus.PREPARING_BLUETOOTH.persianLabel
        if (!isBluetoothEnabled()) {
            _status.value = BtConnectionStatus.SEARCH_FAILED
            _statusDetail.value = "بلوتوث خاموش است — لطفاً آن را فعال کنید"
            return false
        }

        clearPermissionError()
        cancelProbing()
        stopBleAdvertising()
        stopBleScan()
        isHostMode = false
        isRoomActive = false
        discoveryFinishedFlag.set(false)
        currentRole = "GUEST"
        registerDiscoveryReceiverIfNeeded()

        val bondedList = loadBondedDevices()
        _discoveredDevices.value = bondedList
        _discoveredDeviceCount.value = bondedList.size
        _discoveredRooms.value = emptyList()
        bondedList.forEach { registerCandidate(it) }

        _status.value = BtConnectionStatus.SEARCHING
        _statusDetail.value = BtConnectionStatus.SEARCHING.persianLabel

        val bleStarted = startBleScan()

        val classicStarted = try {
            @SuppressLint("MissingPermission")
            val discovering = bt.isDiscovering
            if (discovering) {
                @SuppressLint("MissingPermission")
                bt.cancelDiscovery()
            }
            @SuppressLint("MissingPermission")
            val ok = bt.startDiscovery()
            Log.d(TAG, "Classic startDiscovery() -> $ok (bleStarted=$bleStarted, bonded=${bondedList.size})")
            ok
        } catch (sec: SecurityException) {
            Log.e(TAG, "startDiscovery SecurityException", sec)
            reportSecurityException(sec)
            false
        } catch (err: Throwable) {
            Log.w(TAG, "startDiscovery failed: ${err.message}", err)
            if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                reportSecurityException(err)
            }
            false
        }

        if (!classicStarted && !bleStarted && bondedList.isEmpty()) {
            _status.value = BtConnectionStatus.SEARCH_FAILED
            _statusDetail.value = "شروع جست‌وجوی بلوتوث ناموفق بود — دوباره تلاش کنید"
            return false
        }

        // Wait for the FULL Android Classic inquiry window (ACTION_DISCOVERY_FINISHED or 12.5s watchdog)
        // so nearby unpaired phones have plenty of time to respond to inquiry scan!
        discoveryWatchdogJob?.cancel()
        discoveryWatchdogJob = scope.launch {
            delay(CLASSIC_DISCOVERY_TIMEOUT_MS)
            if (!discoveryFinishedFlag.get() && !isHostMode && !isConnectingGuard.get()) {
                Log.d(TAG, "Discovery watchdog fired after ${CLASSIC_DISCOVERY_TIMEOUT_MS}ms")
                discoveryFinishedFlag.set(true)
                cancelDiscoverySafely(bt)
                stopBleScan()
                startProbeWorkerIfNeeded()
            }
        }

        if (!classicStarted) {
            // If Classic discovery couldn't start (e.g. emulator/OEM throttle), still let BLE scan run briefly before probing
            discoveryWatchdogJob?.cancel()
            discoveryWatchdogJob = scope.launch {
                delay(if (bleStarted) 4500L else 500L)
                discoveryFinishedFlag.set(true)
                stopBleScan()
                startProbeWorkerIfNeeded()
            }
        }

        return classicStarted || bleStarted || bondedList.isNotEmpty()
    }

    private fun startBleScan(): Boolean {
        val bt = adapter ?: return false
        if (!BluetoothPermissionHelper.hasScanPermission(context)) return false
        val scanner = try {
            @SuppressLint("MissingPermission")
            bt.bluetoothLeScanner
        } catch (_: Throwable) {
            null
        }
        if (scanner == null) {
            _isBleSupported.value = false
            _bleStatusMessage.value = "اسکن BLE در این دستگاه پشتیبانی نمی‌شود — جست‌وجوی کلاسیک فعال است."
            Log.w(TAG, "BLE scanner unavailable on this device")
            return false
        }

        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build(),
            ScanFilter.Builder()
                .setManufacturerData(
                    BleRoomBeacon.MANUFACTURER_ID_MLD_TECH,
                    byteArrayOf(BleRoomBeacon.PROTOCOL_VERSION)
                )
                .build()
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        return try {
            bleScanner = scanner
            @SuppressLint("MissingPermission")
            scanner.startScan(filters, settings, bleScanCallback)
            isBleScanning = true
            _bleStatusMessage.value = null
            Log.d(TAG, "BLE scan started with UUID=$SERVICE_UUID & mfgId=0x4D4C")
            true
        } catch (sec: SecurityException) {
            Log.e(TAG, "BLE startScan SecurityException", sec)
            isBleScanning = false
            false
        } catch (err: Throwable) {
            Log.w(TAG, "BLE startScan failed: ${err.message}")
            isBleScanning = false
            false
        }
    }

    private fun stopBleScan() {
        val scanner = bleScanner
        if (scanner != null && isBleScanning && BluetoothPermissionHelper.hasScanPermission(context)) {
            runCatching {
                @SuppressLint("MissingPermission")
                scanner.stopScan(bleScanCallback)
                Log.d(TAG, "BLE scan stopped")
            }
        }
        isBleScanning = false
        bleScanner = null
    }

    private fun handleBleScanResult(result: ScanResult) {
        if (isHostMode || isConnectingGuard.get()) return
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
        val record = result.scanRecord ?: return
        val mfgBytes = record.getManufacturerSpecificData(BleRoomBeacon.MANUFACTURER_ID_MLD_TECH) ?: return
        val device = result.device ?: return
        val address = try {
            @SuppressLint("MissingPermission")
            device.address
        } catch (_: Throwable) {
            null
        } ?: return

        val deviceName = try {
            @SuppressLint("MissingPermission")
            device.name?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        } ?: record.deviceName?.takeIf { it.isNotBlank() } ?: "میزبان حکم رویال"

        val decoded = BleRoomBeacon.decodePayload(mfgBytes, address, deviceName) ?: return
        val bonded = try {
            @SuppressLint("MissingPermission")
            device.bondState == BluetoothDevice.BOND_BONDED
        } catch (_: Throwable) {
            false
        }

        Log.d(
            TAG,
            "BLE BEACON MATCH addr=$address tag=${decoded.roomTagHex} count=${decoded.playerCount}/${decoded.capacity} hands=${decoded.targetMatchPoints} started=${decoded.isMatchStarted}"
        )

        bleMatchedAddresses.add(address)
        val item = DiscoveredDeviceItem(deviceName, address, bonded)
        addOrUpdateDevice(item)
        registerCandidate(item)

        // Show verified BLE beacon immediately while Classic discovery & RFCOMM metadata fetch run
        val alreadyConfirmed = _discoveredRooms.value.any {
            it.deviceAddress == address && !it.roomId.startsWith("ble_")
        }
        if (!alreadyConfirmed) {
            addOrUpdateRoom(decoded.toPlaceholderRoomSnapshot(bonded))
        }
        if (_status.value == BtConnectionStatus.SEARCHING || _status.value == BtConnectionStatus.DEVICE_FOUND) {
            _status.value = BtConnectionStatus.ROOM_FOUND
            _statusDetail.value = "اتاق بازی پیدا شد — در حال دریافت نام دقیق..."
        }
    }

    private fun registerCandidate(item: DiscoveredDeviceItem) {
        if (item.address.isBlank()) return
        val existing = probeCandidates[item.address]
        if (existing == null || (existing.name == "دستگاه بلوتوثی" && item.name != "دستگاه بلوتوثی")) {
            probeCandidates[item.address] = item
        }
    }

    private fun startProbeWorkerIfNeeded() {
        if (probeJob?.isActive == true) return
        probeJob = scope.launch {
            drainProbeQueue()
        }
    }

    private suspend fun drainProbeQueue() {
        val bt = adapter ?: return
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
        if (isConnectingGuard.get() || isHostMode) return

        cancelDiscoverySafely(bt)
        stopBleScan()

        // Priority order:
        // 1) BLE beacon-confirmed HOKM hosts
        // 2) SDP UUID-confirmed HOKM hosts
        // 3) Newly discovered unpaired devices
        // 4) Previously bonded devices (last, so old earbuds never stall host discovery!)
        val ordered = probeCandidates.values
            .filter { it.address !in probedAddresses }
            .sortedWith(
                compareBy<DiscoveredDeviceItem> {
                    when {
                        it.address in bleMatchedAddresses -> 0
                        it.address in sdpMatchedAddresses -> 1
                        !it.isBonded -> 2
                        else -> 3
                    }
                }
            )

        if (ordered.isEmpty()) {
            finishDiscoveryStatus()
            return
        }

        _isProbingRooms.value = true
        if (_discoveredRooms.value.isEmpty()) {
            _status.value = BtConnectionStatus.CHECKING_SERVICE
            _statusDetail.value = "در حال بررسی سرویس بازی روی ${ordered.size} دستگاه..."
        }
        Log.d(TAG, "Starting RFCOMM room probe for ${ordered.size} candidate(s)")

        try {
            for (candidate in ordered) {
                if (isConnectingGuard.get() || isHostMode) break
                if (!probedAddresses.add(candidate.address)) continue
                val info = probeSingleDeviceForRoomInfo(bt, candidate)
                if (info != null) {
                    Log.d(TAG, "ROOM CONFIRMED: '${info.roomName}' host='${info.hostName}' ${info.playerCount}/${info.capacity} hands=${info.targetMatchPoints} addr=${info.deviceAddress}")
                    addOrUpdateRoom(info)
                    _status.value = BtConnectionStatus.ROOM_FOUND
                    _statusDetail.value = "${_discoveredRooms.value.size} اتاق بازی پیدا شد"
                }
            }
        } finally {
            _isProbingRooms.value = false
            finishDiscoveryStatus()
        }
    }

    private fun finishDiscoveryStatus() {
        if (isConnectingGuard.get() || isHostMode) return
        if (_discoveredRooms.value.isNotEmpty()) {
            _status.value = BtConnectionStatus.ROOM_FOUND
            _statusDetail.value = "${_discoveredRooms.value.size} اتاق بازی پیدا شد"
        } else {
            _status.value = BtConnectionStatus.SEARCH_FAILED
            _statusDetail.value = BleRoomBeacon.NO_ROOMS_FOUND_PERSIAN
        }
    }

    /**
     * Probes one device for HOKM ROYALE room metadata using the dedicated INSECURE [INFO_PROBE_UUID]
     * first (matches Host's insecure server socket — zero pairing popups, zero security mismatch),
     * then falls back to insecure [SERVICE_UUID] for backward compatibility.
     */
    private suspend fun probeSingleDeviceForRoomInfo(
        bt: BluetoothAdapter,
        candidate: DiscoveredDeviceItem
    ): RoomInfoSnapshot? {
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return null
        val probeUuids = listOf(INFO_PROBE_UUID, SERVICE_UUID)
        for (uuid in probeUuids) {
            var socket: BluetoothSocket? = null
            val timeoutJob = scope.launch {
                delay(PROBE_SOCKET_TIMEOUT_MS)
                runCatching { socket?.close() }
            }
            val result = try {
                cancelDiscoverySafely(bt)
                @SuppressLint("MissingPermission")
                val device = bt.getRemoteDevice(candidate.address)
                @SuppressLint("MissingPermission")
                val probeSocket = device.createInsecureRfcommSocketToServiceRecord(uuid)
                socket = probeSocket
                @SuppressLint("MissingPermission")
                probeSocket.connect()

                val writer = BufferedWriter(OutputStreamWriter(probeSocket.outputStream, Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(probeSocket.inputStream, Charsets.UTF_8))
                val req = BtEnvelope(
                    seq = seqCounter.incrementAndGet(),
                    type = BtMessageType.ROOM_INFO_REQUEST,
                    senderRole = "PROBE"
                )
                writer.write(req.encode())
                writer.newLine()
                writer.flush()

                val line = reader.readLine()
                val env = line?.let { BtEnvelope.decode(it) }
                if (env != null && env.type == BtMessageType.ROOM_INFO_RESPONSE) {
                    RoomInfoSnapshot.fromPayload(
                        map = env.payload,
                        deviceAddress = candidate.address,
                        deviceName = candidate.name,
                        isBonded = candidate.isBonded
                    )
                } else {
                    Log.d(TAG, "Probe ${candidate.address} ($uuid): unexpected/empty reply")
                    null
                }
            } catch (sec: SecurityException) {
                Log.e(TAG, "Probe ${candidate.address} SecurityException", sec)
                reportSecurityException(sec)
                return null
            } catch (err: Throwable) {
                Log.d(TAG, "Probe ${candidate.address} (${candidate.name}) uuid=$uuid failed: ${err.javaClass.simpleName}: ${err.message}")
                null
            } finally {
                timeoutJob.cancel()
                runCatching { socket?.close() }
            }
            if (result != null) return result
        }
        return null
    }

    private fun cancelProbing() {
        discoveryWatchdogJob?.cancel()
        discoveryWatchdogJob = null
        probeJob?.cancel()
        probeJob = null
        probeCandidates.clear()
        probedAddresses.clear()
        bleMatchedAddresses.clear()
        sdpMatchedAddresses.clear()
        sdpRequestedAddresses.clear()
        _isProbingRooms.value = false
    }

    private fun addOrUpdateRoom(room: RoomInfoSnapshot) {
        val current = _discoveredRooms.value.toMutableList()
        val roomTag = if (room.roomId.startsWith("ble_")) {
            room.roomId.removePrefix("ble_")
        } else {
            BleRoomBeacon.bytesToHex(BleRoomBeacon.roomIdTagBytes(room.roomId))
        }
        val idx = current.indexOfFirst { existing ->
            existing.deviceAddress == room.deviceAddress ||
                (room.roomId.isNotBlank() && existing.roomId == room.roomId) ||
                (existing.roomId.startsWith("ble_") && existing.roomId.removePrefix("ble_") == roomTag)
        }
        if (idx >= 0) {
            val prev = current[idx]
            // Never overwrite a full RFCOMM-confirmed room name with a BLE placeholder
            if (!prev.roomId.startsWith("ble_") && room.roomId.startsWith("ble_")) return
            current[idx] = room
        } else {
            current.add(room)
        }
        _discoveredRooms.value = current
    }

    /**
     * GUEST: Connects to a discovered HOKM ROYALE room after verifying it can be joined
     * (or matches a room being reconnected to).
     */
    fun connectToRoom(room: RoomInfoSnapshot, allowReconnectRoomId: String? = null): Boolean {
        val isReconnectTarget = (!allowReconnectRoomId.isNullOrBlank() && allowReconnectRoomId == room.roomId) ||
            room.hasReconnectableSeat
        if (!room.canJoin && !isReconnectTarget) {
            _statusDetail.value = if (room.isMatchStarted) "این بازی قبلاً شروع شده است" else "ظرفیت این اتاق تکمیل است"
            return false
        }
        return connectToDevice(room.deviceAddress, room.roomName)
    }

    internal fun handleBondStateChanged(address: String, previousState: Int, newState: Int) {
        val expected = pendingConnectAddress
        if (expected == null || address != expected) return
        when (newState) {
            BluetoothDevice.BOND_BONDING -> {
                sawBondingState.set(true)
                _status.value = BtConnectionStatus.WAITING_CONFIRMATION
                _statusDetail.value = "در انتظار تأیید جفت‌سازی در سیستم‌عامل اندروید..."
            }
            BluetoothDevice.BOND_BONDED -> {
                sawBondingState.set(false)
                _status.value = BtConnectionStatus.CONNECTING
                _statusDetail.value = "جفت‌سازی انجام شد — در حال اتصال به میزبان..."
                pendingBondDeferred?.complete(BondOutcome.BONDED)
            }
            BluetoothDevice.BOND_NONE -> {
                if (previousState == BluetoothDevice.BOND_BONDING || sawBondingState.get()) {
                    sawBondingState.set(false)
                    _status.value = BtConnectionStatus.DISCONNECTED
                    _statusDetail.value = "جفت‌سازی بلوتوث رد یا لغو شد — برای تلاش مجدد روی «پیوستن» بزنید"
                    pendingBondDeferred?.complete(BondOutcome.REJECTED_OR_FAILED)
                }
            }
        }
    }

    internal fun beginBondAwaitForTest(address: String): CompletableDeferred<BondOutcome> {
        pendingConnectAddress = address
        sawBondingState.set(false)
        val deferred = CompletableDeferred<BondOutcome>()
        pendingBondDeferred = deferred
        return deferred
    }

    /**
     * GUEST: Connects to the selected Host Bluetooth device via RFCOMM socket.
     * Always stops BLE scan & Classic discovery before connecting, handles standard OS pairing
     * dialogs gracefully via `ACTION_BOND_STATE_CHANGED`, and falls back to the Host's dedicated
     * insecure [INFO_PROBE_UUID] socket if secure RFCOMM fails on strict unpaired OEM stacks.
     */
    fun connectToDevice(address: String, displayName: String): Boolean {
        val bt = adapter
        if (bt == null) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "این دستگاه از بلوتوث پشتیبانی نمی‌کند"
            return false
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
        if (!isBluetoothEnabled()) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "ابتدا بلوتوث را روشن کنید"
            return false
        }
        if (!isConnectingGuard.compareAndSet(false, true)) {
            Log.d(TAG, "Ignoring duplicate connectToDevice while already connecting")
            return false
        }

        clearPermissionError()
        cancelProbing()
        stopBleScan()
        closeSocketsOnly()
        registerDiscoveryReceiverIfNeeded()
        isHostMode = false
        isRoomActive = true
        seqCounter.set(0L)
        currentRole = "GUEST"
        lastRemoteAddress = address
        pendingConnectAddress = address
        _status.value = BtConnectionStatus.CONNECTING
        _statusDetail.value = "در حال اتصال به میزبان ($displayName)..."
        Log.d(TAG, "connectToDevice addr=$address name='$displayName'")

        scope.launch {
            try {
                cancelDiscoverySafely(bt)
                delay(220L)
                @SuppressLint("MissingPermission")
                val device = bt.getRemoteDevice(address)
                @SuppressLint("MissingPermission")
                val initialBondState = device.bondState
                val strategy = decidePairingStrategy(initialBondState)

                if (strategy != PairingStrategy.CONNECT_DIRECT) {
                    val bondDeferred = CompletableDeferred<BondOutcome>()
                    pendingBondDeferred = bondDeferred
                    sawBondingState.set(strategy == PairingStrategy.AWAIT_EXISTING_BOND)
                    _status.value = BtConnectionStatus.WAITING_CONFIRMATION
                    _statusDetail.value = if (strategy == PairingStrategy.AWAIT_EXISTING_BOND) {
                        "در انتظار تکمیل جفت‌سازی در سیستم‌عامل اندروید..."
                    } else {
                        "در حال ارسال درخواست جفت‌سازی بلوتوث..."
                    }

                    if (strategy == PairingStrategy.REQUEST_BOND) {
                        val started = try {
                            @SuppressLint("MissingPermission")
                            val ok = device.createBond()
                            ok
                        } catch (sec: SecurityException) {
                            reportSecurityException(sec)
                            return@launch
                        } catch (err: Throwable) {
                            Log.w(TAG, "createBond failed: ${err.javaClass.simpleName}: ${err.message}")
                            if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                                reportSecurityException(err)
                                return@launch
                            }
                            false
                        }
                        if (!started) {
                            @SuppressLint("MissingPermission")
                            val postState = device.bondState
                            if (postState == BluetoothDevice.BOND_BONDED) {
                                bondDeferred.complete(BondOutcome.BONDED)
                            } else if (postState == BluetoothDevice.BOND_BONDING) {
                                sawBondingState.set(true)
                            } else {
                                _status.value = BtConnectionStatus.DISCONNECTED
                                _statusDetail.value = "شروع درخواست جفت‌سازی انجام نشد — می‌توانید دوباره تلاش کنید"
                                return@launch
                            }
                        } else {
                            sawBondingState.set(true)
                            @SuppressLint("MissingPermission")
                            if (device.bondState == BluetoothDevice.BOND_BONDED) {
                                bondDeferred.complete(BondOutcome.BONDED)
                            }
                        }
                    }

                    val outcome = withTimeoutOrNull(BOND_TIMEOUT_MS) { bondDeferred.await() }
                        ?: BondOutcome.TIMEOUT
                    pendingBondDeferred = null
                    sawBondingState.set(false)

                    when (outcome) {
                        BondOutcome.BONDED -> {
                            Log.d(TAG, "Pairing confirmed for $address — proceeding to RFCOMM connect")
                            _status.value = BtConnectionStatus.CONNECTING
                            _statusDetail.value = "جفت‌سازی انجام شد — در حال اتصال به میزبان..."
                            delay(300L)
                        }
                        BondOutcome.REJECTED_OR_FAILED -> {
                            _status.value = BtConnectionStatus.DISCONNECTED
                            _statusDetail.value = "جفت‌سازی بلوتوث رد یا لغو شد — برای تلاش مجدد روی «پیوستن» بزنید"
                            return@launch
                        }
                        BondOutcome.TIMEOUT -> {
                            _status.value = BtConnectionStatus.DISCONNECTED
                            _statusDetail.value = "مهلت تأیید جفت‌سازی به پایان رسید — می‌توانید دوباره تلاش کنید"
                            return@launch
                        }
                        BondOutcome.START_FAILED -> {
                            _status.value = BtConnectionStatus.DISCONNECTED
                            _statusDetail.value = "شروع درخواست جفت‌سازی انجام نشد — می‌توانید دوباره تلاش کنید"
                            return@launch
                        }
                    }
                }

                // After bond is confirmed (or already bonded), try secure gameplay RFCOMM first,
                // then insecure fallback socket if the OEM stack rejects secure UUID SDP.
                val attempts: List<Pair<UUID, Boolean>> = listOf(
                    SERVICE_UUID to true,
                    INFO_PROBE_UUID to false
                )

                var connectedSocket: BluetoothSocket? = null
                var lastErr: Throwable? = null
                for ((uuid, isSecure) in attempts) {
                    try {
                        Log.d(TAG, "Trying RFCOMM connect addr=$address uuid=$uuid secure=$isSecure")
                        @SuppressLint("MissingPermission")
                        val candidateSocket = if (isSecure) {
                            device.createRfcommSocketToServiceRecord(uuid)
                        } else {
                            device.createInsecureRfcommSocketToServiceRecord(uuid)
                        }
                        @SuppressLint("MissingPermission")
                        candidateSocket.connect()
                        connectedSocket = candidateSocket
                        Log.d(TAG, "RFCOMM CONNECTED addr=$address uuid=$uuid secure=$isSecure")
                        break
                    } catch (sec: SecurityException) {
                        reportSecurityException(sec)
                        return@launch
                    } catch (err: Throwable) {
                        lastErr = err
                        Log.w(TAG, "RFCOMM attempt failed uuid=$uuid secure=$isSecure: ${err.javaClass.simpleName}: ${err.message}")
                        if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                            reportSecurityException(err)
                            return@launch
                        }
                    }
                }

                if (connectedSocket != null) {
                    attachGuestSocket(connectedSocket, displayName)
                } else {
                    _status.value = BtConnectionStatus.DISCONNECTED
                    _statusDetail.value = if (lastErr != null) {
                        "اتصال ناموفق — مطمئن شوید میزبان اتاق را ایجاد کرده و قابل شناسایی است (${lastErr.javaClass.simpleName})"
                    } else {
                        "اتصال ناموفق — مطمئن شوید میزبان اتاق را ایجاد کرده است"
                    }
                }
            } finally {
                pendingBondDeferred?.cancel()
                pendingBondDeferred = null
                sawBondingState.set(false)
                pendingConnectAddress = null
                isConnectingGuard.set(false)
            }
        }
        return true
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
            var permissionStopped = false
            try {
                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (isActive) {
                    if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                        reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                        permissionStopped = true
                        break
                    }
                    val line = reader.readLine() ?: break
                    val env = BtEnvelope.decode(line) ?: continue
                    session.lastHeartbeatAt = System.currentTimeMillis()
                    if (env.type == BtMessageType.HEARTBEAT) continue
                    if (session.deduplicator.shouldAccept(env, senderKey = HOST_CLIENT_ID)) {
                        _incomingMessages.emit(IncomingBtMessage(clientId = HOST_CLIENT_ID, envelope = env))
                    }
                }
            } catch (sec: SecurityException) {
                reportSecurityException(sec)
                permissionStopped = true
            } catch (err: Throwable) {
                if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                    reportSecurityException(err)
                    permissionStopped = true
                }
            }
            if (!permissionStopped) {
                handleGuestSocketLost("ارتباط با میزبان قطع شد")
            }
        }

        guestHeartbeatJob?.cancel()
        guestHeartbeatJob = scope.launch {
            while (isActive && isRoomActive) {
                delay(3200L)
                if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                    reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                    continue
                }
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
        attemptReconnect(isHost = false)
    }

    /**
     * Attempts automatic reconnection after an unexpected drop.
     */
    fun attemptReconnect(isHost: Boolean) {
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return
        }
        if (!isBluetoothEnabled()) {
            _status.value = BtConnectionStatus.DISCONNECTED
            _statusDetail.value = "بلوتوث خاموش است — لطفاً برای اتصال مجدد آن را روشن کنید"
            return
        }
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
                if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                    reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                    return@launch
                }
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
        refreshHostBeacon()
    }

    fun sendTo(clientId: String, type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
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

    fun broadcast(type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        if (!isHostMode) return send(type, payload)
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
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

    fun send(type: BtMessageType, payload: Map<String, String> = emptyMap()): Boolean {
        if (isHostMode) return broadcast(type, payload)
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
            return false
        }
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
            try {
                if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
                    reportMissingPermissions(BluetoothPermissionHelper.missingLobbyPermissions(context))
                    return@launch
                }
                synchronized(session.writer) {
                    session.writer.write(envelope.encode())
                    session.writer.newLine()
                    session.writer.flush()
                }
            } catch (sec: SecurityException) {
                reportSecurityException(sec)
            } catch (err: Throwable) {
                if (BluetoothPermissionHelper.isPermissionSecurityError(err)) {
                    reportSecurityException(err)
                } else {
                    onFailure()
                }
            }
        }
    }

    private fun cancelDiscoverySafely(bt: BluetoothAdapter?) {
        if (bt == null) return
        if (!BluetoothPermissionHelper.hasScanPermission(context)) return
        try {
            @SuppressLint("MissingPermission")
            bt.cancelDiscovery()
        } catch (_: SecurityException) {
            // Do not crash or tear down connections when cancelling discovery without scan permission
        } catch (_: Throwable) {
            // Ignore non-fatal adapter cancel errors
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
        if (idx >= 0) {
            val prev = current[idx]
            current[idx] = if (prev.name != "دستگاه بلوتوثی" && item.name == "دستگاه بلوتوثی") prev.copy(isBonded = item.isBonded) else item
        } else {
            current.add(item)
        }
        _discoveredDevices.value = current
        _discoveredDeviceCount.value = current.size
    }

    private fun registerStateReceiverIfNeeded() {
        if (stateReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(stateChangeReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(stateChangeReceiver, filter)
            }
            stateReceiverRegistered = true
        }
    }

    private fun registerDiscoveryReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_UUID)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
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
        insecureAcceptJob?.cancel()
        insecureAcceptJob = null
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
        runCatching { insecureServerSocket?.close() }
        insecureServerSocket = null
        _connectedClientCount.value = 0
    }

    fun sendLeaveAndDisconnect(
        roomId: String,
        playerId: String,
        isHostClosing: Boolean,
        reason: String = "",
        permanent: Boolean = true
    ) {
        val type = if (isHostClosing) BtMessageType.ROOM_CLOSED else BtMessageType.LEAVE_ROOM
        val payload = mapOf(
            "roomId" to roomId,
            "playerId" to playerId,
            "reason" to reason,
            "permanent" to permanent.toString()
        )
        scope.launch {
            runCatching {
                if (isHostClosing) {
                    broadcastImmediate(type, payload)
                } else {
                    sendImmediateToHost(type, payload)
                }
            }
            delay(160L)
            disconnectAndReset()
        }
    }

    private fun broadcastImmediate(type: BtMessageType, payload: Map<String, String>) {
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
        hostClients.values.toList().forEach { session ->
            val env = BtEnvelope(seq = seqCounter.incrementAndGet(), type = type, senderRole = currentRole, payload = payload)
            runCatching {
                synchronized(session.writer) {
                    session.writer.write(env.encode())
                    session.writer.newLine()
                    session.writer.flush()
                }
            }
        }
    }

    private fun sendImmediateToHost(type: BtMessageType, payload: Map<String, String>) {
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return
        val gs = guestSession ?: return
        val env = BtEnvelope(seq = seqCounter.incrementAndGet(), type = type, senderRole = currentRole, payload = payload)
        runCatching {
            synchronized(gs.writer) {
                gs.writer.write(env.encode())
                gs.writer.newLine()
                gs.writer.flush()
            }
        }
    }

    fun disconnectAndReset() {
        isRoomActive = false
        hostRoomInfoProvider = null
        reconnectJob?.cancel()
        cancelProbing()
        stopBleAdvertising()
        stopBleScan()
        isConnectingGuard.set(false)
        pendingBondDeferred?.cancel()
        pendingBondDeferred = null
        sawBondingState.set(false)
        pendingConnectAddress = null
        _discoverableRejected.value = false
        closeSocketsOnly()
        cancelDiscoverySafely(adapter)
        _status.value = BtConnectionStatus.IDLE
        _statusDetail.value = ""
        _peerDeviceName.value = null
        _discoveredRooms.value = emptyList()
        _bleStatusMessage.value = null
        seqCounter.set(0L)
    }

    fun release() {
        disconnectAndReset()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(discoveryReceiver) }
            receiverRegistered = false
        }
        if (stateReceiverRegistered) {
            runCatching { context.unregisterReceiver(stateChangeReceiver) }
            stateReceiverRegistered = false
        }
        scope.cancel()
    }
}
