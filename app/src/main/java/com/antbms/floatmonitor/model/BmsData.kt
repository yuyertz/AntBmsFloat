package com.antbms.floatmonitor.model

import kotlin.math.abs

enum class ConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    DEMO
}

enum class FloatStyle {
    PILL,
    CARD
}

data class BmsDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int
)

data class BmsData(
    val totalVoltage: Float = 0f,
    val current: Float = 0f,
    val power: Float = 0f,
    val soc: Int = 0,
    val remainingCapacityAh: Float = 0f,
    val totalCapacityAh: Float = 0f,
    val cellVoltages: List<Float> = emptyList(),
    val temperatures: List<Int> = emptyList(),
    val maxCellVoltage: Float = 0f,
    val minCellVoltage: Float = 0f,
    val maxCellIndex: Int = 0,
    val minCellIndex: Int = 0,
    val chargeMosOn: Boolean = false,
    val dischargeMosOn: Boolean = false,
    val balanceOn: Boolean = false,
    val protocolLabel: String = "未连接",
    val timestampMs: Long = System.currentTimeMillis()
) {
    val deltaMv: Int
        get() = ((maxCellVoltage - minCellVoltage) * 1000f).toInt().coerceAtLeast(0)

    val mosTempC: Int
        get() = temperatures.firstOrNull() ?: 0

    val isDischarging: Boolean
        get() = current < -0.1f

    val isCharging: Boolean
        get() = current > 0.1f

    val absPower: Int
        get() = abs(power).toInt()
}
