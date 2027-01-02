package com.example.bgelauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

fun DrawScope.drawRoundedSectorSlot(
    center: Offset,
    innerR: Float,
    outerR: Float,
    startAngleRad: Float,
    sweepAngleRad: Float,
    isSelected: Boolean,
    alphaFactor: Float = 1f,
    gapDp: Int = 7
) {
    if (outerR <= innerR || alphaFactor <= 0.02f) return
    val halfGapPx = (gapDp / 2f).dp.toPx()
    val gapOuter = asin((halfGapPx / outerR).coerceIn(0f, 0.9f))
    val gapInner = asin((halfGapPx / innerR).coerceIn(0f, 0.9f))

    val a1Out = startAngleRad + gapOuter
    val a2Out = startAngleRad + sweepAngleRad - gapOuter
    val a1In = startAngleRad + gapInner
    val a2In = startAngleRad + sweepAngleRad - gapInner
    if (a2Out <= a1Out || a2In <= a1In) return

    val startDegOut = Math.toDegrees(a1Out.toDouble()).toFloat()
    val sweepDegOut = Math.toDegrees((a2Out - a1Out).toDouble()).toFloat()
    val startDegIn = Math.toDegrees(a1In.toDouble()).toFloat()
    val sweepDegIn = Math.toDegrees((a2In - a1In).toDouble()).toFloat()

    val path = Path().apply {
        moveTo(center.x + cos(a1Out) * outerR, center.y + sin(a1Out) * outerR)
        arcTo(
            rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
            startAngleDegrees = startDegOut,
            sweepAngleDegrees = sweepDegOut,
            forceMoveTo = false
        )
        lineTo(center.x + cos(a2In) * innerR, center.y + sin(a2In) * innerR)
        arcTo(
            rect = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR),
            startAngleDegrees = startDegIn + sweepDegIn,
            sweepAngleDegrees = -sweepDegIn,
            forceMoveTo = false
        )
        close()
    }

    val fillColor = if (isSelected) {
        Color(0xFF9C88FF).copy(alpha = 0.22f * alphaFactor)
    } else {
        Color(0xFF28484E).copy(alpha = 0.45f * alphaFactor)
    }

    val borderColor = if (isSelected) {
        Color(0xFFD6C2FF).copy(alpha = 0.95f * alphaFactor)
    } else {
        Color(0xFF6B9BA3).copy(alpha = 0.65f * alphaFactor)
    }

    drawPath(path, color = fillColor)

    if (isSelected) {
        drawPath(
            path,
            color = Color(0xFF9C88FF).copy(alpha = 0.45f * alphaFactor),
            style = Stroke(width = 6.dp.toPx())
        )
    }

    drawPath(
        path,
        color = borderColor,
        style = Stroke(width = if (isSelected) 3.5.dp.toPx() else 2.8.dp.toPx())
    )
}

private fun calculateSacSlotAngles(): List<Float> {
    val stepDeg = 22.5f
    val anglesDeg = buildList {
        for (i in 0 until 7) add(-78.75f + stepDeg * (i + 0.5f))
        for (i in 0 until 3) add(101.25f + stepDeg * (i + 0.5f))
        for (i in 0 until 3) add(191.25f + stepDeg * (i + 0.5f))
    }
    return anglesDeg.map { Math.toRadians(it.toDouble()).toFloat() }
}

