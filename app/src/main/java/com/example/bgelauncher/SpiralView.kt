package com.example.bgelauncher

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable
fun SpiralModeView(
    items: List<LauncherItem>,
    fontSizeSp: Int = 14,
    voiceTargetIndex: Int? = null,
    onVoiceNavigationConsumed: () -> Unit = {}
) {
    val density = LocalDensity.current
    var rawScroll by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(voiceTargetIndex) {
        val target = voiceTargetIndex ?: return@LaunchedEffect
        val total = items.size
        if (total > 0) {
            val currentSlot = (-rawScroll).roundToInt()
            val currentMod = ((currentSlot % total) + total) % total
            var diff = target - currentMod
            if (diff > total / 2) diff -= total
            if (diff < -total / 2) diff += total

            isDragging = false
            rawScroll -= diff.toFloat()
            delay(650)
            items[target].onClick()
        }
        onVoiceNavigationConsumed()
    }

    val targetScroll = if (isDragging) rawScroll else rawScroll.roundToInt().toFloat()
    val smoothScroll by animateFloatAsState(
        targetValue = targetScroll,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "spiral_scroll"
    )

    val total = items.size
    if (total == 0) return
    val slotsPerTurn = 11f
    val visibleSlots = 13

    val activeSlotIndex = (-smoothScroll).roundToInt()
    val selectedIndex = ((activeSlotIndex % total) + total) % total

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val recentPoints = ArrayDeque<Offset>()
                detectDragGestures(
                    onDragStart = { startPos ->
                        isDragging = true
                        recentPoints.clear()
                        recentPoints.addLast(startPos)
                    },
                    onDragEnd = {
                        rawScroll = rawScroll.roundToInt().toFloat()
                        isDragging = false
                    },
                    onDragCancel = {
                        rawScroll = rawScroll.roundToInt().toFloat()
                        isDragging = false
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val pos = change.position
                    recentPoints.addLast(pos)
                    if (recentPoints.size > 14) {
                        recentPoints.removeFirst()
                    }

                    if (recentPoints.size >= 4) {
                        var sumX = 0f
                        var sumY = 0f
                        for (p in recentPoints) {
                            sumX += p.x
                            sumY += p.y
                        }
                        val dynamicCenter = Offset(sumX / recentPoints.size, sumY / recentPoints.size)

                        val prevPos = pos - dragAmount
                        val prevAngle = atan2(prevPos.y - dynamicCenter.y, prevPos.x - dynamicCenter.x)
                        val currAngle = atan2(pos.y - dynamicCenter.y, pos.x - dynamicCenter.x)
                        var delta = currAngle - prevAngle
                        if (delta > PI) delta -= (2 * PI).toFloat()
                        if (delta < -PI) delta += (2 * PI).toFloat()

                        rawScroll += delta * (slotsPerTurn / (2f * PI.toFloat()))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val maxOuterR = with(density) { 174.dp.toPx() }
        val turnDropPx = with(density) { 105.dp.toPx() }
        val minInnerR = with(density) { 32.dp.toPx() }
        val innerRatio = 0.72f
        val sweepStep = (2f * PI.toFloat()) / slotsPerTurn

        val fracOffset = smoothScroll + activeSlotIndex

        Canvas(modifier = Modifier.size(380.dp)) {
            for (k in visibleSlots downTo -1) {
                val pos = k + fracOffset
                if (pos < -0.65f || pos > visibleSlots - 0.5f) continue

                val turnProgress = pos / slotsPerTurn
                val outerR = maxOuterR - turnProgress * turnDropPx
                val innerR = outerR * innerRatio
                if (innerR < minInnerR) continue

                val fadeOut = when {
                    pos < 0f -> (1f + pos / 0.65f).coerceIn(0f, 1f)
                    pos > visibleSlots - 2.5f -> ((visibleSlots - 0.5f - pos) / 2f).coerceIn(0f, 1f)
                    else -> 1f
                }

                val centerAngle = PI.toFloat() + pos * sweepStep
                drawRoundedSectorSlot(
                    center = center,
                    innerR = innerR,
                    outerR = outerR,
                    startAngleRad = centerAngle - sweepStep / 2f,
                    sweepAngleRad = sweepStep,
                    isSelected = (k == 0 && abs(fracOffset) < 0.35f),
                    alphaFactor = fadeOut
                )
            }

            val activeInnerR = maxOuterR * innerRatio
            val tipX = center.x - activeInnerR + 4.dp.toPx()
            val pointerPath = Path().apply {
                moveTo(tipX, center.y)
                lineTo(tipX + 20.dp.toPx(), center.y - 11.dp.toPx())
                lineTo(tipX + 20.dp.toPx(), center.y + 11.dp.toPx())
                close()
            }
            drawPath(pointerPath, color = Color(0xFF9B87E8).copy(alpha = 0.9f))
        }

        for (k in visibleSlots downTo -1) {
            val pos = k + fracOffset
            if (pos < -0.65f || pos > visibleSlots - 0.5f) continue

            val turnProgress = pos / slotsPerTurn
            val outerR = maxOuterR - turnProgress * turnDropPx
            val innerR = outerR * innerRatio
            if (innerR < minInnerR) continue

            val midR = (innerR + outerR) / 2f
            val angle = PI.toFloat() + pos * sweepStep
            val scale = (outerR / maxOuterR).coerceIn(0.32f, 1.05f)

            val appIdx = (((activeSlotIndex + k) % total) + total) % total
            val item = items[appIdx]

            val x = (cos(angle) * midR).roundToInt()
            val y = (sin(angle) * midR).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size((42 * scale).dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { item.onClick() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size((32 * scale).dp)
                )
            }
        }

        val current = items[selectedIndex]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 168.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { current.onClick() }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = current.icon,
                contentDescription = current.label,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = current.label,
                fontFamily = BgeFontFamily,
                color = Color(0xFFE0F7FA),
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
