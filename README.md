# 蚂蚁保护板 (ANT BMS) · Liquid Glass 骑行悬浮窗 APP

基于 **Kyant0/AndroidLiquidGlass (`io.github.kyant0:backdrop:2.0.1`)** 打造的 iOS 26 液态玻璃风格蚂蚁保护板监控应用，专为电动车/电摩骑行时在导航上方查看电池参数而设计。

## 本次 Liquid Glass 视觉升级亮点

1. **真实液态玻璃采样与折射 (`Backdrop` 2.0.1)**：
   - 主界面采用动态骑行光晕背景（`Modifier.layerBackdrop(backdrop)`），颜色随电量/充放电状态平滑过渡。
   - 所有卡片、连接状态胶囊、操作按钮均使用 `Modifier.drawBackdrop` 叠加 `vibrancy()` + `blur()` + `lens()` 边缘透镜折射效果，并支持在界面内实时调节玻璃模糊强度（4–32 dp）。
2. **系统级毛玻璃悬浮窗 (`FLAG_BLUR_BEHIND`)**：
   - 在 Android 12+ 设备上为 `WindowManager` 悬浮窗启用原生 `blurBehindRadius` 与双层高光镜面边缘 drawable，骑行时在高德/百度地图上方呈现通透的液态玻璃质感。
3. **蚂蚁保护板双协议兼容 + 模拟骑行模式**：
   - 支持新版 BLE `7E A1` 与旧版 `AA 55 AA FF` 协议，并内置无设备模拟骑行模式。
