package com.antbms.floatmonitor.protocol

import com.antbms.floatmonitor.model.BmsData
import java.util.UUID

object AntBmsProtocol {

    val SERVICE_UUID: UUID = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb")
    val CHAR_FFE1_UUID: UUID = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    val CMD_REQUEST_STATUS_NEW = byteArrayOf(
        0x7E.toByte(), 0xA1.toByte(), 0x01, 0x00, 0x00,
        0xBE.toByte(), 0x18, 0x55, 0xAA.toByte(), 0x55
    )

    val CMD_REQUEST_STATUS_LEGACY = byteArrayOf(
        0xDB.toByte(), 0xDB.toByte(), 0x00, 0x00, 0x00, 0x00
    )

    private fun u16BE(b: ByteArray, idx: Int): Int =
        ((b[idx].toInt() and 0xFF) shl 8) or (b[idx + 1].toInt() and 0xFF)

    private fun u16LE(b: ByteArray, idx: Int): Int =
        (b[idx].toInt() and 0xFF) or ((b[idx + 1].toInt() and 0xFF) shl 8)

    private fun s16BE(b: ByteArray, idx: Int): Int {
        val v = u16BE(b, idx)
        return if (v >= 0x8000) v - 0x10000 else v
    }

    private fun s16LE(b: ByteArray, idx: Int): Int {
        val v = u16LE(b, idx)
        return if (v >= 0x8000) v - 0x10000 else v
    }

    private fun u32BE(b: ByteArray, idx: Int): Long =
        ((b[idx].toLong() and 0xFF) shl 24) or
            ((b[idx + 1].toLong() and 0xFF) shl 16) or
            ((b[idx + 2].toLong() and 0xFF) shl 8) or
            (b[idx + 3].toLong() and 0xFF)

    private fun s32BE(b: ByteArray, idx: Int): Int =
        ((b[idx].toInt() and 0xFF) shl 24) or
            ((b[idx + 1].toInt() and 0xFF) shl 16) or
            ((b[idx + 2].toInt() and 0xFF) shl 8) or
            (b[idx + 3].toInt() and 0xFF)

    private fun u32LE(b: ByteArray, idx: Int): Long =
        (b[idx].toLong() and 0xFF) or
            ((b[idx + 1].toLong() and 0xFF) shl 8) or
            ((b[idx + 2].toLong() and 0xFF) shl 16) or
            ((b[idx + 3].toLong() and 0xFF) shl 24)

    fun parseLegacy140(frame: ByteArray): BmsData? {
        if (frame.size < 140) return null
        if ((frame[0].toInt() and 0xFF) != 0xAA ||
            (frame[1].toInt() and 0xFF) != 0x55 ||
            (frame[2].toInt() and 0xFF) != 0xAA ||
            (frame[3].toInt() and 0xFF) != 0xFF
        ) return null

        val totalVoltage = u16BE(frame, 4) * 0.1f
        val cellCount = (frame[123].toInt() and 0xFF).coerceIn(1, 32)
        val cells = (0 until cellCount).map { i ->
            u16BE(frame, 6 + i * 2) * 0.001f
        }
        val current = s32BE(frame, 70) * 0.1f
        val soc = (frame[74].toInt() and 0xFF).coerceIn(0, 100)
        val totalAh = u32BE(frame, 75) * 0.000001f
        val remAh = u32BE(frame, 79) * 0.000001f
        val temps = (0 until 6).map { i -> s16BE(frame, 91 + i * 2) }
            .filter { it in -40..150 }

        val chgMos = (frame[103].toInt() and 0xFF) == 1
        val disMos = (frame[104].toInt() and 0xFF) == 1
        val balOn = (frame[105].toInt() and 0xFF) != 0
        val power = s32BE(frame, 111).toFloat()

        val maxCellIdx = frame[115].toInt() and 0xFF
        val maxCellV = u16BE(frame, 116) * 0.001f
        val minCellIdx = frame[118].toInt() and 0xFF
        val minCellV = u16BE(frame, 119) * 0.001f

        return BmsData(
            totalVoltage = totalVoltage,
            current = current,
            power = if (power != 0f) power else totalVoltage * current,
            soc = soc,
            remainingCapacityAh = remAh,
            totalCapacityAh = totalAh,
            cellVoltages = cells,
            temperatures = temps,
            maxCellVoltage = maxCellV,
            minCellVoltage = minCellV,
            maxCellIndex = maxCellIdx,
            minCellIndex = minCellIdx,
            chargeMosOn = chgMos,
            dischargeMosOn = disMos,
            balanceOn = balOn,
            protocolLabel = "ANT Legacy (${cellCount}S)",
            timestampMs = System.currentTimeMillis()
        )
    }

    fun parseNew7EA1(frame: ByteArray): BmsData? {
        if (frame.size < 40) return null
        if ((frame[0].toInt() and 0xFF) != 0x7E ||
            (frame[1].toInt() and 0xFF) != 0xA1 ||
            (frame[2].toInt() and 0xFF) != 0x11
        ) return null

        val dataLen = frame[5].toInt() and 0xFF
        val payloadEnd = 6 + dataLen
        if (frame.size < payloadEnd + 4) return null

        val cellCount = (frame[9].toInt() and 0xFF).coerceIn(1, 32)
        val tempCount = (frame[8].toInt() and 0xFF).coerceIn(0, 8)

        var cursor = 34
        if (frame.size < cursor + cellCount * 2 + tempCount * 2 + 24) return null

        val cells = (0 until cellCount).map { i ->
            u16LE(frame, cursor + i * 2) * 0.001f
        }
        cursor += cellCount * 2

        val temps = (0 until tempCount).map { i ->
            s16LE(frame, cursor + i * 2)
        }.filter { it in -40..150 }
        cursor += tempCount * 2

        val chgMos = (frame[cursor].toInt() and 0xFF) == 1
        val disMos = (frame[cursor + 1].toInt() and 0xFF) == 1
        val balOn = (frame[cursor + 2].toInt() and 0xFF) != 0
        cursor += 4

        val totalVoltage = u16LE(frame, cursor) * 0.01f
        val current = s16LE(frame, cursor + 2) * 0.1f
        val soc = u16LE(frame, cursor + 4).coerceIn(0, 100)
        val power = totalVoltage * current

        val remAh = if (cursor + 12 < payloadEnd) u32LE(frame, cursor + 8) * 0.001f else 0f
        val totalAh = if (cursor + 16 < payloadEnd) u32LE(frame, cursor + 12) * 0.001f else 0f

        val maxV = cells.maxOrNull() ?: 0f
        val minV = cells.minOrNull() ?: 0f

        return BmsData(
            totalVoltage = totalVoltage,
            current = current,
            power = power,
            soc = soc,
            remainingCapacityAh = remAh,
            totalCapacityAh = totalAh,
            cellVoltages = cells,
            temperatures = temps,
            maxCellVoltage = maxV,
            minCellVoltage = minV,
            maxCellIndex = if (cells.isNotEmpty()) cells.indexOf(maxV) + 1 else 0,
            minCellIndex = if (cells.isNotEmpty()) cells.indexOf(minV) + 1 else 0,
            chargeMosOn = chgMos,
            dischargeMosOn = disMos,
            balanceOn = balOn,
            protocolLabel = "ANT BLE 7EA1 (${cellCount}S)",
            timestampMs = System.currentTimeMillis()
        )
    }
}
