package com.example.bgelauncher

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.VectorPainter

fun buildSystemToggleItems(context: Context): List<LauncherItem> {
    return listOf(
        LauncherItem(
            id = "sys_torch",
            label = "Фонарик",
            icon = renderVectorToImageBitmap(Icons.Rounded.FlashlightOn),
            onClick = { toggleFlashlight(context) }
        ),
        LauncherItem(
            id = "sys_sound",
            label = "Звук / Вибро",
            icon = renderVectorToImageBitmap(Icons.Rounded.NotificationsActive),
            onClick = { cycleRingerMode(context) }
        ),
        LauncherItem(
            id = "sys_wifi",
            label = "Wi-Fi / Сеть",
            icon = renderVectorToImageBitmap(Icons.Rounded.Wifi),
            onClick = { openInternetPanel(context) }
        ),
        LauncherItem(
            id = "sys_bluetooth",
            label = "Bluetooth",
            icon = renderVectorToImageBitmap(Icons.Rounded.Bluetooth),
            onClick = { openSafeSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_airplane",
            label = "Режим полёта",
            icon = renderVectorToImageBitmap(Icons.Rounded.AirplanemodeActive),
            onClick = { openSafeSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_mobile_data",
            label = "Мобильный интернет",
            icon = renderVectorToImageBitmap(Icons.Rounded.SignalCellularAlt),
            onClick = { openSafeSettings(context, Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_location",
            label = "Геолокация",
            icon = renderVectorToImageBitmap(Icons.Rounded.LocationOn),
            onClick = { openSafeSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_nfc",
            label = "NFC",
            icon = renderVectorToImageBitmap(Icons.Rounded.Nfc),
            onClick = { openSafeSettings(context, Settings.ACTION_NFC_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_display",
            label = "Яркость и экран",
            icon = renderVectorToImageBitmap(Icons.Rounded.WbSunny),
            onClick = { openSafeSettings(context, Settings.ACTION_DISPLAY_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_battery",
            label = "Энергосбережение",
            icon = renderVectorToImageBitmap(Icons.Rounded.BatteryChargingFull),
            onClick = { openSafeSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY) }
        ),
        LauncherItem(
            id = "sys_settings",
            label = "Настройки",
            icon = renderVectorToImageBitmap(Icons.Rounded.Settings),
            onClick = { openSafeSettings(context, Settings.ACTION_SETTINGS) }
        )
    )
}

private fun renderVectorToImageBitmap(
    vector: ImageVector,
    sizePx: Int = 128,
    tint: Color = Color(0xFFE8FF70)
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val drawScope = CanvasDrawScope()
    val pad = sizePx * 0.2f
    val iconSize = sizePx - pad * 2f

    drawScope.draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(sizePx.toFloat(), sizePx.toFloat())
    ) {
        val scaleX = iconSize / vector.viewportWidth
        val scaleY = iconSize / vector.viewportHeight
        translate(left = pad, top = pad) {
            drawVectorGroup(vector.root, scaleX, scaleY, tint)
        }
    }
    return bitmap
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVectorGroup(
    group: androidx.compose.ui.graphics.vector.VectorGroup,
    scaleX: Float,
    scaleY: Float,
    tint: Color
) {
    for (node in group) {
        when (node) {
            is androidx.compose.ui.graphics.vector.VectorPath -> {
                val path = androidx.compose.ui.graphics.Path()
                androidx.compose.ui.graphics.vector.PathParser()
                    .addPathNodes(node.pathData)
                    .toPath(path)
                val matrix = androidx.compose.ui.graphics.Matrix()
                matrix.scale(scaleX, scaleY)
                path.transform(matrix)
                if (node.fill != null) {
                    drawPath(path = path, color = tint, alpha = node.fillAlpha)
                }
            }
            is androidx.compose.ui.graphics.vector.VectorGroup -> {
                drawVectorGroup(node, scaleX, scaleY, tint)
            }
        }
    }
}

private var isTorchOn = false
private var isTorchCallbackRegistered = false

private fun ensureTorchCallback(camManager: CameraManager, targetCameraId: String) {
    if (isTorchCallbackRegistered) return
    try {
        camManager.registerTorchCallback(
            object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == targetCameraId) {
                        isTorchOn = enabled
                    }
                }
            },
            null
        )
        isTorchCallbackRegistered = true
    } catch (_: Exception) {
    }
}

private fun toggleFlashlight(context: Context) {
    try {
        val camManager = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = camManager.cameraIdList.firstOrNull { id ->
            camManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (cameraId != null) {
            ensureTorchCallback(camManager, cameraId)
            val nextState = !isTorchOn
            camManager.setTorchMode(cameraId, nextState)
            isTorchOn = nextState
            Toast.makeText(context, if (nextState) "Фонарик включён" else "Фонарик выключен", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Вспышка не найдена", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Дайте разрешение на камеру для фонарика", Toast.LENGTH_SHORT).show()
    }
}

private fun cycleRingerMode(context: Context) {
    try {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(context, "Разрешите доступ «Не беспокоить» для смены звука", Toast.LENGTH_LONG).show()
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            return
        }
        val nextMode = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        audio.ringerMode = nextMode
        val label = when (nextMode) {
            AudioManager.RINGER_MODE_NORMAL -> "Звук включён"
            AudioManager.RINGER_MODE_VIBRATE -> "Режим вибрации"
            else -> "Без звука"
        }
        Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        openSafeSettings(context, Settings.ACTION_SOUND_SETTINGS)
    }
}

private fun openInternetPanel(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } else {
            openSafeSettings(context, Settings.ACTION_WIFI_SETTINGS)
        }
    } catch (e: Exception) {
        openSafeSettings(context, Settings.ACTION_WIFI_SETTINGS)
    }
}

private fun openSafeSettings(context: Context, primaryAction: String, fallbackAction: String = Settings.ACTION_SETTINGS) {
    try {
        context.startActivity(Intent(primaryAction).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    } catch (e: Exception) {
        try {
            context.startActivity(Intent(fallbackAction).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        } catch (_: Exception) {
        }
    }
}
