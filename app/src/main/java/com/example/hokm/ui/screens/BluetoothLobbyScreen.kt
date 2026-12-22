package com.example.hokm.ui.screens

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hokm.bluetooth.BleRoomBeacon
import com.example.hokm.bluetooth.BluetoothClassicManager
import com.example.hokm.bluetooth.BluetoothPermissionHelper
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.DiscoveredDeviceItem
import com.example.hokm.bluetooth.RoomInfoSnapshot
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.toPersianDigits
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.components.AvatarBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SuccessEmerald

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun BluetoothLobbyScreen(
    role: BtLobbyRole,
    roomMode: BtRoomMode,
    roomName: String,
    roomState: BtRoomState?,
    status: BtConnectionStatus,
    statusDetail: String,
    difficulty: Difficulty,
    isBluetoothSupported: Boolean,
    isBluetoothEnabled: Boolean,
    discoveredDevices: List<DiscoveredDeviceItem>,
    remoteAvatarBitmaps: Map<PlayerSeat, Bitmap>,
    playerName: String,
    playerAvatarId: Int,
    playerCustomAvatarPath: String?,
    onSelectRoomMode: (BtRoomMode) -> Unit,
    onRoomNameChanged: (String) -> Unit,
    onSelectHost: () -> Unit,
    onSelectGuest: () -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onConnectDevice: (DiscoveredDeviceItem) -> Unit,
    onStartMatchAsHost: () -> Unit,
    onRetryConnect: () -> Unit,
    onBack: () -> Unit,
    targetHands: Int = BtRoomState.DEFAULT_HAND_COUNT,
    isMatchStarted: Boolean = false,
    discoveredRooms: List<RoomInfoSnapshot> = emptyList(),
    isProbingRooms: Boolean = false,
    showLeaveRoomConfirm: Boolean = false,
    onSelectTargetHands: (Int) -> Unit = {},
    onConnectRoom: (RoomInfoSnapshot) -> Unit = {},
    onRequestLeaveRoom: () -> Unit = {},
    onDismissLeaveRoom: () -> Unit = {},
    onConfirmLeaveRoom: () -> Unit = {},
    permissionErrorMessage: String? = null,
    isDiscoverable: Boolean = false,
    discoverableRejected: Boolean = false,
    isBleAdvertising: Boolean = false,
    bleStatusMessage: String? = null,
    discoveredDeviceCount: Int = discoveredDevices.size,
    onHostDiscoverableResult: (approved: Boolean, durationSec: Int) -> Unit = { _, _ -> },
    onCheckBluetoothEnabled: () -> Boolean = { isBluetoothEnabled },
    onRefreshBluetoothState: () -> Unit = {},
    onPermissionDenied: (List<String>) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val checkBtEnabledLive by rememberUpdatedState(onCheckBluetoothEnabled)
    val requiredRuntimePerms = remember { BluetoothPermissionHelper.requiredRuntimePermissions() }

    var permissionsGranted by remember {
        mutableStateOf(BluetoothPermissionHelper.hasAllLobbyPermissions(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var missingDetailsText by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingRequiresScan by remember { mutableStateOf(false) }

    fun syncPermissionSnapshot() {
        val granted = BluetoothPermissionHelper.hasAllLobbyPermissions(context)
        permissionsGranted = granted
        if (granted) {
            permissionDeniedOnce = false
            permanentlyDenied = false
            missingDetailsText = null
        }
        onRefreshBluetoothState()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncPermissionSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        syncPermissionSnapshot()
        val action = pendingAction
        pendingAction = null
        val enabledAfterDialog = result.resultCode == Activity.RESULT_OK || checkBtEnabledLive()
        if (action != null && enabledAfterDialog && BluetoothPermissionHelper.hasConnectPermission(context)) {
            action.invoke()
        }
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        syncPermissionSnapshot()
        val approved = result.resultCode != Activity.RESULT_CANCELED
        val duration = when {
            result.resultCode > 0 -> result.resultCode
            result.resultCode == Activity.RESULT_OK -> BluetoothClassicManager.DISCOVERABLE_DURATION_SEC
            else -> 0
        }
        onHostDiscoverableResult(approved, duration)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val allRequestedGranted = BluetoothPermissionHelper.areAllRequestedGranted(
            context = context,
            requested = requiredRuntimePerms,
            result = result
        )
        val hasAllNow = allRequestedGranted && BluetoothPermissionHelper.hasAllLobbyPermissions(context)
        val canProceedWithPending = BluetoothPermissionHelper.hasConnectPermission(context) &&
            (!pendingRequiresScan || BluetoothPermissionHelper.hasScanPermission(context))
        permissionsGranted = hasAllNow
        onRefreshBluetoothState()

        val action = pendingAction
        if (hasAllNow || (action != null && canProceedWithPending)) {
            if (hasAllNow) {
                permissionDeniedOnce = false
                permanentlyDenied = false
                missingDetailsText = null
            }
            if (action != null) {
                pendingRequiresScan = false
                val liveEnabled = checkBtEnabledLive()
                if (!liveEnabled && BluetoothPermissionHelper.hasConnectPermission(context)) {
                    runCatching {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }.onFailure {
                        pendingAction = null
                    }
                } else {
                    pendingAction = null
                    action.invoke()
                }
            }
        } else {
            pendingAction = null
            pendingRequiresScan = false
            permissionDeniedOnce = true
            val missing = BluetoothPermissionHelper.missingLobbyPermissions(context)
            missingDetailsText = BluetoothPermissionHelper.describeMissingPermissionsPersian(missing)
            val activity = context.findActivity()
            permanentlyDenied = activity != null && requiredRuntimePerms.any { perm ->
                !BluetoothPermissionHelper.isGranted(context, perm) &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
            }
            onPermissionDenied(missing)
        }
    }

    fun requestBluetoothPermissions() {
        runCatching {
            permissionLauncher.launch(requiredRuntimePerms)
        }.onFailure {
            permissionDeniedOnce = true
            missingDetailsText = BluetoothPermissionHelper.describeMissingPermissionsPersian(
                BluetoothPermissionHelper.missingLobbyPermissions(context)
            )
        }
    }

    fun openAppSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun runWithBtChecks(
        requireScan: Boolean = false,
        requireAdvertise: Boolean = false,
        action: () -> Unit
    ) {
        val connectOk = BluetoothPermissionHelper.hasConnectPermission(context)
        val scanOk = !requireScan || BluetoothPermissionHelper.hasScanPermission(context)
        val advertiseOk = !requireAdvertise || BluetoothPermissionHelper.hasAdvertisePermission(context)
        if (!connectOk || !scanOk || !advertiseOk) {
            pendingAction = action
            pendingRequiresScan = requireScan
            requestBluetoothPermissions()
            return
        }
        onRefreshBluetoothState()
        if (!checkBtEnabledLive()) {
            pendingAction = action
            pendingRequiresScan = requireScan
            runCatching {
                enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }.onFailure {
                pendingAction = null
                pendingRequiresScan = false
            }
            return
        }
        action()
    }

    val effectiveRoomState = roomState ?: BtRoomState(
        roomMode = roomMode,
        roomName = roomName,
        hostName = playerName.ifBlank { "میزبان" },
        difficulty = difficulty,
        players = buildPlaceholderPlayers(roomMode, playerName.ifBlank { "میزبان" }, playerAvatarId),
        targetMatchPoints = targetHands,
        isMatchStarted = isMatchStarted
    )

    SubScreenScaffold(title = "بازی بلوتوثی", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- 1) Live Connection Status Banner ---
            BtStatusBanner(
                status = status,
                detail = statusDetail.ifEmpty { status.persianLabel }
            )

            // --- 2) TWO BLUETOOTH MODES SELECTOR ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EmeraldSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "انتخاب نوع بازی بلوتوثی",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldHighlight
                    )
                    BtModeOptionCard(
                        mode = BtRoomMode.TWO_PLAYER_AI,
                        selected = roomMode == BtRoomMode.TWO_PLAYER_AI,
                        icon = Icons.Rounded.Psychology,
                        testTag = "bt_mode_2p_ai",
                        onClick = { onSelectRoomMode(BtRoomMode.TWO_PLAYER_AI) }
                    )
                    BtModeOptionCard(
                        mode = BtRoomMode.FOUR_PLAYER_REAL,
                        selected = roomMode == BtRoomMode.FOUR_PLAYER_REAL,
                        icon = Icons.Rounded.Groups,
                        testTag = "bt_mode_4p_real",
                        onClick = { onSelectRoomMode(BtRoomMode.FOUR_PLAYER_REAL) }
                    )
                }
            }

            if (!isBluetoothSupported) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldSurface,
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "این دستگاه یا شبیه‌ساز سخت‌افزار بلوتوث ندارد. برای اتصال واقعی، اپلیکیشن را روی گوشی‌های اندرویدی دارای بلوتوث نصب کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryText,
                        modifier = Modifier.padding(14.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!permissionsGranted || !permissionErrorMessage.isNullOrBlank()) {
                val cardText = permissionErrorMessage
                    ?: missingDetailsText
                    ?: if (permissionDeniedOnce) {
                        "مجوز بلوتوث رد شد. برای جستجو و اتصال به گوشی‌های دیگر بدون خطا، لطفاً دوباره دسترسی را فعال کنید."
                    } else {
                        "برای جستجو و اتصال به گوشی‌های دیگر، اجازه دسترسی بلوتوث را صادر کنید."
                    }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (permissionDeniedOnce || !permissionErrorMessage.isNullOrBlank()) DangerRed.copy(alpha = 0.6f)
                        else RoyalGold.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.testTag("bt_permission_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (permissionDeniedOnce || !permissionErrorMessage.isNullOrBlank()) {
                                "دسترسی بلوتوث صادر نشده است"
                            } else {
                                "نیاز به دسترسی بلوتوث"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (permissionDeniedOnce || !permissionErrorMessage.isNullOrBlank()) DangerRed else GoldHighlight
                        )
                        Text(
                            text = cardText,
                            style = MaterialTheme.typography.bodySmall,
                            color = IvoryTextMuted
                        )
                        Button(
                            onClick = { requestBluetoothPermissions() },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bt_grant_permission_button")
                        ) {
                            Text(
                                text = if (permissionDeniedOnce) "درخواست مجدد دسترسی بلوتوث" else "فعال‌سازی دسترسی بلوتوث",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (permanentlyDenied || !permissionErrorMessage.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { openAppSettings() },
                                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bt_open_app_settings_button")
                            ) {
                                Text("باز کردن تنظیمات برنامه", color = IvoryText, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // --- 3) Primary Create / Join Room Action Cards ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoleActionCard(
                    title = "ایجاد اتاق",
                    subtitle = "Create Room",
                    icon = Icons.Rounded.PhonelinkSetup,
                    selected = role == BtLobbyRole.HOST,
                    testTag = "bt_create_room_button",
                    onClick = {
                        runWithBtChecks(requireScan = false, requireAdvertise = true) {
                            onSelectHost()
                            if (BluetoothPermissionHelper.hasAdvertisePermission(context)) {
                                runCatching {
                                    val discoverableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                        putExtra(
                                            BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,
                                            BluetoothClassicManager.DISCOVERABLE_DURATION_SEC
                                        )
                                    }
                                    discoverableLauncher.launch(discoverableIntent)
                                }.onFailure {
                                    onHostDiscoverableResult(false, 0)
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                RoleActionCard(
                    title = "پیوستن به اتاق",
                    subtitle = "Join Room",
                    icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                    selected = role == BtLobbyRole.GUEST,
                    testTag = "bt_join_room_button",
                    onClick = { runWithBtChecks(requireScan = true) { onSelectGuest() } },
                    modifier = Modifier.weight(1f)
                )
            }

            // --- 4) HOST ROOM LOBBY PANEL ---
            if (role == BtLobbyRole.HOST) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.42f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Room name input
                        OutlinedTextField(
                            value = roomName,
                            onValueChange = { onRoomNameChanged(it.take(22)) },
                            label = { Text("نام اتاق", color = GoldHighlight) },
                            leadingIcon = { Icon(Icons.Rounded.MeetingRoom, contentDescription = null, tint = GoldHighlight) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RoyalGold,
                                unfocusedBorderColor = GoldDeep.copy(alpha = 0.5f),
                                focusedTextColor = IvoryText,
                                unfocusedTextColor = IvoryText,
                                cursorColor = GoldHighlight
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bt_room_name_input")
                        )

                        // Full Room Lobby Roster Card
                        RoomRosterCard(
                            roomState = effectiveRoomState,
                            mySeat = PlayerSeat.SOUTH,
                            playerCustomAvatarPath = playerCustomAvatarPath,
                            remoteAvatarBitmaps = remoteAvatarBitmaps
                        )

                        // Discoverability warning & live status
                        if (discoverableRejected) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DangerRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("bt_discoverable_warning")
                            ) {
                                Text(
                                    text = "درخواست قابل‌شناسایی شدن گوشی رد شد. بدون تأیید آن، سایر گوشی‌ها ممکن است اتاق شما را پیدا نکنند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFB4BC),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else if (isDiscoverable || isBleAdvertising) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SuccessEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.65f)),
                                modifier = Modifier.testTag("bt_discoverable_active_badge")
                            ) {
                                val modeText = when {
                                    isDiscoverable && isBleAdvertising -> "اتاق قابل کشف است (کلاسیک + BLE)"
                                    isBleAdvertising -> "پخش BLE فعال است — برای سازگاری کامل کلاسیک را هم فعال کنید"
                                    else -> "گوشی در حالت قابل‌شناسایی کلاسیک قرار دارد"
                                }
                                Text(
                                    text = modeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessEmerald,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        if (!bleStatusMessage.isNullOrBlank()) {
                            Text(
                                text = bleStatusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = IvoryTextMuted
                            )
                        }

                        // Make discoverable again helper (300 seconds — Android max standard duration)
                        OutlinedButton(
                            onClick = {
                                runWithBtChecks(requireAdvertise = true) {
                                    runCatching {
                                        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                            putExtra(
                                                BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,
                                                BluetoothClassicManager.DISCOVERABLE_DURATION_SEC
                                            )
                                        }
                                        discoverableLauncher.launch(intent)
                                    }.onFailure {
                                        onHostDiscoverableResult(false, 0)
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bt_discoverable_button")
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = GoldHighlight)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("قابل شناسایی کردن گوشی (۳۰۰ ثانیه)", color = IvoryText, style = MaterialTheme.typography.labelMedium)
                        }

                        // AI difficulty selector ONLY when in 2P+2AI mode (ZERO AI in 4P!)
                        if (roomMode == BtRoomMode.TWO_PLAYER_AI) {
                            Text("سطح هوش مصنوعی (روی میزبان)", style = MaterialTheme.typography.titleSmall, color = GoldHighlight)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Difficulty.entries.forEach { diff ->
                                    val selected = diff == difficulty
                                    Surface(
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("bt_diff_${diff.name.lowercase()}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) RoyalGold else DeepEmerald,
                                        onClick = { onSelectDifficulty(diff) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = diff.persianName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) ObsidianGreen else IvoryText,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // --- Target Hand Count Selector (Bluetooth Create Room ONLY: 3, 5, 7 hands; default 7) ---
                        Text(
                            text = "تعداد دست‌های بازی",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldHighlight,
                            modifier = Modifier.testTag("bt_target_hands_label")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BtRoomState.VALID_HAND_COUNTS.forEach { hands ->
                                val selected = targetHands == hands
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bt_target_hands_$hands"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) RoyalGold.copy(alpha = 0.22f) else DeepEmerald,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.28f)
                                    ),
                                    enabled = !isMatchStarted,
                                    onClick = { onSelectTargetHands(hands) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${hands.toPersianDigits()} دست",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) GoldHighlight else IvoryText,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (roomMode == BtRoomMode.FOUR_PLAYER_REAL) {
                            val humans = effectiveRoomState.humanSeatCount
                            val aiCount = effectiveRoomState.aiFillCount
                            val compositionText = if (aiCount > 0) {
                                "${humans.toPersianDigits()} انسان + ${aiCount.toPersianDigits()} هوش مصنوعی"
                            } else {
                                "${humans.toPersianDigits()} انسان واقعی (بدون هوش مصنوعی)"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldSurfaceElevated.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bt_multiplayer_composition_badge")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "ترکیب بازی: $compositionText",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GoldHighlight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "جایگاه‌های خالی هنگام شروع به‌صورت خودکار با هوش مصنوعی پر می‌شوند.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IvoryTextMuted
                                    )
                                }
                            }
                        }

                        if (effectiveRoomState.enabledSpecialModes.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RoyalGold.copy(alpha = 0.14f),
                                border = BorderStroke(0.9.dp, GoldHighlight.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bt_enabled_special_modes_badge")
                            ) {
                                Text(
                                    text = "حالت‌های ویژه فعال: ${
                                        effectiveRoomState.enabledSpecialModes.joinToString(" • ") { it.persianName }
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldHighlight,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        val canStart = effectiveRoomState.canStartMatch
                        val humansConnected = effectiveRoomState.humanSeatCount
                        val aiToFill = effectiveRoomState.aiFillCount
                        Button(
                            onClick = { runWithBtChecks { onStartMatchAsHost() } },
                            enabled = canStart,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalGold,
                                contentColor = ObsidianGreen,
                                disabledContainerColor = DeepEmerald,
                                disabledContentColor = IvoryTextMuted
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("bt_start_match_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (canStart) {
                                    when {
                                        roomMode == BtRoomMode.FOUR_PLAYER_REAL && aiToFill > 0 ->
                                            "شروع بازی (${humansConnected.toPersianDigits()} انسان + ${aiToFill.toPersianDigits()} AI)"
                                        roomMode == BtRoomMode.FOUR_PLAYER_REAL ->
                                            "شروع بازی ۴ نفره واقعی"
                                        else -> "شروع مسابقه بلوتوثی"
                                    }
                                } else {
                                    "حداقل ۲ بازیکن متصل لازم است (${humansConnected.toPersianDigits()}/${effectiveRoomState.capacity.toPersianDigits()})"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LeaveRoomButton(
                            onClick = onRequestLeaveRoom,
                            testTag = "bt_host_leave_room_button"
                        )
                    }
                }
            }

            // --- 5) GUEST DISCOVERY & CONNECTED ROOM PANEL ---
            if (role == BtLobbyRole.GUEST) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (status == BtConnectionStatus.CONNECTED && roomState != null) {
                            RoomRosterCard(
                                roomState = roomState,
                                mySeat = null,
                                playerCustomAvatarPath = playerCustomAvatarPath,
                                remoteAvatarBitmaps = remoteAvatarBitmaps
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SuccessEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SuccessEmerald)
                            ) {
                                Text(
                                    text = "متصل به اتاق «${roomState.roomName}» (${roomState.targetMatchPoints.toPersianDigits()} دست) — منتظر شروع بازی توسط میزبان (${roomState.hostName})...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SuccessEmerald,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                )
                            }
                            LeaveRoomButton(
                                onClick = onRequestLeaveRoom,
                                testTag = "bt_guest_leave_room_button"
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "اتاق‌های بازی پیدا‌شده (${discoveredRooms.size.toPersianDigits()})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GoldHighlight
                                    )
                                    Text(
                                        text = "دستگاه‌های بلوتوثی شناسایی‌شده: ${discoveredDeviceCount.toPersianDigits()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IvoryTextMuted,
                                        modifier = Modifier.testTag("bt_discovered_device_count")
                                    )
                                }
                                OutlinedButton(
                                    onClick = { runWithBtChecks(requireScan = true) { onSelectGuest() } },
                                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp).testTag("bt_rescan_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("جست‌وجوی مجدد", color = IvoryText, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            if (!bleStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = bleStatusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryTextMuted,
                                    modifier = Modifier.testTag("bt_ble_status_notice")
                                )
                            }

                            if (discoveredRooms.isEmpty()) {
                                val isActivelySearching = status == BtConnectionStatus.SEARCHING ||
                                    status == BtConnectionStatus.CHECKING_PERMISSIONS ||
                                    status == BtConnectionStatus.PREPARING_BLUETOOTH ||
                                    status == BtConnectionStatus.DEVICE_FOUND ||
                                    status == BtConnectionStatus.CHECKING_SERVICE ||
                                    isProbingRooms
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 22.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (isActivelySearching) {
                                            CircularProgressIndicator(color = GoldHighlight, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                                            Text(
                                                text = if (isProbingRooms || status == BtConnectionStatus.CHECKING_SERVICE) {
                                                    "در حال بررسی سرویس بازی و دریافت نام اتاق..."
                                                } else {
                                                    "در حال جست‌وجوی اتاق‌های فعال (کلاسیک + BLE)..."
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = GoldHighlight,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        Text(
                                            text = if (isActivelySearching) {
                                                "مطمئن شوید میزبان «ایجاد اتاق» را زده و گوشی او قابل شناسایی است. نیازی به جفت‌سازی دستی نیست."
                                            } else {
                                                BleRoomBeacon.NO_ROOMS_FOUND_PERSIAN
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IvoryTextMuted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.testTag("bt_no_rooms_message")
                                        )
                                    }
                                }
                            } else {
                                discoveredRooms.forEach { room ->
                                    val canJoin = room.canJoin
                                    val statusColor = when {
                                        room.isMatchStarted -> DangerRed
                                        room.isFull -> Color(0xFFFFB74D)
                                        else -> SuccessEmerald
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("bt_room_${room.roomId}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = DeepEmerald,
                                        border = BorderStroke(
                                            width = if (canJoin) 1.2.dp else 0.8.dp,
                                            color = if (canJoin) RoyalGold.copy(alpha = 0.55f) else IvoryTextMuted.copy(alpha = 0.25f)
                                        ),
                                        enabled = canJoin,
                                        onClick = { runWithBtChecks { onConnectRoom(room) } }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MeetingRoom,
                                                    contentDescription = null,
                                                    tint = if (canJoin) GoldHighlight else IvoryTextMuted
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = room.roomName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = if (canJoin) IvoryText else IvoryTextMuted,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "میزبان: ${room.hostName} • ${room.playerCount.toPersianDigits()}/${room.capacity.toPersianDigits()} نفر • ${room.targetMatchPoints.toPersianDigits()} دست",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = IvoryTextMuted
                                                    )
                                                    Text(
                                                        text = room.statusPersian,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = statusColor,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (canJoin) "پیوستن" else "بسته",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (canJoin) GoldHighlight else IvoryTextMuted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                if (isProbingRooms) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(color = GoldHighlight, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("در حال بررسی دستگاه‌های دیگر...", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (status == BtConnectionStatus.DISCONNECTED && role != BtLobbyRole.NONE) {
                OutlinedButton(
                    onClick = { runWithBtChecks { onRetryConnect() } },
                    border = BorderStroke(1.dp, RoyalGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bt_retry_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GoldHighlight)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تلاش برای اتصال مجدد", color = GoldHighlight, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Security / Anti-cheat Info Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldSurface.copy(alpha = 0.65f),
                border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = GoldHighlight)
                    Text(
                        text = "در حالت‌های دونفره و چندنفره (۲ تا ۴ بازیکن)، کارت‌های مخفی هیچ بازیکنی برای گوشی‌های دیگر ارسال نمی‌شود و تمام حرکات توسط میزبان اعتبارسنجی می‌گردند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryTextMuted
                    )
                }
            }
        }
    }

    if (showLeaveRoomConfirm) {
        LeaveRoomConfirmDialog(
            onDismiss = onDismissLeaveRoom,
            onConfirm = onConfirmLeaveRoom
        )
    }
}

@Composable
fun LeaveRoomButton(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.2.dp, DangerRed.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DangerRed.copy(alpha = 0.12f),
            contentColor = Color(0xFFFF8F9B)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "خروج از اتاق",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun LeaveRoomConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldSurface,
        titleContentColor = GoldHighlight,
        textContentColor = IvoryText,
        title = {
            Text(
                text = "خروج از اتاق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = GoldHighlight
            )
        },
        text = {
            Text(
                text = "آیا مطمئن هستید که می‌خواهید از اتاق خارج شوید؟",
                style = MaterialTheme.typography.bodyMedium,
                color = IvoryText
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DangerRed,
                    contentColor = IvoryText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("bt_leave_confirm_button")
            ) {
                Text("خروج از اتاق", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("bt_leave_cancel_button")
            ) {
                Text("انصراف", color = GoldHighlight)
            }
        }
    )
}

@Composable
private fun BtModeOptionCard(
    mode: BtRoomMode,
    selected: Boolean,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) EmeraldSurfaceElevated else DeepEmerald.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.28f)
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (selected) RoyalGold else RoyalGold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) ObsidianGreen else GoldHighlight,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.englishBadge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.8f)
                )
                Text(
                    text = mode.persianName,
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = IvoryTextMuted
                )
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "انتخاب شده", tint = GoldHighlight)
            }
        }
    }
}

@Composable
private fun RoomRosterCard(
    roomState: BtRoomState,
    mySeat: PlayerSeat?,
    playerCustomAvatarPath: String?,
    remoteAvatarBitmaps: Map<PlayerSeat, Bitmap>
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DeepEmerald,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.34f)),
        modifier = Modifier.testTag("bt_room_roster_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = roomState.roomName,
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "میزبان: ${roomState.hostName}  •  ظرفیت: ${roomState.capacity.toPersianDigits()} نفر  •  ${roomState.targetMatchPoints.toPersianDigits()} دست",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted,
                        modifier = Modifier.testTag("bt_room_target_hands_display")
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (roomState.canStartMatch) SuccessEmerald.copy(alpha = 0.2f) else RoyalGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (roomState.canStartMatch) SuccessEmerald else RoyalGold)
                ) {
                    Text(
                        text = "${roomState.connectedHumanCount.toPersianDigits()} / ${roomState.capacity.toPersianDigits()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (roomState.canStartMatch) SuccessEmerald else GoldHighlight,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("bt_room_player_count")
                    )
                }
            }

            // Seating order for visual clarity:
            // P1 (SOUTH, bottom), P2 (WEST, left), P3 (NORTH, top/partner), P4 (EAST, right)
            val orderedSeats = listOf(PlayerSeat.SOUTH, PlayerSeat.WEST, PlayerSeat.NORTH, PlayerSeat.EAST)
            orderedSeats.forEach { seat ->
                val player = roomState.players.firstOrNull { it.seat == seat }
                    ?: BtRoomPlayer(
                        seat = seat,
                        name = "در انتظار بازیکن...",
                        avatarId = seat.ordinal % 5,
                        connected = false,
                        isAi = roomState.roomMode == BtRoomMode.TWO_PLAYER_AI && (seat == PlayerSeat.NORTH || seat == PlayerSeat.WEST)
                    )
                val seatTitle = roomState.roomMode.seatLabel(seat)
                val statusColor = when {
                    player.isAi -> GoldHighlight
                    player.connected -> SuccessEmerald
                    else -> IvoryTextMuted
                }
                val statusText = when {
                    player.isAi -> "هوش مصنوعی"
                    player.connected -> "متصل"
                    roomState.roomMode == BtRoomMode.FOUR_PLAYER_REAL && roomState.canStartMatch -> "پر می‌شود با AI"
                    else -> "در انتظار..."
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldSurface.copy(alpha = 0.85f),
                    border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("bt_slot_${seat.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarBadge(
                            avatarId = player.avatarId,
                            size = 38.dp,
                            isActiveTurn = player.isHost,
                            customAvatarPath = if (mySeat != null && seat == mySeat) playerCustomAvatarPath else null,
                            overrideBitmap = remoteAvatarBitmaps[seat]
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (player.connected || player.isAi) IvoryText else IvoryTextMuted,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = seatTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = IvoryTextMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    player.isAi -> Icons.Rounded.Psychology
                                    player.connected -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.HourglassEmpty
                                },
                                contentDescription = statusText,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildPlaceholderPlayers(
    mode: BtRoomMode,
    hostName: String,
    hostAvatarId: Int
): List<BtRoomPlayer> = when (mode) {
    BtRoomMode.TWO_PLAYER_AI -> listOf(
        BtRoomPlayer(PlayerSeat.SOUTH, hostName, hostAvatarId, connected = true, isHost = true),
        BtRoomPlayer(PlayerSeat.NORTH, "هم‌تیمی هوشمند", 3, connected = true, isAi = true),
        BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن دوم...", 1, connected = false),
        BtRoomPlayer(PlayerSeat.WEST, "حریف هوشمند", 2, connected = true, isAi = true)
    )
    BtRoomMode.FOUR_PLAYER_REAL -> listOf(
        BtRoomPlayer(PlayerSeat.SOUTH, hostName, hostAvatarId, connected = true, isHost = true),
        BtRoomPlayer(PlayerSeat.WEST, "در انتظار بازیکن ۲...", 1, connected = false),
        BtRoomPlayer(PlayerSeat.NORTH, "در انتظار بازیکن ۳...", 3, connected = false),
        BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن ۴...", 4, connected = false)
    )
}

@Composable
private fun BtStatusBanner(
    status: BtConnectionStatus,
    detail: String
) {
    val dotColor = when (status) {
        BtConnectionStatus.CONNECTED, BtConnectionStatus.IN_GAME, BtConnectionStatus.ROOM_FOUND -> SuccessEmerald
        BtConnectionStatus.DISCONNECTED, BtConnectionStatus.SEARCH_FAILED -> DangerRed
        BtConnectionStatus.CHECKING_PERMISSIONS, BtConnectionStatus.PREPARING_BLUETOOTH,
        BtConnectionStatus.SEARCHING, BtConnectionStatus.DEVICE_FOUND,
        BtConnectionStatus.CHECKING_SERVICE, BtConnectionStatus.CONNECTING,
        BtConnectionStatus.WAITING_CONFIRMATION, BtConnectionStatus.RECONNECTING,
        BtConnectionStatus.WAITING_START -> GoldHighlight
        BtConnectionStatus.IDLE -> IvoryTextMuted
    }
    val icon = when (status) {
        BtConnectionStatus.CONNECTED, BtConnectionStatus.IN_GAME -> Icons.Rounded.BluetoothConnected
        BtConnectionStatus.SEARCHING, BtConnectionStatus.DEVICE_FOUND,
        BtConnectionStatus.CHECKING_SERVICE, BtConnectionStatus.ROOM_FOUND -> Icons.AutoMirrored.Rounded.BluetoothSearching
        else -> Icons.Rounded.Bluetooth
    }
    val pulseAlpha = if (status in setOf(
            BtConnectionStatus.CHECKING_PERMISSIONS,
            BtConnectionStatus.PREPARING_BLUETOOTH,
            BtConnectionStatus.SEARCHING,
            BtConnectionStatus.CHECKING_SERVICE,
            BtConnectionStatus.CONNECTING,
            BtConnectionStatus.WAITING_CONFIRMATION,
            BtConnectionStatus.WAITING_START,
            BtConnectionStatus.RECONNECTING
        )
    ) {
        val t = rememberInfiniteTransition(label = "bt_dot")
        val a by t.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "bt_alpha"
        )
        a
    } else 1f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurfaceElevated.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, dotColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = dotColor, modifier = Modifier.alpha(pulseAlpha))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(status.persianLabel, style = MaterialTheme.typography.titleSmall, color = dotColor)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = IvoryTextMuted)
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
private fun RoleActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(102.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) RoyalGold else EmeraldSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.3.dp, if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.35f)),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ObsidianGreen else GoldHighlight,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) ObsidianGreen else IvoryText,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianGreen.copy(alpha = 0.72f) else IvoryTextMuted
            )
        }
    }
}
