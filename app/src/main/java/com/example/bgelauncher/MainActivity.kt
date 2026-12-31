package com.example.bgelauncher

import android.content.ComponentName
import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import kotlinx.coroutines.delay

val BgeFontFamily = FontFamily(Font(R.font.dyer_arts_and_crafts))

data class LauncherItem(
    val id: String,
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
                id = "system_updates",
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
                    id = pkg,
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
data class BatteryState(val percentage: Int, val isCharging: Boolean)

@Composable
fun rememberBatteryState(): BatteryState {
    val context = LocalContext.current
    var batteryState by remember { mutableStateOf(BatteryState(100, false)) }

    DisposableEffect(context) {
        fun parse(intent: Intent?): BatteryState {
            if (intent == null) return BatteryState(100, false)
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 100
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState(pct, charging)
        }
        batteryState = parse(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { batteryState = parse(i) }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return batteryState
}

@Composable
fun BatteryHeartsBar(batteryState: BatteryState) {
    val totalSteps = ((batteryState.percentage + 4) / 5).coerceIn(0, 20)
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in 0 until 10) {
            val fill = (totalSteps - i * 2).coerceIn(0, 2) / 2f
            Canvas(modifier = Modifier.size(18.dp)) {
                val path = Path().apply {
                    moveTo(size.width / 2f, size.height * 0.28f)
                    cubicTo(size.width * 0.15f, -size.height * 0.05f, -size.width * 0.15f, size.height * 0.45f, size.width / 2f, size.height * 0.95f)
                    moveTo(size.width / 2f, size.height * 0.28f)
                    cubicTo(size.width * 0.85f, -size.height * 0.05f, size.width * 1.15f, size.height * 0.45f, size.width / 2f, size.height * 0.95f)
                    close()
                }
                drawPath(path, color = Color(0xFF4D6B4A).copy(alpha = 0.4f))
                if (fill > 0f) {
                    clipRect(right = size.width * fill) {
                        val glow = if (batteryState.isCharging) Color(0xFF5CE1E6).copy(alpha = 0.65f) else Color(0xFFB4E645).copy(alpha = 0.4f)
                        drawPath(path, color = glow, style = Stroke(width = 2.5.dp.toPx()))
                        drawPath(path, color = Color(0xFFE8FF70))
                    }
                }
            }
        }
    }
}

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


    // Полупрозрачная заливка (у выбранного сектора — лишь лёгкий сиреневый оттенок)
    val fillColor = if (isSelected) {
        Color(0xFF9C88FF).copy(alpha = 0.22f * alphaFactor)
    } else {
        Color(0xFF28484E).copy(alpha = 0.45f * alphaFactor)
    }

    // Толстая игровая рамка и мягкий ореол у выбранного сектора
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

@Composable
fun BGELauncherScreen(items: List<LauncherItem>) {
    val context = LocalContext.current
    val prefs = remember { LauncherPreferences(context) }
    var fontSizeSp by remember { mutableIntStateOf(prefs.fontSizeSp) }
    var ringSlotCount by remember { mutableIntStateOf(prefs.ringSlotCount) }
    var slotGapDp by remember { mutableIntStateOf(prefs.slotGapDp) }
    var slotsVersion by remember { mutableIntStateOf(0) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var isSpiralMode by remember { mutableStateOf(false) }
    var voiceTargetIndex by remember { mutableStateOf<Int?>(null) }

    val ringSlots = remember(items, ringSlotCount, slotsVersion) {
        List(ringSlotCount) { idx ->
            when (val savedId = prefs.getSlotPackage(idx)) {
                null -> items.getOrNull(idx)
                "" -> null
                else -> items.find { it.id == savedId }
            }
        }
    }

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
                SpiralModeView(
                    items = items,
                    fontSizeSp = fontSizeSp,
                    voiceTargetIndex = voiceTargetIndex,
                    onVoiceNavigationConsumed = { voiceTargetIndex = null }
                )
            } else {
                SacRingModeView(
                    slots = ringSlots,
                    fontSizeSp = fontSizeSp,
                    slotGapDp = slotGapDp,
                    onSlotLongClick = { slotIdx -> editingSlotIndex = slotIdx }
                )
            }
        }

        val batteryState = rememberBatteryState()

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BatteryHeartsBar(batteryState = batteryState)

            Row(
                modifier = Modifier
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

            // <-- ВОТ СЮДА ВСТАВЛЕНА ПАНЕЛЬ SECUNDO
            SecundoTerminalBar(
                items = items,
                onAppFound = { index, _ ->
                    isSpiralMode = true
                    voiceTargetIndex = index
                }
            )
        }


                // Зона свайпа вверх внизу экрана для открытия настроек
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(80.dp)
                .pointerInput(Unit) {
                    var swipeDistance = 0f
                    detectVerticalDragGestures(
                        onDragStart = { swipeDistance = 0f },
                        onDragEnd = {
                            if (swipeDistance < -60f) showSettings = true
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        swipeDistance += dragAmount
                    }
                }
        )

            if (showSettings) {
    BgeSettingsDialog(
        fontSizeSp = fontSizeSp,
        onFontSizeChange = { newSize ->
            fontSizeSp = newSize
            prefs.fontSizeSp = newSize
        },
        ringSlotCount = ringSlotCount,
        onRingSlotCountChange = { newCount ->
            ringSlotCount = newCount
            prefs.ringSlotCount = newCount
        },
        slotGapDp = slotGapDp,
        onSlotGapChange = { newGap ->
            slotGapDp = newGap
            prefs.slotGapDp = newGap
        },
        onResetSlots = {
            prefs.resetAllSlots()
            slotsVersion++
        },
        onDismiss = { showSettings = false }
    )
}


        editingSlotIndex?.let { slotIdx ->
            SlotAppPickerDialog(
                slotIndex = slotIdx,
                allItems = items,
                onSelectApp = { selectedItem ->
                    prefs.setSlotPackage(slotIdx, selectedItem.id)
                    slotsVersion++
                    editingSlotIndex = null
                },
                onClearSlot = {
                    prefs.setSlotPackage(slotIdx, "")
                    slotsVersion++
                    editingSlotIndex = null
                },
                onDismiss = { editingSlotIndex = null }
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
            fontFamily = BgeFontFamily,
            color = if (selected) Color(0xFFE0F7FA) else Color(0xFF83AEB3),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun calculateSacSlotAngles(visibleCount: Int): List<Float> {
    if (visibleCount <= 0) return emptyList()
    // Строгие границы дуг с запасом от разделителей (-90° верх, +90° низ, 180° левый разрыв)
    data class ArcZone(val startDeg: Float, val endDeg: Float)
    val zones = listOf(
        ArcZone(-71f, 71f),     // Правая дуга (142°)
        ArcZone(109f, 163f),    // Нижняя левая дуга (54°)
        ArcZone(197f, 251f)     // Верхняя левая дуга (54°)
    )
    val totalSweep = zones.sumOf { (it.endDeg - it.startDeg).toDouble() }.toFloat()

    val rawCounts = zones.map { ((it.endDeg - it.startDeg) / totalSweep) * visibleCount }
    val counts = rawCounts.map { floor(it).toInt() }.toMutableList()
    var remainder = visibleCount - counts.sum()
    val orderByFrac = zones.indices.sortedByDescending { rawCounts[it] - counts[it] }
    for (idx in orderByFrac) {
        if (remainder <= 0) break
        counts[idx]++
        remainder--
    }

    val anglesRad = mutableListOf<Float>()
    zones.forEachIndexed { zIdx, zone ->
        val n = counts[zIdx]
        if (n > 0) {
            val step = (zone.endDeg - zone.startDeg) / n
            for (k in 0 until n) {
                val deg = zone.startDeg + step * (k + 0.5f)
                anglesRad.add(Math.toRadians(deg.toDouble()).toFloat())
            }
        }
    }
    return anglesRad
}

private fun DrawScope.drawSacDividerWithArrows(
    center: Offset,
    innerR: Float,
    outerR: Float,
    centerAngleDeg: Float
) {
    val midR = (innerR + outerR) / 2f
    val boxW = 54.dp.toPx()
    val boxH = (outerR - innerR) + 4.dp.toPx()

    // Поворачиваем холст так, чтобы блок всегда стоял перпендикулярно радиусу (на 12 и 6 часах)
    rotate(degrees = centerAngleDeg + 90f, pivot = center) {
        val topLeft = Offset(center.x - boxW / 2f, center.y - midR - boxH / 2f)
        val boxSize = androidx.compose.ui.geometry.Size(boxW, boxH)
        val corner = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())

        // Тёмно-бирюзовый прямоугольный модуль-разделитель как в игре
        drawRoundRect(
            color = Color(0xFF162E33),
            topLeft = topLeft,
            size = boxSize,
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0xFF5A8A92),
            topLeft = topLeft,
            size = boxSize,
            cornerRadius = corner,
            style = Stroke(width = 2.dp.toPx())
        )

        // Внутренняя вертикальная перегородка между стрелками
        val boxCenterY = center.y - midR
        drawLine(
            color = Color(0xFF4CA8B0).copy(alpha = 0.45f),
            start = Offset(center.x, boxCenterY - boxH * 0.34f),
            end = Offset(center.x, boxCenterY + boxH * 0.34f),
            strokeWidth = 1.5.dp.toPx()
        )

        // Чёткие стрелочки влево (◀) и вправо (▶)
        val arrowW = 9.dp.toPx()
        val arrowH = 7.dp.toPx()
        val offsetFromCenter = 13.dp.toPx()

        val leftArrow = Path().apply {
            moveTo(center.x - offsetFromCenter - arrowW / 2f, boxCenterY)
            lineTo(center.x - offsetFromCenter + arrowW / 2f, boxCenterY - arrowH)
            lineTo(center.x - offsetFromCenter + arrowW / 2f, boxCenterY + arrowH)
            close()
        }
        val rightArrow = Path().apply {
            moveTo(center.x + offsetFromCenter + arrowW / 2f, boxCenterY)
            lineTo(center.x + offsetFromCenter - arrowW / 2f, boxCenterY - arrowH)
            lineTo(center.x + offsetFromCenter - arrowW / 2f, boxCenterY + arrowH)
            close()
        }
        drawPath(leftArrow, color = Color(0xFF88BDC4))
        drawPath(rightArrow, color = Color(0xFF88BDC4))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SacRingModeView(
    slots: List<LauncherItem?>,
    fontSizeSp: Int = 14,
    slotGapDp: Int = 7,
    onSlotLongClick: (Int) -> Unit
) {
    val density = LocalDensity.current
    var pointerAngle by remember { mutableFloatStateOf(Math.toRadians(-52.0).toFloat()) }
    var pageIndex by remember { mutableIntStateOf(0) }

    // На одно кольцо помещается до 9 крупных слотов (4 справа + 3 снизу слева + 2 сверху слева),
    // остальные автоматически уходят на 2-ю страницу кольца!
    val maxSlotsPerPage = 9
    val totalPages = ((slots.size + maxSlotsPerPage - 1) / maxSlotsPerPage).coerceAtLeast(1)
    val safePage = pageIndex.coerceIn(0, totalPages - 1)

    val pageStart = safePage * maxSlotsPerPage
    val visibleSlots = remember(slots, safePage) {
        slots.drop(pageStart).take(maxSlotsPerPage)
    }

    val count = visibleSlots.size.coerceAtLeast(1)
    val slotAngles = remember(count) { calculateSacSlotAngles(count) }

    val selectedIndex = remember(pointerAngle, slotAngles) {
        if (slotAngles.isEmpty()) 0
        else slotAngles.indices.minByOrNull { idx ->
            var diff = (pointerAngle - slotAngles[idx]) % (2f * PI.toFloat())
            if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
            if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
            abs(diff)
        } ?: 0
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
            // Тонкие направляющие кольца S·A·C
            drawCircle(
                color = Color(0xFF4CA8B0).copy(alpha = 0.22f),
                radius = outerRadiusPx + 2.dp.toPx(),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF4CA8B0).copy(alpha = 0.22f),
                radius = innerRadiusPx - 2.dp.toPx(),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Сектора дуг (считаем точную ширину сектора для каждой из 3 дуг)
            val rightCount = slotAngles.count { Math.toDegrees(it.toDouble()) in -72.0..72.0 }.coerceAtLeast(1)
            val bottomLeftCount = slotAngles.count { Math.toDegrees(it.toDouble()) in 108.0..164.0 }.coerceAtLeast(1)
            val topLeftCount = slotAngles.count { Math.toDegrees(it.toDouble()) in 196.0..252.0 }.coerceAtLeast(1)

            val sweepRight = Math.toRadians(142.0 / rightCount).toFloat()
            val sweepBottomLeft = Math.toRadians(54.0 / bottomLeftCount).toFloat()
            val sweepTopLeft = Math.toRadians(54.0 / topLeftCount).toFloat()

            slotAngles.forEachIndexed { i, centerAngle ->
                val deg = Math.toDegrees(centerAngle.toDouble())
                val sweep = when {
                    deg in -72.0..72.0 -> sweepRight
                    deg in 108.0..164.0 -> sweepBottomLeft
                    else -> sweepTopLeft
                }
                drawRoundedSectorSlot(
                    center = center,
                    innerR = innerRadiusPx,
                    outerR = outerRadiusPx,
                    startAngleRad = centerAngle - sweep / 2f,
                    sweepAngleRad = sweep,
                    isSelected = i == selectedIndex,
                    gapDp = slotGapDp
                )
            }

            // Прямоугольные разделители со стрелочками сверху (-90°) и снизу (+90°)
            drawSacDividerWithArrows(center, innerRadiusPx, outerRadiusPx, -90f)
            drawSacDividerWithArrows(center, innerRadiusPx, outerRadiusPx, 90f)

            // Фиолетовая стрелка-указатель в центре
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
                drawPath(
                    path,
                    color = Color(0xFFB9A8FF),
                    style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
                )
            }
        }

        // Клик по верхнему или нижнему блоку со стрелочками переключает страницы кольца (если слотов > 9)
        if (totalPages > 1) {
            Box(
                modifier = Modifier
                    .offset(y = (-132).dp)
                    .size(width = 64.dp, height = 56.dp)
                    .clickable { pageIndex = (safePage + 1) % totalPages }
            )
            Box(
                modifier = Modifier
                    .offset(y = 132.dp)
                    .size(width = 64.dp, height = 56.dp)
                    .clickable { pageIndex = (safePage - 1 + totalPages) % totalPages }
            )
        }

        visibleSlots.forEachIndexed { index, item ->
            val angle = slotAngles.getOrElse(index) { 0f }
            val x = (cos(angle) * midRadiusPx).roundToInt()
            val y = (sin(angle) * midRadiusPx).roundToInt()
            val isSelected = index == selectedIndex
            val realSlotIndex = pageStart + index

                        Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size(48.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { item?.onClick?.invoke() },
                        onLongClick = { onSlotLongClick(realSlotIndex) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item != null) {
                    Image(
                        bitmap = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(if (isSelected) 38.dp else 32.dp)
                    )
                }
            }
        }

        val current = visibleSlots.getOrNull(selectedIndex)
        if (current != null) {
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { current.onClick() }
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
                        // Центр вращения = центр тяжести последних точек пальца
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
            }
,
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
                drawPath(pointerPath, color = Color(0xFF9B87E8).copy(alpha = 0.9f))
            drawPath(
                pointerPath,
                color = Color(0xFFB9A8FF),
                style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
            )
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
                fontFamily = BgeFontFamily,
                color = Color(0xFFE0F7FA),
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
