package com.example.hokm.bluetooth

import java.nio.ByteBuffer
import java.util.UUID

/**
 * Shared Bluetooth Classic RFCOMM & BLE Advertising constants and compact beacon codec
 * for HOKM ROYALE – MLD TECH.
 *
 * Hybrid Discovery Design:
 * - Host registers TWO RFCOMM server sockets:
 *   1. [CLASSIC_SERVICE_UUID] — secure RFCOMM for authenticated match gameplay.
 *   2. [INFO_PROBE_UUID] — insecure RFCOMM for zero-popup `ROOM_INFO_REQUEST` metadata probes
 *      and fallback unpaired connection on OEM stacks that reject secure-to-insecure pairing.
 * - Host also broadcasts a compact 9-byte BLE manufacturer beacon inside the ScanResponse
 *   (13 / 31 bytes) alongside the 128-bit [CLASSIC_SERVICE_UUID] in the primary AdvertiseData
 *   (21 / 31 bytes), guaranteeing strict compliance with the legacy 31-byte BLE limit.
 */
object BleRoomBeacon {
    val CLASSIC_SERVICE_UUID: UUID = UUID.fromString("8f4b2c1a-7d3e-4e92-a516-4d4c44544543")
    val INFO_PROBE_UUID: UUID = UUID.fromString("8f4b2c1a-7d3e-4e92-a516-4d4c44544544")

    const val CLASSIC_SERVICE_NAME = "HOKM_ROYALE_MLD_TECH"
    const val INFO_PROBE_SERVICE_NAME = "HOKM_ROYALE_INFO_PROBE"

    /** 2-byte manufacturer ID ("ML" for MLD TECH). */
    const val MANUFACTURER_ID_MLD_TECH = 0x4D4C
    const val PROTOCOL_VERSION: Byte = 1

    const val BEACON_PAYLOAD_SIZE = 9
    const val MAX_LEGACY_ADV_BYTES = 31

    /** Exact Persian message shown when Guest search completes with zero rooms. */
    const val NO_ROOMS_FOUND_PERSIAN =
        "هیچ اتاق فعالی پیدا نشد. مطمئن شوید میزبان اتاق را ایجاد کرده و بلوتوث او در حالت قابل‌شناسایی قرار دارد."

    data class DecodedBeacon(
        val protocolVersion: Int,
        val roomTagHex: String,
        val playerCount: Int,
        val capacity: Int,
        val targetMatchPoints: Int,
        val roomMode: BtRoomMode,
        val isMatchStarted: Boolean,
        val isFull: Boolean,
        val deviceAddress: String,
        val deviceName: String
    ) {
        fun toPlaceholderRoomSnapshot(isBonded: Boolean): RoomInfoSnapshot {
            return RoomInfoSnapshot(
                roomId = "ble_$roomTagHex",
                roomName = if (deviceName.isNotBlank()) "اتاق $deviceName" else "اتاق حکم رویال",
                hostName = deviceName.ifBlank { "میزبان حکم رویال" },
                deviceAddress = deviceAddress,
                deviceName = deviceName,
                playerCount = playerCount,
                capacity = capacity,
                targetMatchPoints = targetMatchPoints,
                roomMode = roomMode,
                isMatchStarted = isMatchStarted,
                isBonded = isBonded
            )
        }
    }

    /**
     * Produces a deterministic 48-bit hex room tag (6 bytes) from [roomId] so beacons
     * uniquely identify a Host room without bloating the BLE packet.
     */
    fun roomIdTagBytes(roomId: String): ByteArray {
        var h1 = -0x340d631b7bdddcdbL // FNV-1a 64-bit offset
        val prime = 0x100000001b3L
        val src = roomId.ifBlank { "default-room" }.toByteArray(Charsets.UTF_8)
        for (b in src) {
            h1 = h1 xor (b.toLong() and 0xFFL)
            h1 *= prime
        }
        val buf = ByteBuffer.allocate(8).putLong(h1).array()
        return buf.copyOfRange(2, 8)
    }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    /**
     * Encodes room metadata into strictly [BEACON_PAYLOAD_SIZE] (9) bytes:
     * - byte 0: protocol version
     * - byte 1: flags (bit0=started, bit1=full, bit2=4P, bits3..4=targetHands index)
     * - byte 2: (playerCount shl 4) | capacity
     * - bytes 3..8: 6-byte deterministic roomId tag
     */
    fun encodePayload(info: RoomInfoSnapshot): ByteArray {
        val out = ByteArray(BEACON_PAYLOAD_SIZE)
        out[0] = PROTOCOL_VERSION

        val handsIdx = when (info.targetMatchPoints) {
            3 -> 0
            5 -> 1
            else -> 2 // 7 hands (default)
        }
        var flags = 0
        if (info.isMatchStarted) flags = flags or 0x01
        if (info.isFull) flags = flags or 0x02
        if (info.roomMode == BtRoomMode.FOUR_PLAYER_REAL) flags = flags or 0x04
        flags = flags or ((handsIdx and 0x03) shl 3)
        out[1] = flags.toByte()

        val pCount = info.playerCount.coerceIn(0, 4)
        val cap = info.capacity.coerceIn(2, 4)
        out[2] = ((pCount shl 4) or cap).toByte()

        val tag = roomIdTagBytes(info.roomId)
        System.arraycopy(tag, 0, out, 3, 6)
        return out
    }

    fun decodePayload(
        data: ByteArray?,
        deviceAddress: String,
        deviceName: String
    ): DecodedBeacon? {
        if (data == null || data.size < BEACON_PAYLOAD_SIZE) return null
        val version = data[0].toInt() and 0xFF
        if (version != PROTOCOL_VERSION.toInt()) return null

        val flags = data[1].toInt() and 0xFF
        val started = (flags and 0x01) != 0
        val fullFlag = (flags and 0x02) != 0
        val is4P = (flags and 0x04) != 0
        val handsIdx = (flags shr 3) and 0x03
        val targetHands = when (handsIdx) {
            0 -> 3
            1 -> 5
            else -> 7
        }

        val countByte = data[2].toInt() and 0xFF
        val capacity = (countByte and 0x0F).coerceIn(2, 4)
        val playerCount = ((countByte shr 4) and 0x0F).coerceIn(0, capacity)
        val mode = if (is4P || capacity == 4) BtRoomMode.FOUR_PLAYER_REAL else BtRoomMode.TWO_PLAYER_AI
        val tagHex = bytesToHex(data.copyOfRange(3, 9))

        return DecodedBeacon(
            protocolVersion = version,
            roomTagHex = tagHex,
            playerCount = playerCount,
            capacity = capacity,
            targetMatchPoints = targetHands,
            roomMode = mode,
            isMatchStarted = started,
            isFull = fullFlag || playerCount >= capacity,
            deviceAddress = deviceAddress,
            deviceName = deviceName
        )
    }

    /**
     * Exact legacy BLE AdvertiseData byte size for flags (3B) + one 128-bit service UUID (18B) = 21B.
     */
    fun primaryAdvertiseByteCount(): Int = 3 + (2 + 16)

    /**
     * Exact legacy BLE ScanResponse byte size for manufacturer-specific data header (4B) + payload.
     */
    fun scanResponseByteCount(payload: ByteArray = ByteArray(BEACON_PAYLOAD_SIZE)): Int =
        2 + 2 + payload.size
}
