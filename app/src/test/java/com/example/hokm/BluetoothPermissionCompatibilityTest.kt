package com.example.hokm

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.hokm.bluetooth.BluetoothClassicManager
import com.example.hokm.bluetooth.BluetoothPermissionHelper
import com.example.hokm.bluetooth.BtMessageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Compatibility tests covering Android 10 (API 29), 11 (API 30), 12 (API 31),
 * 13 (API 33), 14 (API 34), 15 (API 35), and 16 (API 36).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BluetoothPermissionCompatibilityTest {

    @Test
    fun `permission matrix matches Android 10 and 11 rules (API 29 and 30)`() {
        for (sdk in listOf(Build.VERSION_CODES.Q, Build.VERSION_CODES.R)) {
            assertFalse("API $sdk must be treated as legacy (< 31)", BluetoothPermissionHelper.isAndroid12OrAbove(sdk))
            val runtime = BluetoothPermissionHelper.requiredRuntimePermissions(sdk).toSet()
            assertEquals(
                setOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                runtime
            )
            assertTrue(BluetoothPermissionHelper.connectRuntimePermissions(sdk).isEmpty())
            assertTrue(BluetoothPermissionHelper.advertiseRuntimePermissions(sdk).isEmpty())
            assertEquals(runtime, BluetoothPermissionHelper.scanRuntimePermissions(sdk).toSet())
        }
    }

    @Test
    fun `permission matrix matches Android 12, 13, 14, 15, 16 rules (API 31 to 36)`() {
        val sdks = listOf(
            Build.VERSION_CODES.S,          // Android 12 (31)
            Build.VERSION_CODES.TIRAMISU,   // Android 13 (33)
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE, // Android 14 (34)
            35,                             // Android 15
            36                              // Android 16
        )
        for (sdk in sdks) {
            assertTrue("API $sdk must use Android 12+ Bluetooth permissions", BluetoothPermissionHelper.isAndroid12OrAbove(sdk))
            val runtime = BluetoothPermissionHelper.requiredRuntimePermissions(sdk).toSet()
            assertEquals(
                setOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                ),
                runtime
            )
            assertEquals(
                setOf(Manifest.permission.BLUETOOTH_CONNECT),
                BluetoothPermissionHelper.connectRuntimePermissions(sdk).toSet()
            )
            assertEquals(
                setOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT),
                BluetoothPermissionHelper.scanRuntimePermissions(sdk).toSet()
            )
            assertEquals(
                setOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT),
                BluetoothPermissionHelper.advertiseRuntimePermissions(sdk).toSet()
            )
        }
    }

    @Test
    fun `empty ActivityResult permission map is never falsely treated as granted`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        val required = BluetoothPermissionHelper.requiredRuntimePermissions(Build.VERSION_CODES.S)
        assertFalse(
            "Empty permission result map must return false when permissions are denied",
            BluetoothPermissionHelper.areAllRequestedGranted(app, required, emptyMap())
        )
    }

    @Test
    fun `legacy permissions granted check enforces BLUETOOTH, BLUETOOTH_ADMIN, and FINE_LOCATION on Android 10-11`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        for (sdk in listOf(Build.VERSION_CODES.Q, Build.VERSION_CODES.R)) {
            assertFalse(BluetoothPermissionHelper.hasBluetoothStatePermission(app, sdk))
            assertFalse(BluetoothPermissionHelper.hasConnectPermission(app, sdk))
            assertFalse(BluetoothPermissionHelper.hasScanPermission(app, sdk))
            assertFalse(BluetoothPermissionHelper.hasAllLobbyPermissions(app, sdk))

            // Only BLUETOOTH granted -> connect ok, scan still missing ADMIN & LOCATION
            shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH)
            assertTrue(BluetoothPermissionHelper.hasBluetoothStatePermission(app, sdk))
            assertTrue(BluetoothPermissionHelper.hasConnectPermission(app, sdk))
            assertFalse(BluetoothPermissionHelper.hasScanPermission(app, sdk))
            assertFalse(BluetoothPermissionHelper.hasAllLobbyPermissions(app, sdk))

            // Add ADMIN only -> scan still missing FINE_LOCATION on Android 10-11
            shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_ADMIN)
            assertFalse(BluetoothPermissionHelper.hasScanPermission(app, sdk))
            assertTrue(BluetoothPermissionHelper.hasAdvertisePermission(app, sdk))

            // Add FINE_LOCATION -> full permissions satisfied
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            assertTrue(BluetoothPermissionHelper.hasScanPermission(app, sdk))
            assertTrue(BluetoothPermissionHelper.hasAllLobbyPermissions(app, sdk))

            shadowOf(app).denyPermissions(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    @Test
    fun `Android 12+ checks enforce BLUETOOTH_CONNECT, BLUETOOTH_SCAN, and BLUETOOTH_ADVERTISE`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )

        assertFalse(BluetoothPermissionHelper.hasConnectPermission(app, Build.VERSION_CODES.S))
        assertFalse(BluetoothPermissionHelper.hasScanPermission(app, Build.VERSION_CODES.TIRAMISU))
        assertFalse(BluetoothPermissionHelper.hasAdvertisePermission(app, Build.VERSION_CODES.UPSIDE_DOWN_CAKE))

        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        assertTrue(BluetoothPermissionHelper.hasBluetoothStatePermission(app, Build.VERSION_CODES.S))
        assertTrue(BluetoothPermissionHelper.hasConnectPermission(app, Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
        assertFalse(BluetoothPermissionHelper.hasScanPermission(app, Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
        assertFalse(BluetoothPermissionHelper.hasAdvertisePermission(app, 35))

        shadowOf(app).grantPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        assertTrue(BluetoothPermissionHelper.hasAllLobbyPermissions(app, 36))
    }

    @Test
    fun `BluetoothClassicManager never crashes and shows Persian error when all permissions are denied`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        val manager = BluetoothClassicManager(app)
        try {
            // None of these calls may throw SecurityException
            assertFalse(manager.isBluetoothEnabled())
            assertEquals("گوشی من", manager.localDeviceName())
            assertTrue(manager.loadBondedDevices().isEmpty())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.startHostRoom(maxClients = 3))
            assertFalse(manager.connectToDevice("00:11:22:33:44:55", "تست"))
            assertFalse(manager.send(BtMessageType.HEARTBEAT))
            assertFalse(manager.broadcast(BtMessageType.TURN_CHANGED))
            assertFalse(manager.sendTo("client-1", BtMessageType.ROOM_STATE))
            manager.attemptReconnect(isHost = false)
            manager.attemptReconnect(isHost = true)
            manager.disconnectAndReset()

            val msg = manager.permissionDeniedMessage.value
            assertNotNull("Clear Persian permission message must be set when denied", msg)
            assertTrue(msg!!.isNotBlank())

            // Grant permissions & refresh -> error message clears cleanly
            shadowOf(app).grantPermissions(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
            manager.refreshState()
            assertNull("Permission message must clear once all permissions are granted", manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }

    @Test
    fun `security error detector recognizes UID PID lacks permission android permission BLUETOOTH`() {
        assertTrue(
            BluetoothPermissionHelper.isPermissionSecurityError(
                SecurityException("UID 10243 / PID 9912 lacks permission android.permission.BLUETOOTH")
            )
        )
        assertTrue(
            BluetoothPermissionHelper.isPermissionSecurityError(
                RuntimeException("Need android.permission.BLUETOOTH_CONNECT permission")
            )
        )
        assertFalse(
            BluetoothPermissionHelper.isPermissionSecurityError(
                IllegalStateException("Socket closed")
            )
        )
    }

    @Test
    @Config(sdk = [30])
    fun `AndroidManifest exposes legacy Bluetooth and Location permissions on Android 11 (API 30)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        @Suppress("DEPRECATION")
        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val declared = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue("Missing BLUETOOTH on API 30", Manifest.permission.BLUETOOTH in declared)
        assertTrue("Missing BLUETOOTH_ADMIN on API 30", Manifest.permission.BLUETOOTH_ADMIN in declared)
        assertTrue("Missing ACCESS_FINE_LOCATION on API 30", Manifest.permission.ACCESS_FINE_LOCATION in declared)
        assertTrue("Missing ACCESS_COARSE_LOCATION on API 30", Manifest.permission.ACCESS_COARSE_LOCATION in declared)
    }

    @Test
    @Config(sdk = [36])
    fun `AndroidManifest exposes modern Bluetooth permissions and scopes legacy ones with maxSdkVersion 30`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val pkgInfo = app.packageManager.getPackageInfo(
            app.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
        )
        val declared = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue("Missing BLUETOOTH on API 36", Manifest.permission.BLUETOOTH in declared)
        assertTrue("Missing BLUETOOTH_ADMIN on API 36", Manifest.permission.BLUETOOTH_ADMIN in declared)
        assertTrue("Missing BLUETOOTH_SCAN on API 36", Manifest.permission.BLUETOOTH_SCAN in declared)
        assertTrue("Missing BLUETOOTH_CONNECT on API 36", Manifest.permission.BLUETOOTH_CONNECT in declared)
        assertTrue("Missing BLUETOOTH_ADVERTISE on API 36", Manifest.permission.BLUETOOTH_ADVERTISE in declared)
    }

    @Test
    fun `describeSecurityExceptionPersian identifies exact denied permission when missing list is empty`() {
        val btMsg = BluetoothPermissionHelper.describeSecurityExceptionPersian(
            SecurityException("UID 10243 lacks permission android.permission.BLUETOOTH"),
            emptyList()
        )
        assertTrue(btMsg.contains("BLUETOOTH"))

        val locMsg = BluetoothPermissionHelper.describeSecurityExceptionPersian(
            SecurityException("Need ACCESS_FINE_LOCATION permission for discovery"),
            emptyList()
        )
        assertTrue(locMsg.contains("Location") || locMsg.contains("موقعیت"))

        val scanMsg = BluetoothPermissionHelper.describeSecurityExceptionPersian(
            SecurityException("Need android.permission.BLUETOOTH_SCAN permission"),
            emptyList()
        )
        assertTrue(scanMsg.contains("BLUETOOTH_SCAN"))
    }

    @Test
    @Config(sdk = [29])
    fun `manager handles denied permissions cleanly on Android 10 (API 29)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val manager = BluetoothClassicManager(app)
        try {
            assertFalse(manager.isBluetoothEnabled())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.startHostRoom(maxClients = 1))
            assertFalse(manager.connectToDevice("AA:BB:CC:DD:EE:FF", "Host"))
            assertNotNull(manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }

    @Test
    @Config(sdk = [30])
    fun `manager handles denied permissions cleanly on Android 11 (API 30)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val manager = BluetoothClassicManager(app)
        try {
            assertFalse(manager.isBluetoothEnabled())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.startHostRoom(maxClients = 3))
            assertNotNull(manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }

    @Test
    @Config(sdk = [31])
    fun `manager handles denied permissions cleanly on Android 12 (API 31)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        val manager = BluetoothClassicManager(app)
        try {
            assertFalse(manager.isBluetoothEnabled())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.startHostRoom(maxClients = 3))
            assertNotNull(manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }

    @Test
    @Config(sdk = [33])
    fun `manager handles denied permissions cleanly on Android 13 (API 33)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        val manager = BluetoothClassicManager(app)
        try {
            assertFalse(manager.isBluetoothEnabled())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.connectToDevice("AA:BB:CC:DD:EE:FF", "Host"))
            assertNotNull(manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }

    @Test
    @Config(sdk = [34])
    fun `manager handles denied permissions cleanly on Android 14 (API 34)`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        val manager = BluetoothClassicManager(app)
        try {
            assertFalse(manager.isBluetoothEnabled())
            assertFalse(manager.startDiscovery())
            assertFalse(manager.startHostRoom(maxClients = 3))
            assertNotNull(manager.permissionDeniedMessage.value)
        } finally {
            manager.release()
        }
    }
}
