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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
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

        // Системный слот проверки обновлений (HyperOS / Android)
        val sysIcon = drawableToImageBitmap(pm.defaultActivityIcon)
        list.add(
            LauncherItem(
                label = "Обновления",
                icon = sysIcon,
                onClick = { openSystemUpdates(this) }
            )
        )

        // Все установленные приложения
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
@Composable
fun BGELauncherScreen(items: List<LauncherItem>) {
    var isSpiralMode by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1214))
    ) {
        if (items.isNotEmpty()) {
            if (isSpiralMode) {
                SpiralModeView(items = items)
            } else {
                SacRingModeView(items = items.take(12))
            }
        }

        // Верхний переключатель режимов
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF152629))
                .border(1.dp, Color(0xFF3A7B82), RoundedCornerShape(24.dp))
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
            .background(if (selected) Color(0xFF28636A) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFFE0F7FA) else Color(0xFF7FA3A8),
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
        val radiusDp = 135.dp
        val radiusPx = with(density) { radiusDp.toPx() }

        Canvas(modifier = Modifier.size(340.dp)) {
            drawCircle(
                color = Color(0xFF1D3539),
                radius = radiusPx,
                style = Stroke(width = 52.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF5CE1E6).copy(alpha = 0.4f),
                radius = radiusPx + 26.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF5CE1E6).copy(alpha = 0.4f),
                radius = radiusPx - 26.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )

            // Вращающаяся стрелка-указатель
            val deg = Math.toDegrees(pointerAngle.toDouble()).toFloat()
            rotate(degrees = deg) {
                val arrowTip = radiusPx - 32.dp.toPx()
                val path = Path().apply {
                    moveTo(center.x + arrowTip, center.y)
                    lineTo(center.x + arrowTip - 18.dp.toPx(), center.y - 11.dp.toPx())
                    lineTo(center.x + arrowTip - 18.dp.toPx(), center.y + 11.dp.toPx())
                    close()
                }
                drawPath(path, color = Color(0xFF5CE1E6))
            }
        }

        // Неподвижное кольцо иконок
        items.forEachIndexed { index, item ->
            val angle = index * angleStep
            val x = (cos(angle) * radiusPx).roundToInt()
            val y = (sin(angle) * radiusPx).roundToInt()
            val isSelected = index == selectedIndex

            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size(if (isSelected) 56.dp else 44.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color(0xFF5CE1E6).copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { item.onClick() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size(if (isSelected) 42.dp else 32.dp)
                )
            }
        }

        // Центральный круг
        val current = items[selectedIndex]
        Column(
            modifier = Modifier
                .size(136.dp)
                .clip(CircleShape)
                .background(Color(0xFF132225))
                .border(2.dp, Color(0xFF3A7B82), CircleShape)
                .clickable { current.onClick() }
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                bitmap = current.icon,
                contentDescription = current.label,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = current.label,
                color = Color(0xFFE0F7FA),
                fontSize = 13.sp,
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
    var scrollOffset by remember { mutableFloatStateOf(0f) }

    val total = items.size
    val selectedIndex = remember(scrollOffset, total) {
        val raw = (-scrollOffset).roundToInt()
        ((raw % total) + total) % total
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val prevPos = change.position - dragAmount
                    val prevAngle = atan2(prevPos.y - center.y, prevPos.x - center.x)
                    val currAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                    var delta = currAngle - prevAngle
                    if (delta > PI) delta -= (2 * PI).toFloat()
                    if (delta < -PI) delta += (2 * PI).toFloat()
                    scrollOffset += delta * 2.5f
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val maxRadiusPx = with(density) { 155.dp.toPx() }
        val minRadiusPx = with(density) { 45.dp.toPx() }

        // Неподвижный указатель на 9 часах (слева)
        Canvas(modifier = Modifier.size(360.dp)) {
            val pointerX = center.x - maxRadiusPx - 28.dp.toPx()
            val path = Path().apply {
                moveTo(pointerX + 16.dp.toPx(), center.y)
                lineTo(pointerX, center.y - 10.dp.toPx())
                lineTo(pointerX, center.y + 10.dp.toPx())
                close()
            }
            drawPath(path, color = Color(0xFF9C6ADE))
        }

        // Отрисовка 26 видимых витков спирали
        val visibleSlots = 26
        for (i in visibleSlots - 1 downTo 0) {
            val itemPos = scrollOffset + i
            val appIdx = (((i - scrollOffset.roundToInt()) % total) + total) % total
            val fraction = (itemPos % visibleSlots + visibleSlots) % visibleSlots / visibleSlots.toFloat()

            val angle = PI.toFloat() + fraction * (4.2f * PI.toFloat())
            val radius = maxRadiusPx - fraction * (maxRadiusPx - minRadiusPx)
            val scale = (1f - fraction * 0.65f).coerceIn(0.3f, 1f)

            val x = (cos(angle) * radius).roundToInt()
            val y = (sin(angle) * radius).roundToInt()
            val isFocused = fraction < 0.04f || fraction > 0.96f

            val item = items[appIdx]
            val boxSize = (50 * scale).dp

            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .size(if (isFocused) 58.dp else boxSize)
                    .clip(CircleShape)
                    .background(if (isFocused) Color(0xFF9C6ADE).copy(alpha = 0.45f) else Color(0xFF152629).copy(alpha = 0.7f))
                    .clickable { item.onClick() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size(if (isFocused) 44.dp else (36 * scale).dp)
                )
            }
        }

        // Плашка выбранного приложения снизу
        val current = items[selectedIndex]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF152629))
                .border(1.dp, Color(0xFF9C6ADE), RoundedCornerShape(24.dp))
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