private fun DrawScope.drawSacDividerWithArrows(
    center: Offset,
    innerR: Float,
    outerR: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float,
    isSelected: Boolean = false,
    gapDp: Int = 5
) {
    val sweepRad = Math.toRadians(sweepAngleDeg.toDouble()).toFloat()
    val startRad = Math.toRadians(startAngleDeg.toDouble()).toFloat()
    val centerAngleDeg = startAngleDeg + sweepAngleDeg / 2f

    val halfGapPx = (gapDp / 2f).dp.toPx()
    val gapOuter = asin((halfGapPx / outerR).coerceIn(0f, 0.9f))
    val gapInner = asin((halfGapPx / innerR).coerceIn(0f, 0.9f))

    val a1Out = startRad + gapOuter
    val a2Out = startRad + sweepRad - gapOuter
    val a1In = startRad + gapInner
    val a2In = startRad + sweepRad - gapInner

    val startDegOut = Math.toDegrees(a1Out.toDouble()).toFloat()
    val sweepDegOut = Math.toDegrees((a2Out - a1Out).toDouble()).toFloat()
    val startDegIn = Math.toDegrees(a1In.toDouble()).toFloat()
    val sweepDegIn = Math.toDegrees((a2In - a1In).toDouble()).toFloat()

    val path = Path().apply {
        moveTo(center.x + cos(a1Out) * outerR, center.y + sin(a1Out) * outerR)
        arcTo(
            rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
            startAngleDegrees = startDegOut,
            sweepAngleDegrees = sweepDegOut,
            forceMoveTo = false
        )
        lineTo(center.x + cos(a2In) * innerR, center.y + sin(a2In) * innerR)
        arcTo(
            rect = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR),
            startAngleDegrees = startDegIn + sweepDegIn,
            sweepAngleDegrees = -sweepDegIn,
            forceMoveTo = false
        )
        close()
    }

    val fillColor = if (isSelected) Color(0xFF3E356B).copy(alpha = 0.85f) else Color(0xFF1A353A).copy(alpha = 0.75f)
    val strokeColor = if (isSelected) Color(0xFFB9A8FF) else Color(0xFF5A8A92).copy(alpha = 0.75f)
    val arrowColor = if (isSelected) Color(0xFFE8FF70) else Color(0xFF7FAEB5)

    drawPath(path, color = fillColor)
    drawPath(path, color = strokeColor, style = Stroke(width = if (isSelected) 2.8.dp.toPx() else 2.dp.toPx()))

    val midR = (innerR + outerR) / 2f
    val boxH = outerR - innerR
    rotate(degrees = centerAngleDeg + 90f, pivot = center) {
        val boxCenterY = center.y - midR
        val arrowW = 10.dp.toPx()
        val arrowHalfH = 7.5.dp.toPx()
        val verticalOffset = boxH * 0.17f
        val horizontalShift = 1.5.dp.toPx()

        val topRightArrow = Path().apply {
            moveTo(center.x + arrowW / 2f + horizontalShift, boxCenterY - verticalOffset)
            lineTo(center.x - arrowW / 2f + horizontalShift, boxCenterY - verticalOffset - arrowHalfH)
            lineTo(center.x - arrowW / 2f + horizontalShift, boxCenterY - verticalOffset + arrowHalfH)
            close()
        }

        val bottomLeftArrow = Path().apply {
            moveTo(center.x - arrowW / 2f - horizontalShift, boxCenterY + verticalOffset)
            lineTo(center.x + arrowW / 2f - horizontalShift, boxCenterY + verticalOffset - arrowHalfH)
            lineTo(center.x + arrowW / 2f - horizontalShift, boxCenterY + verticalOffset + arrowHalfH)
            close()
        }

        drawPath(topRightArrow, color = arrowColor)
        drawPath(bottomLeftArrow, color = arrowColor)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SacRingModeView(
    slots: List<LauncherItem?>,
    allItems: List<LauncherItem> = emptyList(),
    fontSizeSp: Int = 14,
    slotGapDp: Int = 5,
    iconSizeDp: Int = 32,
    onSlotLongClick: (Int) -> Unit
) {
    val density = LocalDensity.current
    var pointerAngle by remember { mutableFloatStateOf(Math.toRadians(-67.5).toFloat()) }
    var rightPageIndex by remember { mutableIntStateOf(0) }

    val maxSlotsPerPage = 13
    val pagedSource = remember(allItems) {
        allItems.filter { !it.id.startsWith("sys_") }
    }
    val extraPages = if (pagedSource.isEmpty()) 0 else (pagedSource.size + 6) / 7
    val totalRightPages = (1 + extraPages).coerceAtLeast(1)
    val safeRightPage = rightPageIndex.coerceIn(0, totalRightPages - 1)

    val visibleSlots = remember(slots, pagedSource, safeRightPage) {
        List(maxSlotsPerPage) { idx ->
            if (idx < 7 && safeRightPage > 0) {
                val appIdx = (safeRightPage - 1) * 7 + idx
                pagedSource.getOrNull(appIdx)
            } else {
                slots.getOrNull(idx)
            }
        }
    }

    val slotAngles = remember { calculateSacSlotAngles() }
    val regularSweepRad = Math.toRadians(22.5).toFloat()

    val selectedIndex = remember(pointerAngle, slotAngles) {
        slotAngles.indices.minByOrNull { idx ->
            var diff = (pointerAngle - slotAngles[idx]) % (2f * PI.toFloat())
            if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
            if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
            abs(diff)
        } ?: 0
    }

    val pointerDeg = Math.toDegrees(pointerAngle.toDouble()).toFloat()
    val isTopArrowSelected = pointerDeg in -102f..-78.75f
    val isBottomArrowSelected = pointerDeg in 78.75f..102f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    pointerAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val innerRadiusPx = with(density) { 114.dp.toPx() }
        val outerRadiusPx = with(density) { 158.dp.toPx() }
        val midRadiusPx = (innerRadiusPx + outerRadiusPx) / 2f

        Canvas(modifier = Modifier.size(370.dp)) {
            slotAngles.forEachIndexed { i, centerAngle ->
                drawRoundedSectorSlot(
                    center = center,
                    innerR = innerRadiusPx,
                    outerR = outerRadiusPx,
                    startAngleRad = centerAngle - regularSweepRad / 2f,
                    sweepAngleRad = regularSweepRad,
                    isSelected = i == selectedIndex && !isTopArrowSelected && !isBottomArrowSelected,
                    gapDp = slotGapDp
                )
            }

            drawSacDividerWithArrows(center, innerRadiusPx, outerRadiusPx, -90f, 11.25f, isTopArrowSelected, slotGapDp)
            drawSacDividerWithArrows(center, innerRadiusPx, outerRadiusPx, 78.75f, 11.25f, isBottomArrowSelected, slotGapDp)

            val deg = Math.toDegrees(pointerAngle.toDouble()).toFloat()
            rotate(degrees = deg) {
                val arrowTip = innerRadiusPx - 10.dp.toPx()
                val path = Path().apply {
                    moveTo(center.x + arrowTip, center.y)
                    lineTo(center.x + arrowTip - 20.dp.toPx(), center.y - 12.dp.toPx())
                    lineTo(center.x + arrowTip - 20.dp.toPx(), center.y + 12.dp.toPx())
                    close()
                }
                drawPath(path, color = Color(0xFF9B87E8).copy(alpha = 0.9f))
            }
        }

        Box(
            modifier = Modifier
                .offset(x = 14.dp, y = (-136).dp)
                .size(width = 52.dp, height = 56.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    pointerAngle = Math.toRadians(-84.5).toFloat()
                    rightPageIndex = (safeRightPage + 1) % totalRightPages
                }
        )

        Box(
            modifier = Modifier
                .offset(x = 14.dp, y = 136.dp)
                .size(width = 52.dp, height = 56.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    pointerAngle = Math.toRadians(84.5).toFloat()
                    rightPageIndex = (safeRightPage - 1 + totalRightPages) % totalRightPages
                }
        )

        visibleSlots.forEachIndexed { index, item ->
            val angle = slotAngles[index]
            val x = (cos(angle) * midRadiusPx).roundToInt()
            val y = (sin(angle) * midRadiusPx).roundToInt()
            val isSelected = index == selectedIndex && !isTopArrowSelected && !isBottomArrowSelected

            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size(54.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { item?.onClick?.invoke() },
                        onLongClick = { onSlotLongClick(index) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item != null) {
                    val targetSize = if (item.isCustomAsset) {
                        if (isSelected) (iconSizeDp + 6).dp else iconSizeDp.dp
                    } else {
                        if (isSelected) 36.dp else 30.dp
                    }
                    Image(
                        bitmap = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(targetSize)
                    )
                }
            }
        }

        val current = visibleSlots.getOrNull(selectedIndex)
        if (current != null && !isTopArrowSelected && !isBottomArrowSelected) {
            Column(
                modifier = Modifier
                    .width(160.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { current.onClick() }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val centerSize = if (current.isCustomAsset) (iconSizeDp + 14).dp else 44.dp
                Image(
                    bitmap = current.icon,
                    contentDescription = current.label,
                    modifier = Modifier.size(centerSize)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = current.label,
                    fontFamily = BgeFontFamily,
                    color = Color(0xFFE0F7FA),
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
