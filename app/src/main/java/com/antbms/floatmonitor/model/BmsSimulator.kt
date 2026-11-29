package com.antbms.floatmonitor.model

import kotlin.math.sin
import kotlin.random.Random

class BmsSimulator {
    private var tick = 0

    fun nextSample(): BmsData {
        tick++
        val wave = sin(tick * 0.25).toFloat()
        val current = (-18.0f + wave * 12.0f)
        val soc = (86 - (tick / 25) % 40).coerceIn(10, 100)
        val baseCell = 3.60f + (soc / 100f) * 0.55f + (current * 0.004f)
        val cells = (0 until 20).map { idx ->
            val offset = ((idx % 5) - 2) * 0.002f + Random.nextFloat() * 0.002f
            (baseCell + offset).coerceIn(2.80f, 4.25f)
        }
        val totalV = cells.sum()
        val maxV = cells.maxOrNull() ?: 0f
        val minV = cells.minOrNull() ?: 0f
        val maxIdx = cells.indexOf(maxV) + 1
        val minIdx = cells.indexOf(minV) + 1
        val power = totalV * current

        return BmsData(
            totalVoltage = totalV,
            current = current,
            power = power,
            soc = soc,
            remainingCapacityAh = 45.0f * (soc / 100f),
            totalCapacityAh = 45.0f,
            cellVoltages = cells,
            temperatures = listOf(34 + (tick % 3), 29, 30, 28),
            maxCellVoltage = maxV,
            minCellVoltage = minV,
            maxCellIndex = maxIdx,
            minCellIndex = minIdx,
            chargeMosOn = true,
            dischargeMosOn = true,
            balanceOn = (maxV - minV) > 0.015f,
            protocolLabel = "模拟骑行数据 (20S)",
            timestampMs = System.currentTimeMillis()
        )
    }
}
