package com.antbms.floatmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antbms.floatmonitor.model.*
import com.antbms.floatmonitor.ui.components.LiquidAmbientBackground
import com.antbms.floatmonitor.ui.components.LiquidGlassButton
import com.antbms.floatmonitor.ui.components.LiquidGlassCard
import com.antbms.floatmonitor.ui.theme.AppleColors
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    bmsData: BmsData,
    connectionState: ConnectionState,
    scannedDevices: List<BmsDeviceItem>,
    isFloatingVisible: Boolean,
    floatStyle: FloatStyle,
    isDarkFloat: Boolean,
    glassBlurIntensity: Float,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleFloating: () -> Unit,
    onToggleFloatStyle: () -> Unit,
    onToggleFloatTheme: (Boolean) -> Unit,
    onChangeGlassBlur: (Float) -> Unit,
    onStartScan: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnect: () -> Unit,
    onToggleDemo: () -> Unit
) {
    var showDeviceSheet by remember { mutableStateOf(false) }

    // Kyant0/AndroidLiquidGlass 核心采样源
    val backdrop = rememberLayerBackdrop()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 底层动态光晕画布，注册为 Liquid Glass 采样背景
        LiquidAmbientBackground(
            soc = bmsData.soc,
            isCharging = bmsData.isCharging,
            modifier = Modifier.layerBackdrop(backdrop)
        )

        // 2. 前景液态玻璃仪表盘
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 顶部大标题 + 液态玻璃连接胶囊
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Column {
                    Text(
                        text = "蚂蚁 BMS",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = bmsData.protocolLabel,
                        fontSize = 13.sp,
                        color = AppleColors.SecondaryText
                    )
                }
                LiquidStatusPill(
                    backdrop = backdrop,
                    state = connectionState,
                    onClick = {
                        if (connectionState == ConnectionState.CONNECTED) {
                            onDisconnect()
                        } else {
                            onStartScan()
                            showDeviceSheet = true
                        }
                    }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    HeroBatteryGlassCard(
                        backdrop = backdrop,
                        blurDp = glassBlurIntensity,
                        bmsData = bmsData
                    )
                }

                item {
                    FloatingControlGlassCard(
                        backdrop = backdrop,
                        blurDp = glassBlurIntensity,
                        isFloatingVisible = isFloatingVisible,
                        floatStyle = floatStyle,
                        isDarkFloat = isDarkFloat,
                        hasOverlayPermission = hasOverlayPermission,
                        isDemo = connectionState == ConnectionState.DEMO,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onToggleFloating = onToggleFloating,
                        onToggleFloatStyle = onToggleFloatStyle,
                        onToggleFloatTheme = onToggleFloatTheme,
                        onChangeGlassBlur = onChangeGlassBlur,
                        onToggleDemo = onToggleDemo
                    )
                }

                item {
                    ThermalAndMosGlassCard(
                        backdrop = backdrop,
                        blurDp = glassBlurIntensity,
                        bmsData = bmsData
                    )
                }

                if (bmsData.cellVoltages.isNotEmpty()) {
                    item {
                        CellVoltagesGlassCard(
                            backdrop = backdrop,
                            blurDp = glassBlurIntensity,
                            bmsData = bmsData
                        )
                    }
                }
            }
        }
    }

    if (showDeviceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDeviceSheet = false },
            containerColor = Color(0xFF161822),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择蚂蚁保护板蓝牙",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    TextButton(onClick = onStartScan) {
                        Text("重新扫描", color = AppleColors.Blue)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (scannedDevices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("正在搜索 ANT-BLE 设备…", color = AppleColors.SecondaryText)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(scannedDevices) { dev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x22FFFFFF))
                                    .clickable {
                                        onConnectDevice(dev.address)
                                        showDeviceSheet = false
                                    }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(dev.name, fontWeight = FontWeight.Medium, color = Color.White)
                                    Text(dev.address, fontSize = 12.sp, color = AppleColors.SecondaryText)
                                }
                                Text("${dev.rssi} dBm", fontSize = 12.sp, color = AppleColors.Blue)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LiquidStatusPill(
    backdrop: Backdrop,
    state: ConnectionState,
    onClick: () -> Unit
) {
    val (label, color) = when (state) {
        ConnectionState.CONNECTED -> "已连接" to AppleColors.Green
        ConnectionState.CONNECTING -> "连接中…" to AppleColors.Orange
        ConnectionState.SCANNING -> "扫描中…" to AppleColors.Blue
        ConnectionState.DEMO -> "模拟骑行" to AppleColors.Cyan
        ConnectionState.DISCONNECTED -> "连接蓝牙" to AppleColors.SecondaryText
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    vibrancy()
                    blur(12.dp.toPx())
                    lens(8.dp.toPx(), 16.dp.toPx())
                },
                onDrawSurface = { drawRect(color.copy(alpha = 0.20f)) }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HeroBatteryGlassCard(
    backdrop: Backdrop,
    blurDp: Float,
    bmsData: BmsData
) {
    val socColor = when {
        bmsData.soc <= 20 -> AppleColors.Red
        bmsData.soc <= 40 -> AppleColors.Orange
        else -> AppleColors.Green
    }
    LiquidGlassCard(backdrop = backdrop, blurRadiusDp = blurDp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text("剩余电量", fontSize = 13.sp, color = AppleColors.SecondaryText)
                Text(
                    text = "${bmsData.soc}%",
                    style = TextStyle(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = socColor
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.US, "%.2f V", bmsData.totalVoltage),
                    style = TextStyle(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "剩余 %.1f / %.1f Ah",
                        bmsData.remainingCapacityAh,
                        bmsData.totalCapacityAh
                    ),
                    fontSize = 12.sp,
                    color = AppleColors.SecondaryText
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { (bmsData.soc / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = socColor,
            trackColor = Color.White.copy(alpha = 0.14f)
        )

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            MetricItem(
                label = "实时电流",
                value = String.format(Locale.US, "%+.1f A", bmsData.current),
                valueColor = if (bmsData.isCharging) AppleColors.Green else AppleColors.Cyan,
                modifier = Modifier.weight(1f)
            )
            MetricItem(
                label = "实时功率",
                value = "${bmsData.absPower} W",
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
            MetricItem(
                label = "电芯压差",
                value = "${bmsData.deltaMv} mV",
                valueColor = if (bmsData.deltaMv > 50) AppleColors.Orange else AppleColors.Green,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontSize = 12.sp, color = AppleColors.SecondaryText)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
private fun FloatingControlGlassCard(
    backdrop: Backdrop,
    blurDp: Float,
    isFloatingVisible: Boolean,
    floatStyle: FloatStyle,
    isDarkFloat: Boolean,
    hasOverlayPermission: Boolean,
    isDemo: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleFloating: () -> Unit,
    onToggleFloatStyle: () -> Unit,
    onToggleFloatTheme: (Boolean) -> Unit,
    onChangeGlassBlur: (Float) -> Unit,
    onToggleDemo: () -> Unit
) {
    LiquidGlassCard(backdrop = backdrop, blurRadiusDp = blurDp) {
        Text("Liquid Glass 骑行悬浮窗", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(
            "开启后可在高德/百度地图导航上方以液态玻璃悬浮展示电量与功率",
            fontSize = 12.sp,
            color = AppleColors.SecondaryText
        )
        Spacer(Modifier.height(14.dp))

        if (!hasOverlayPermission) {
            LiquidGlassButton(
                backdrop = backdrop,
                text = "先授权「显示在其他应用上层」",
                tint = AppleColors.Orange,
                onClick = onRequestOverlayPermission,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }

        LiquidGlassButton(
            backdrop = backdrop,
            text = if (isFloatingVisible) "关闭骑行悬浮窗" else "开启骑行悬浮窗",
            tint = if (isFloatingVisible) AppleColors.Red else AppleColors.Blue,
            onClick = onToggleFloating,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("悬浮窗形态", fontSize = 14.sp, color = Color.White)
            TextButton(onClick = onToggleFloatStyle) {
                Text(
                    if (floatStyle == FloatStyle.PILL) "灵动岛胶囊 (点击切换)" else "展开小组件 (点击切换)",
                    color = AppleColors.Cyan
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("深色液态玻璃浮窗", fontSize = 14.sp, color = Color.White)
            Switch(checked = isDarkFloat, onCheckedChange = onToggleFloatTheme)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("无设备模拟骑行模式", fontSize = 14.sp, color = Color.White)
            Switch(checked = isDemo, onCheckedChange = { onToggleDemo() })
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "玻璃模糊度 (${blurDp.toInt()} dp)",
            fontSize = 12.sp,
            color = AppleColors.SecondaryText
        )
        Slider(
            value = blurDp,
            onValueChange = onChangeGlassBlur,
            valueRange = 4f..32f
        )
    }
}

@Composable
private fun ThermalAndMosGlassCard(
    backdrop: Backdrop,
    blurDp: Float,
    bmsData: BmsData
) {
    LiquidGlassCard(backdrop = backdrop, blurRadiusDp = blurDp) {
        Text("保护板状态", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusChip("充电 MOS", bmsData.chargeMosOn, Modifier.weight(1f))
            StatusChip("放电 MOS", bmsData.dischargeMosOn, Modifier.weight(1f))
            StatusChip("主动均衡", bmsData.balanceOn, Modifier.weight(1f))
        }
        if (bmsData.temperatures.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "温度探头：" + bmsData.temperatures.mapIndexed { idx, t ->
                    "T${idx + 1}: ${t}°C"
                }.joinToString("  ·  "),
                fontSize = 13.sp,
                color = AppleColors.SecondaryText
            )
        }
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val color = if (active) AppleColors.Green else AppleColors.SecondaryText
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 11.sp, color = AppleColors.SecondaryText)
        Spacer(Modifier.height(2.dp))
        Text(
            if (active) "开启" else "关闭",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun CellVoltagesGlassCard(
    backdrop: Backdrop,
    blurDp: Float,
    bmsData: BmsData
) {
    LiquidGlassCard(backdrop = backdrop, blurRadiusDp = blurDp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("单串电芯电压", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(
                String.format(
                    Locale.US,
                    "最高 %.3fV · 最低 %.3fV",
                    bmsData.maxCellVoltage,
                    bmsData.minCellVoltage
                ),
                fontSize = 12.sp,
                color = AppleColors.SecondaryText
            )
        }
        Spacer(Modifier.height(12.dp))
        val rows = bmsData.cellVoltages.chunked(4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEachIndexed { cIdx, v ->
                        val cellNum = rIdx * 4 + cIdx + 1
                        val isMax = cellNum == bmsData.maxCellIndex
                        val isMin = cellNum == bmsData.minCellIndex
                        val bg = when {
                            isMax -> AppleColors.Green.copy(alpha = 0.22f)
                            isMin -> AppleColors.Orange.copy(alpha = 0.22f)
                            else -> Color.White.copy(alpha = 0.07f)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("#${cellNum}", fontSize = 10.sp, color = AppleColors.SecondaryText)
                            Text(
                                String.format(Locale.US, "%.3f", v),
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White
                            )
                        }
                    }
                    repeat(4 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
