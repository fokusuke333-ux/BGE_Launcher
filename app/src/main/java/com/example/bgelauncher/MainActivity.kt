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
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val BgeFontFamily = FontFamily(
    Font(R.font.launcher_font)
) 
@Immutable
data class LauncherItem(
    val id: String,
    val label: String,
    val icon: ImageBitmap,
    val isCustomAsset: Boolean = false,
    val onClick: () -> Unit
)

class MainActivity : ComponentActivity() {
    private var reloadTrigger by mutableIntStateOf(0)
    private var homeTrigger by mutableIntStateOf(0)

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadTrigger++
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeTrigger++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0A1618"))
        )
        
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)

        setContent {
            var items by remember { mutableStateOf<List<LauncherItem>>(emptyList()) }

            LaunchedEffect(reloadTrigger) {
                items = withContext(Dispatchers.IO) {
                    loadLauncherItems()
                }
            }

            BGELauncherScreen(items = items, homeTrigger = homeTrigger)
        }
    }

    override fun onDestroy() {
        unregisterReceiver(packageReceiver)
        super.onDestroy()
    }

    private fun loadLauncherItems(): List<LauncherItem> {
        val pm = packageManager
        val list = mutableListOf<LauncherItem>()

        list.addAll(buildSystemToggleItems(this))

        val wrenchBitmap = BitmapFactory.decodeResource(resources, R.drawable.ic_bge_wrench)
            ?.asImageBitmap() ?: drawableToImageBitmap(pm.defaultActivityIcon)
        list.add(
            LauncherItem(
                id = "sys_launcher_settings",
                label = "Настройки S-A-C",
                icon = wrenchBitmap,
                isCustomAsset = true,
                onClick = { }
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
                        try {
                            pm.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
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
                try {
                    context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e3: Exception) {
                    e3.printStackTrace()
                }
            }
        }
    }

    private fun drawableToImageBitmap(drawable: Drawable, maxSizePx: Int = 128): ImageBitmap {
        val targetDrawable = if (
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            drawable is AdaptiveIconDrawable &&
            drawable.foreground != null
        ) {
            drawable.foreground
        } else {
            drawable
        }

        val rawW = if (targetDrawable.intrinsicWidth > 0) targetDrawable.intrinsicWidth else 96
        val rawH = if (targetDrawable.intrinsicHeight > 0) targetDrawable.intrinsicHeight else 96
        val scale = minOf(1f, maxSizePx.toFloat() / maxOf(rawW, rawH))
        val width = (rawW * scale).roundToInt().coerceAtLeast(1)
        val height = (rawH * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (targetDrawable !== drawable) {
            val insetX = (canvas.width * 0.33f).roundToInt()
            val insetY = (canvas.height * 0.33f).roundToInt()
            targetDrawable.setBounds(-insetX, -insetY, canvas.width + insetX, canvas.height + insetY)
        } else {
            targetDrawable.setBounds(0, 0, canvas.width, canvas.height)
        }

        targetDrawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}
data class BatteryState(val percentage: Int, val isCharging: Boolean)

@Composable
fun rememberBatteryState(): BatteryState {
    val context = LocalContext.current.applicationContext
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
fun BatteryHeartsBar() {
    val context = LocalContext.current
    val batteryState = rememberBatteryState()
    val totalSteps = ((batteryState.percentage + 4) / 5).coerceIn(0, 20)

    val heartSprites = remember {
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.ic_hearts_sprite)
        if (raw != null && raw.width >= 3) {
            val w = raw.width
            val h = raw.height
            val pixels = IntArray(w * h)
            raw.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val alpha = maxOf(r, g, b)
                pixels[i] = if (alpha < 12) {
                    0x00000000
                } else {
                    val nr = ((r * 255) / alpha).coerceIn(0, 255)
                    val ng = ((g * 255) / alpha).coerceIn(0, 255)
                    val nb = ((b * 255) / alpha).coerceIn(0, 255)
                    (alpha shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
            val clean = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            clean.setPixels(pixels, 0, w, 0, 0, w, h)
            val partW = w / 3
            Triple(
                Bitmap.createBitmap(clean, 0, 0, partW, h).asImageBitmap(),
                Bitmap.createBitmap(clean, partW, 0, partW, h).asImageBitmap(),
                Bitmap.createBitmap(clean, partW * 2, 0, w - partW * 2, h).asImageBitmap()
            )
        } else {
            null
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for (i in 0 until 10) {
            val step = (totalSteps - i * 2).coerceIn(0, 2)
            if (heartSprites != null) {
                val sprite = when (step) {
                    2 -> heartSprites.first
                    1 -> heartSprites.second
                    else -> heartSprites.third
                }
                Image(
                    bitmap = sprite,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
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
fun BGELauncherScreen(items: List<LauncherItem>, homeTrigger: Int = 0) {
    val context = LocalContext.current
    val prefs = remember { LauncherPreferences(context) }
    var fontSizeSp by remember { mutableIntStateOf(prefs.fontSizeSp) }
    var slotGapDp by remember { mutableIntStateOf(prefs.slotGapDp) }
    var iconSizeDp by remember { mutableIntStateOf(prefs.iconSizeDp) }
    var slotsVersion by remember { mutableIntStateOf(0) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var isSpiralMode by remember { mutableStateOf(true) }
    var voiceTargetIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            isSpiralMode = true
            showSettings = false
            editingSlotIndex = null
        }
    }

    val resolvedItems = remember(items) {
        items.map { item ->
            if (item.id == "sys_launcher_settings") {
                item.copy(onClick = { showSettings = true })
            } else {
                item
            }
        }
    }

    val ringSlots = remember(resolvedItems, slotsVersion) {
        List(13) { idx ->
            when (val savedId = prefs.getSlotPackage(idx)) {
                null -> resolvedItems.getOrNull(idx)
                "" -> null
                else -> resolvedItems.find { it.id == savedId }
            }
        }
    }
    val appOnlyItems = remember(resolvedItems) { resolvedItems.filter { !it.id.startsWith("sys_") } }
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
                    items = appOnlyItems,
                    fontSizeSp = fontSizeSp,
                    voiceTargetIndex = voiceTargetIndex,
                    onVoiceNavigationConsumed = { voiceTargetIndex = null }
                )
            } else {
                SacRingModeView(
                    slots = ringSlots,
                    allItems = items,
                    fontSizeSp = fontSizeSp,
                    slotGapDp = slotGapDp,
                    iconSizeDp = iconSizeDp,
                    onSlotLongClick = { slotIdx -> editingSlotIndex = slotIdx }
                )
            }
        }


        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            BatteryHeartsBar()
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 14.dp)
                .size(40.dp)
                .clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null
) { showSettings = true },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_bge_wrench),
                contentDescription = "Настройки S-A-C",
                modifier = Modifier.size(32.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecundoTerminalBar(
                items = appOnlyItems,
                onAppFound = { index, _ ->
                    isSpiralMode = true
                    voiceTargetIndex = index
                }
            )
        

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
                    text = "Спираль (${appOnlyItems.size})",
                    selected = isSpiralMode,
                    onClick = { isSpiralMode = true }
                )               
            }
        }

        if (showSettings) {
            BgeSettingsDialog(
                fontSizeSp = fontSizeSp,
                onFontSizeChange = { newSize ->
                    fontSizeSp = newSize
                    prefs.fontSizeSp = newSize
                },
                slotGapDp = slotGapDp,
                onSlotGapChange = { newGap ->
                    slotGapDp = newGap
                    prefs.slotGapDp = newGap
                },
                iconSizeDp = iconSizeDp,
                onIconSizeChange = { newIconSize ->
                    iconSizeDp = newIconSize
                    prefs.iconSizeDp = newIconSize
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
                allItems = resolvedItems,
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

private fun calculateSacSlotAngles(): List<Float> {
    // Круг из 16 равных мест по 22.5° (360 / 16 = 22.5):
    // 7 справа (-78.75°..+78.75°), 3 снизу слева (+101.25°..+168.75°), 3 сверху слева (+191.25°..+258.75°)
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
        // Верхняя стрелка (▶) — следующие 7 приложений + подсветка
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

        // Нижняя стрелка (◀) — предыдущие 7 приложений + подсветка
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
                .padding(bottom = 168.dp)
                .clickable { current.onClick() }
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
