package com.example.bgelauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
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

data class LauncherItem(
    val label: String,
    val icon: ImageBitmap,
    val onClick: () -> Unit
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val items = loadLauncherItems()
        setContent {
            BGELauncherScreen(items = items)
        }
    }

    private fun loadLauncherItems(): List<LauncherItem> {
        val pm = packageManager
        val list = mutableListOf<LauncherItem>()

        val sysIcon = drawableToImageBitmap(pm.defaultActivityIcon)
        list.add(
            LauncherItem(
                label = "Обновления",
                icon = sysIcon,
                onClick = { openSystemUpdates(this) }
            )
        )

        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            list.add(
                LauncherItem(
                    label = info.loadLabel(pm).toString(),
                    icon = drawableToImageBitmap(info.loadIcon(pm)),
                    onClick = {
                        pm.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
                    }
                )
            )
        }
        return list
    }

    private fun openSystemUpdates(context: Context) {
        try {
            val miuiIntent = Intent().apply {
                component = ComponentName("com.android.updater", "com.android.updater.MainActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(miuiIntent)
        } catch (e: Exception) {
            try {
                context.startActivity(Intent("android.settings.SYSTEM_UPDATE_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (e2: Exception) {
                context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}

fun DrawScope.drawBgeBackground(center: Offset, outerRadius: Float) {
    val teethCount = 64
    for (i in 0 until teethCount) {
        val a = (i * 2 * PI / teethCount).toFloat()
        val p1 = Offset(center.x + cos(a) * (outerRadius + 10.dp.toPx()), center.y + sin(a) * (outerRadius + 10.dp.toPx()))
        val p2 = Offset(center.x + cos(a) * (outerRadius + 18.dp.toPx()), center.y + sin(a) * (outerRadius + 18.dp.toPx()))
        drawLine(Color(0xFF4CA8B0).copy(alpha = 0.25f), p1, p2, strokeWidth = 2.dp.toPx())
    }
    drawCircle(
        color = Color(0xFF5CE1E6).copy(alpha = 0.2f),
        radius = outerRadius + 8.dp.toPx(),
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
}

fun DrawScope.drawRoundedSectorSlot(
    center: Offset,
    innerR: Float,
    outerR: Float,
    startAngleRad: Float,
    sweepAngleRad: Float,
    isSelected: Boolean,
    alphaFactor: Float = 1f
) {
    if (outerR <= innerR || alphaFactor <= 0.02f) return
    val gap = 0.022f
    val a1 = startAngleRad + gap
    val a2 = startAngleRad + sweepAngleRad - gap
    if (a2 <= a1) return

    val startDeg = Math.toDegrees(a1.toDouble()).toFloat()
    val sweepDeg = Math.toDegrees((a2 - a1).toDouble()).toFloat()

    // Внешняя и внутренняя границы — плавные дуги по кругу, боковые стенки — прямые по радиусу
    val path = Path().apply {
        moveTo(center.x + cos(a1) * outerR, center.y + sin(a1) * outerR)
        arcTo(
            rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
            startAngleDegrees = startDeg,
            sweepAngleDegrees = sweepDeg,
            forceMoveTo = false
        )
        lineTo(center.x + cos(a2) * innerR, center.y + sin(a2) * innerR)
        arcTo(
            rect = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR),
            startAngleDegrees = startDeg + sweepDeg,
            sweepAngleDegrees = -sweepDeg,
            forceMoveTo = false
        )
        close()
    }

    val fillColor = if (isSelected) {
        Color(0xFF8C7AE6).copy(alpha = 0.62f * alphaFactor)
    } else {
        Color(0xFF1F3E44).copy(alpha = 0.72f * alphaFactor)
    }
    val borderColor = if (isSelected) {
        Color(0xFFE0D8FF).copy(alpha = alphaFactor)
    } else {
        Color(0xFF538E96).copy(alpha = 0.65f * alphaFactor)
    }

    drawPath(path, color = fillColor)
    drawPath(path, color = borderColor, style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.3.dp.toPx()))
}

@Composable
fun BGELauncherScreen(items: List<LauncherItem>) {
    var isSpiralMode by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF19353A), Color(0xFF0B1719))
                )
            )
    ) {
        if (items.isNotEmpty()) {
            if (isSpiralMode) {
                SpiralModeView(items = items)
            } else {
                SacRingModeView(items = items.take(12))
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF122629).copy(alpha = 0.9f))
                .border(1.dp, Color(0xFF4CA8B0), RoundedCornerShape(24.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeButton(
                text = "Кольцо S-A-C",
                selected = !isSpiralMode,
                onClick = { isSpiralMode = false }
            )
            ModeButton(
                text = "Спираль (${items.size})",
                selected = isSpiralMode,
                onClick = { isSpiralMode = true }
            )
        }
    }
}

@Composable
fun ModeButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color(0xFF2D6A73) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFFE0F7FA) else Color(0xFF83AEB3),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SacRingModeView(items: List<LauncherItem>) {
    val density = LocalDensity.current
    var pointerAngle by remember { mutableFloatStateOf(-PI.toFloat() / 2f) }

    val count = items.size
    val angleStep = (2 * PI / count).toFloat()

    val selectedIndex = remember(pointerAngle, count) {
        val norm = ((pointerAngle % (2 * PI)) + 2 * PI) % (2 * PI)
        ((norm / angleStep).roundToInt()) % count
    }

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
        val innerRadiusPx = with(density) { 102.dp.toPx() }
        val outerRadiusPx = with(density) { 162.dp.toPx() }
        val midRadiusPx = (innerRadiusPx + outerRadiusPx) / 2f

        Canvas(modifier = Modifier.size(370.dp)) {
            drawBgeBackground(center, outerRadiusPx)

            for (i in 0 until count) {
                val centerAngle = i * angleStep
                drawRoundedSectorSlot(
                    center = center,
                    innerR = innerRadiusPx,
                    outerR = outerRadiusPx,
                    startAngleRad = centerAngle - angleStep / 2f,
                    sweepAngleRad = angleStep,
                    isSelected = i == selectedIndex
                )
            }

            val deg = Math.toDegrees(pointerAngle.toDouble()).toFloat()
            rotate(degrees = deg) {
                val arrowTip = innerRadiusPx - 6.dp.toPx()
                val path = Path().apply {
                    moveTo(center.x + arrowTip, center.y)
                    lineTo(center.x + arrowTip - 22.dp.toPx(), center.y - 13.dp.toPx())
                    lineTo(center.x + arrowTip - 22.dp.toPx(), center.y + 13.dp.toPx())
                    close()
                }
                drawPath(path, color = Color(0xFF9C88FF))
                drawPath(path, color = Color(0xFFE0F7FA), style = Stroke(width = 1.5.dp.toPx()))
            }
        }

        items.forEachIndexed { index, item ->
            val angle = index * angleStep
            val x = (cos(angle) * midRadiusPx).roundToInt()
            val y = (sin(angle) * midRadiusPx).roundToInt()
            val isSelected = index == selectedIndex

            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size(46.dp)
                    .clickable { item.onClick() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size(if (isSelected) 38.dp else 32.dp)
                )
            }
        }

        val current = items[selectedIndex]
        Column(
            modifier = Modifier
                .size(132.dp)
                .clip(CircleShape)
                .background(Color(0xFF102023).copy(alpha = 0.92f))
                .border(1.5.dp, Color(0xFF4CA8B0), CircleShape)
                .clickable { current.onClick() }
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                bitmap = current.icon,
                contentDescription = current.label,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = current.label,
                color = Color(0xFFE0F7FA),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}
