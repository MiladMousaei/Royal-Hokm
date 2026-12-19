package com.example.hokm.bluetooth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Version-aware Bluetooth Classic permission helper for HOKM ROYALE.
 *
 * - Android 11 and below (API <= 30):
 *   Install-time: BLUETOOTH, BLUETOOTH_ADMIN
 *   Runtime (for discovery on Android 6–11): ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION
 *
 * - Android 12 and above (API 31+):
 *   Runtime: BLUETOOTH_CONNECT, BLUETOOTH_SCAN (neverForLocation), BLUETOOTH_ADVERTISE
 */
object BluetoothPermissionHelper {

    fun isAndroid12OrAbove(sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        return sdkInt >= Build.VERSION_CODES.S
    }

    /**
     * Runtime permissions that must be requested via Activity Result API on this Android version.
     */
    fun requiredRuntimePermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (isAndroid12OrAbove(sdkInt)) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    /**
     * Runtime permissions required specifically for pairing/connecting & RFCOMM data transfer.
     */
    fun connectRuntimePermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (isAndroid12OrAbove(sdkInt)) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyArray()
        }
    }

    /**
     * Runtime permissions required specifically for scanning/discovering nearby Bluetooth devices.
     */
    fun scanRuntimePermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (isAndroid12OrAbove(sdkInt)) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    /**
     * Runtime permissions required specifically for making the Host device discoverable.
     */
    fun advertiseRuntimePermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (isAndroid12OrAbove(sdkInt)) {
            arrayOf(
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            emptyArray()
        }
    }

    fun isGranted(context: Context, permission: String): Boolean {
        return runCatching {
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    /**
     * Checks whether the app may query basic Bluetooth state (e.g. adapter.isEnabled, local name).
     */
    fun hasBluetoothStatePermission(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return if (isAndroid12OrAbove(sdkInt)) {
            isGranted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(context, Manifest.permission.BLUETOOTH)
        }
    }

    /**
     * Checks whether the app may view bonded devices, accept/open RFCOMM sockets, and send/receive data.
     */
    fun hasConnectPermission(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return if (isAndroid12OrAbove(sdkInt)) {
            isGranted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(context, Manifest.permission.BLUETOOTH)
        }
    }

    /**
     * Checks whether the app may run Bluetooth Classic discovery / cancelDiscovery.
     * Note: On Android 10–11 (API 29–30), ACCESS_FINE_LOCATION is required alongside BLUETOOTH & BLUETOOTH_ADMIN.
     */
    fun hasScanPermission(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return if (isAndroid12OrAbove(sdkInt)) {
            isGranted(context, Manifest.permission.BLUETOOTH_SCAN) &&
                isGranted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            val hasLegacyBt = isGranted(context, Manifest.permission.BLUETOOTH) &&
                isGranted(context, Manifest.permission.BLUETOOTH_ADMIN)
            val hasLocation = if (sdkInt >= Build.VERSION_CODES.Q) {
                isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
            } else {
                isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                    isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            hasLegacyBt && hasLocation
        }
    }

    /**
     * Checks whether the app may request discoverability for Host rooms.
     */
    fun hasAdvertisePermission(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return if (isAndroid12OrAbove(sdkInt)) {
            isGranted(context, Manifest.permission.BLUETOOTH_ADVERTISE) &&
                isGranted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(context, Manifest.permission.BLUETOOTH) &&
                isGranted(context, Manifest.permission.BLUETOOTH_ADMIN)
        }
    }

    /**
     * Checks all permissions required for full Host/Client Bluetooth Classic lobby & gameplay.
     */
    fun hasAllLobbyPermissions(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return hasConnectPermission(context, sdkInt) &&
            hasScanPermission(context, sdkInt) &&
            hasAdvertisePermission(context, sdkInt)
    }

    /**
     * Returns the list of missing permissions for full Bluetooth lobby functionality.
     */
    fun missingLobbyPermissions(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): List<String> {
        val candidates = if (isAndroid12OrAbove(sdkInt)) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            val list = mutableListOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            if (sdkInt < Build.VERSION_CODES.Q &&
                isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            ) {
                list.remove(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            list
        }
        return candidates.filterNot { isGranted(context, it) }
    }

    /**
     * Verifies an Activity Result permission map strictly (prevents emptyMap().values.all { it } == true bug).
     */
    fun areAllRequestedGranted(
        context: Context,
        requested: Array<String>,
        result: Map<String, Boolean>
    ): Boolean {
        if (requested.isEmpty()) return true
        return requested.all { permission ->
            result[permission] == true || isGranted(context, permission)
        }
    }

    fun isPermissionSecurityError(throwable: Throwable?): Boolean {
        if (throwable == null) return false
        if (throwable is SecurityException) return true
        val msg = throwable.message?.lowercase().orEmpty()
        return msg.contains("lacks permission") ||
            msg.contains("android.permission.bluetooth") ||
            msg.contains("bluetooth_connect") ||
            msg.contains("bluetooth_scan") ||
            msg.contains("bluetooth_advertise") ||
            msg.contains("permission denial")
    }

    fun describeMissingPermissionsPersian(
        missing: List<String>,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): String {
        if (missing.isEmpty()) {
            return "برای استفاده از بازی بلوتوثی، لطفاً مجوزهای بلوتوث را صادر کنید."
        }
        val labels = missing.mapNotNull { perm ->
            when (perm) {
                Manifest.permission.BLUETOOTH_CONNECT -> "اتصال به دستگاه‌ها (BLUETOOTH_CONNECT)"
                Manifest.permission.BLUETOOTH_SCAN -> "جستجوی دستگاه‌های نزدیک (BLUETOOTH_SCAN)"
                Manifest.permission.BLUETOOTH_ADVERTISE -> "قابل شناسایی شدن گوشی (BLUETOOTH_ADVERTISE)"
                Manifest.permission.BLUETOOTH -> "دسترسی بلوتوث (BLUETOOTH)"
                Manifest.permission.BLUETOOTH_ADMIN -> "مدیریت بلوتوث (BLUETOOTH_ADMIN)"
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION -> "موقعیت مکانی برای جستجوی بلوتوث"
                else -> null
            }
        }.distinct()

        return if (isAndroid12OrAbove(sdkInt)) {
            "برای اتصال و بازی بلوتوثی در اندروید ۱۲ و بالاتر، دسترسی‌های زیر لازم است:\n${labels.joinToString("، ")}"
        } else {
            "برای جستجو و اتصال بلوتوثی در اندروید ۱۱ و پایین‌تر، دسترسی‌های زیر لازم است:\n${labels.joinToString("، ")}"
        }
    }
}
