package com.antbms.floatmonitor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antbms.floatmonitor.ui.theme.AppleColors
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * 动态骑行光晕背景：作为 Backdrop 的采样源，使上层 Liquid Glass 卡片呈现真实的折射、鲜艳度与边缘透镜效果。
 */
@Composable
fun LiquidAmbientBackground(
    soc: Int,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryGlow by animateColorAsState(
        targetValue = when {
            isCharging || soc >= 60 -> Color(0xFF1B8A4E)
            soc >= 30 -> Color(0xFF0A66C2)
            else -> Color(0xFFB3322A)
        },
        animationSpec = tween(900),
        label = "glowColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "ambientDrift")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(Color(0xFF060913))

        // 左上动态主光斑 (随电量/充电状态渐变)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(size.width * (0.25f + drift * 0.15f), size.height * 0.18f),
                radius = size.width * 0.78f
            ),
            center = Offset(size.width * (0.25f + drift * 0.15f), size.height * 0.18f),
            radius = size.width * 0.78f
        )

        // 右中科技蓝光斑
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0A84FF).copy(alpha = 0.36f), Color.Transparent),
                center = Offset(size.width * (0.85f - drift * 0.18f), size.height * 0.50f),
                radius = size.width * 0.68f
            ),
            center = Offset(size.width * (0.85f - drift * 0.18f), size.height * 0.50f),
            radius = size.width * 0.68f
        )

        // 细微斜向光网格，凸显 Liquid Glass 边缘 Lens 透镜折射畸变
        val step = 48.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = Color.White.copy(alpha = 0.035f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            y += step
        }
    }
}

/**
 * 液态玻璃卡片 (基于 Kyant0/AndroidLiquidGlass drawBackdrop)
 */
@Composable
fun LiquidGlassCard(
    backdrop: Backdrop,
    blurRadiusDp: Float = 16f,
    cornerRadius: Dp = 26.dp,
    surfaceTint: Color = Color(0x4214161F),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(blurRadiusDp.dp.toPx())
                    lens(14.dp.toPx(), 28.dp.toPx())
                },
                onDrawSurface = { drawRect(surfaceTint) }
            )
            .padding(20.dp),
        content = content
    )
}

/**
 * 液态玻璃交互按钮
 */
@Composable
fun LiquidGlassButton(
    backdrop: Backdrop,
    text: String,
    tint: Color = AppleColors.Blue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .clip(shape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(12.dp.toPx())
                    lens(10.dp.toPx(), 20.dp.toPx())
                },
                onDrawSurface = { drawRect(tint.copy(alpha = 0.32f)) }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}