@Composable
fun SpiralModeView(items: List<LauncherItem>) {
    val density = LocalDensity.current
    var rawScroll by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // Плавная магнитная доводка к ближайшему слоту после отпускания пальца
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
    val slotsPerTurn = 11f
    val visibleSlots = 18

    val activeSlotIndex = (-smoothScroll).roundToInt()
    val selectedIndex = ((activeSlotIndex % total) + total) % total

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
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
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val prevPos = change.position - dragAmount
                    val prevAngle = atan2(prevPos.y - center.y, prevPos.x - center.x)
                    val currAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                    var delta = currAngle - prevAngle
                    if (delta > PI) delta -= (2 * PI).toFloat()
                    if (delta < -PI) delta += (2 * PI).toFloat()
                    rawScroll += delta * (slotsPerTurn / (2f * PI.toFloat()))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val maxOuterR = with(density) { 174.dp.toPx() }
        // Широкий шаг витка (58 dp), чтобы между витками было много воздуха и стрелка не задевала иконки
        val turnDropPx = with(density) { 58.dp.toPx() }
        val sweepStep = (2f * PI.toFloat()) / slotsPerTurn

        // Дробный сдвиг от -0.5 до +0.5 для непрерывного скольжения ячеек
        val fracOffset = smoothScroll + activeSlotIndex

        Canvas(modifier = Modifier.size(380.dp)) {
            drawBgeBackground(center, maxOuterR)

            // Отрисовка скользящих округлых ячеек спирали
            for (k in visibleSlots downTo -1) {
                val pos = k + fracOffset
                if (pos < -0.65f || pos > visibleSlots - 0.5f) continue

                val turnProgress = pos / slotsPerTurn
                val outerR = maxOuterR - turnProgress * turnDropPx
                val innerR = outerR * 0.72f
                if (innerR < 24.dp.toPx()) continue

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

            // Стрелка-указатель в свободном кармане справа от активного левого слота
            val activeInnerR = maxOuterR * 0.72f
            val tipX = center.x - activeInnerR + 4.dp.toPx()
            val pointerPath = Path().apply {
                moveTo(tipX, center.y)
                lineTo(tipX + 20.dp.toPx(), center.y - 11.dp.toPx())
                lineTo(tipX + 20.dp.toPx(), center.y + 11.dp.toPx())
                close()
            }
            drawPath(pointerPath, color = Color(0xFF9C88FF))
            drawPath(pointerPath, color = Color(0xFFE0F7FA), style = Stroke(width = 1.5.dp.toPx()))
        }

        // Иконки, непрерывно скользящие по спирали вместе со своими ячейками
        for (k in visibleSlots downTo -1) {
            val pos = k + fracOffset
            if (pos < -0.65f || pos > visibleSlots - 0.5f) continue

            val turnProgress = pos / slotsPerTurn
            val outerR = maxOuterR - turnProgress * turnDropPx
            val innerR = outerR * 0.72f
            if (innerR < with(density) { 24.dp.toPx() }) continue
            

            val midR = (innerR + outerR) / 2f
            val angle = PI.toFloat() + pos * sweepStep
            val scale = (outerR / maxOuterR).coerceIn(0.32f, 1.05f)

            val appIdx = (((activeSlotIndex + k) % total) + total) % total
            val item = items[appIdx]

@Composable
fun SpiralModeView(items: List<LauncherItem>) {
    val density = LocalDensity.current
    var rawScroll by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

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
    val slotsPerTurn = 11f
    val visibleSlots = 13

    val activeSlotIndex = (-smoothScroll).roundToInt()
    val selectedIndex = ((activeSlotIndex % total) + total) % total

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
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
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val prevPos = change.position - dragAmount
                    val prevAngle = atan2(prevPos.y - center.y, prevPos.x - center.x)
                    val currAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                    var delta = currAngle - prevAngle
                    if (delta > PI) delta -= (2 * PI).toFloat()
                    if (delta < -PI) delta += (2 * PI).toFloat()
                    rawScroll += delta * (slotsPerTurn / (2f * PI.toFloat()))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Общие параметры для ячеек и иконок — резкое сужение к центру, как в игре
        val maxOuterR = with(density) { 174.dp.toPx() }
        val turnDropPx = with(density) { 105.dp.toPx() }
        val minInnerR = with(density) { 32.dp.toPx() }
        val innerRatio = 0.72f
        val sweepStep = (2f * PI.toFloat()) / slotsPerTurn

        val fracOffset = smoothScroll + activeSlotIndex

        Canvas(modifier = Modifier.size(380.dp)) {
            drawBgeBackground(center, maxOuterR)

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

            // Фиолетовая стрелка в пустом центре спирали
            val activeInnerR = maxOuterR * innerRatio
            val tipX = center.x - activeInnerR + 4.dp.toPx()
            val pointerPath = Path().apply {
                moveTo(tipX, center.y)
                lineTo(tipX + 20.dp.toPx(), center.y - 11.dp.toPx())
                lineTo(tipX + 20.dp.toPx(), center.y + 11.dp.toPx())
                close()
            }
            drawPath(pointerPath, color = Color(0xFF9C88FF))
            drawPath(pointerPath, color = Color(0xFFE0F7FA), style = Stroke(width = 1.5.dp.toPx()))
        }

        // Иконки строятся по тем же самым переменным (turnDropPx, innerRatio, minInnerR)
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
                    .clickable { item.onClick() },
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
                .padding(bottom = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF122629).copy(alpha = 0.95f))
                .border(1.5.dp, Color(0xFF9C88FF), RoundedCornerShape(24.dp))
                .clickable { current.onClick() }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = current.icon,
                contentDescription = current.label,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = current.label,
                color = Color(0xFFE0F7FA),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
        }
