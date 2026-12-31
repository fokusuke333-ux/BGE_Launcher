package com.example.bgelauncher

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

fun buildSystemToggleItems(context: Context): List<LauncherItem> {
    return listOf(
        LauncherItem(
            id = "sys_torch",
            label = "Фонарик",
            icon = renderBgeToggleIcon("torch"),
            onClick = { toggleFlashlight(context) }
        ),
        LauncherItem(
            id = "sys_sound",
            label = "Звук / Вибро",
            icon = renderBgeToggleIcon("sound"),
            onClick = { cycleRingerMode(context) }
        ),
        LauncherItem(
            id = "sys_wifi",
            label = "Wi-Fi / Сеть",
            icon = renderBgeToggleIcon("wifi"),
            onClick = { openInternetPanel(context) }
        ),
        LauncherItem(
            id = "sys_bluetooth",
            label = "Bluetooth",
            icon = renderBgeToggleIcon("bt"),
            onClick = { openSafeSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_airplane",
            label = "Режим полёта",
            icon = renderBgeToggleIcon("airplane"),
            onClick = { openSafeSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_mobile_data",
            label = "Мобильный интернет",
            icon = renderBgeToggleIcon("data"),
            onClick = { openSafeSettings(context, Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_location",
            label = "Геолокация",
            icon = renderBgeToggleIcon("gps"),
            onClick = { openSafeSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_nfc",
            label = "NFC",
            icon = renderBgeToggleIcon("nfc"),
            onClick = { openSafeSettings(context, Settings.ACTION_NFC_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_display",
            label = "Яркость и экран",
            icon = renderBgeToggleIcon("brightness"),
            onClick = { openSafeSettings(context, Settings.ACTION_DISPLAY_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_battery",
            label = "Энергосбережение",
            icon = renderBgeToggleIcon("battery"),
            onClick = { openSafeSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY) }
        ),
        LauncherItem(
            id = "sys_settings",
            label = "Настройки",
            icon = renderBgeToggleIcon("gear"),
            onClick = { openSafeSettings(context, Settings.ACTION_SETTINGS) }
        )
    )
}

private var isTorchOn = false

private fun toggleFlashlight(context: Context) {
    try {
        val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = camManager.cameraIdList.firstOrNull { id ->
            camManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (cameraId != null) {
            isTorchOn = !isTorchOn
            camManager.setTorchMode(cameraId, isTorchOn)
            Toast.makeText(context, if (isTorchOn) "Фонарик включён" else "Фонарик выключен", Toast.LENGTH_SHORT).show()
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

private fun renderBgeToggleIcon(type: String): ImageBitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#163237")
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#4CA8B0")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E8FF70")
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val fillFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#5CE1E6")
        style = Paint.Style.FILL
    }

    val rect = RectF(10f, 10f, size - 10f, size - 10f)
    canvas.drawRoundRect(rect, 26f, 26f, bgPaint)
    canvas.drawRoundRect(rect, 26f, 26f, borderPaint)

    val c = size / 2f
    when (type) {
        "torch" -> {
            canvas.drawRect(c - 12f, 52f, c + 12f, 96f, fgPaint)
            val head = Path().apply {
                moveTo(c - 20f, 34f); lineTo(c + 20f, 34f)
                lineTo(c + 12f, 52f); lineTo(c - 12f, 52f); close()
            }
            canvas.drawPath(head, fgPaint)
            canvas.drawLine(c, 20f, c, 27f, fgPaint)
        }
        "sound" -> {
            val bell = Path().apply {
                moveTo(c - 24f, 82f); lineTo(c + 24f, 82f)
                lineTo(c + 18f, 68f); lineTo(c + 18f, 52f)
                arcTo(RectF(c - 18f, 34f, c + 18f, 70f), 0f, -180f, false)
                lineTo(c - 18f, 68f); close()
            }
            canvas.drawPath(bell, fgPaint)
            canvas.drawCircle(c, 92f, 5f, fillFg)
        }
        "wifi" -> {
            canvas.drawArc(RectF(28f, 36f, 100f, 108f), 225f, 90f, false, fgPaint)
            canvas.drawArc(RectF(42f, 50f, 86f, 94f), 225f, 90f, false, fgPaint)
            canvas.drawCircle(c, 86f, 6f, fillFg)
        }
        "bt" -> {
            val p = Path().apply {
                moveTo(c - 14f, 44f); lineTo(c + 16f, 74f); lineTo(c, 92f)
                lineTo(c, 32f); lineTo(c + 16f, 50f); lineTo(c - 14f, 80f)
            }
            canvas.drawPath(p, fgPaint)
        }
        "airplane" -> {
            canvas.drawLine(c, 28f, c, 98f, fgPaint)
            canvas.drawLine(30f, 62f, 98f, 62f, fgPaint)
            canvas.drawLine(48f, 88f, 80f, 88f, fgPaint)
        }
        "data" -> {
            canvas.drawLine(c - 14f, 34f, c - 14f, 92f, fgPaint)
            canvas.drawLine(c - 24f, 46f, c - 14f, 34f, fgPaint)
            canvas.drawLine(c - 4f, 46f, c - 14f, 34f, fgPaint)
            canvas.drawLine(c + 14f, 92f, c + 14f, 34f, fgPaint)
            canvas.drawLine(c + 4f, 80f, c + 14f, 92f, fgPaint)
            canvas.drawLine(c + 24f, 80f, c + 14f, 92f, fgPaint)
        }
        "gps" -> {
            canvas.drawCircle(c, 54f, 18f, fgPaint)
            canvas.drawCircle(c, 54f, 6f, fillFg)
            canvas.drawLine(c - 14f, 66f, c, 94f, fgPaint)
            canvas.drawLine(c + 14f, 66f, c, 94f, fgPaint)
        }
        "nfc" -> {
            canvas.drawArc(RectF(32f, 36f, 76f, 92f), -65f, 130f, false, fgPaint)
            canvas.drawArc(RectF(52f, 36f, 96f, 92f), 115f, 130f, false, fgPaint)
        }
        "brightness" -> {
            canvas.drawCircle(c, c, 16f, fgPaint)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                canvas.drawLine(
                    (c + Math.cos(a) * 25f).toFloat(),
                    (c + Math.sin(a) * 25f).toFloat(),
                    (c + Math.cos(a) * 34f).toFloat(),
                    (c + Math.sin(a) * 34f).toFloat(),
                    fgPaint
                )
            }
        }
        "battery" -> {
            canvas.drawRoundRect(RectF(42f, 34f, 86f, 96f), 8f, 8f, fgPaint)
            canvas.drawRect(56f, 26f, 72f, 34f, fillFg)
            canvas.drawLine(c, 52f, c, 78f, fgPaint)
            canvas.drawLine(51f, 65f, 77f, 65f, fgPaint)
        }
        else -> {
            canvas.drawCircle(c, c, 20f, fgPaint)
            canvas.drawCircle(c, c, 7f, fillFg)
        }
    }
    return bmp.asImageBitmap()
}
