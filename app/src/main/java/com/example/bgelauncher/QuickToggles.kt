package com.example.bgelauncher

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat

fun buildSystemToggleItems(context: Context): List<LauncherItem> {
    return listOf(
        LauncherItem(
            id = "sys_torch",
            label = "Фонарик",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_camera),
            onClick = { toggleFlashlight(context) }
        ),
        LauncherItem(
            id = "sys_sound",
            label = "Звук / Вибро",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_lock_silent_mode_off),
            onClick = { cycleRingerMode(context) }
        ),
        LauncherItem(
            id = "sys_wifi",
            label = "Wi-Fi / Сеть",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_share),
            onClick = { openInternetPanel(context) }
        ),
        LauncherItem(
            id = "sys_bluetooth",
            label = "Bluetooth",
            icon = loadSystemToggleIcon(context, android.R.drawable.stat_sys_data_bluetooth),
            onClick = { openSafeSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_airplane",
            label = "Режим полёта",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_send),
            onClick = { openSafeSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_mobile_data",
            label = "Мобильный интернет",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_sort_by_size),
            onClick = { openSafeSettings(context, Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_location",
            label = "Геолокация",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_mylocation),
            onClick = { openSafeSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_nfc",
            label = "NFC",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_manage),
            onClick = { openSafeSettings(context, Settings.ACTION_NFC_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_display",
            label = "Яркость и экран",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_day),
            onClick = { openSafeSettings(context, Settings.ACTION_DISPLAY_SETTINGS) }
        ),
        LauncherItem(
            id = "sys_battery",
            label = "Энергосбережение",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_lock_idle_charging),
            onClick = { openSafeSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY) }
        ),
        LauncherItem(
            id = "sys_settings",
            label = "Настройки",
            icon = loadSystemToggleIcon(context, android.R.drawable.ic_menu_preferences),
            onClick = { openSafeSettings(context, Settings.ACTION_SETTINGS) }
        )
    )
}

private fun loadSystemToggleIcon(context: Context, resId: Int): ImageBitmap {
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

    val rect = RectF(10f, 10f, size - 10f, size - 10f)
    canvas.drawRoundRect(rect, 26f, 26f, bgPaint)
    canvas.drawRoundRect(rect, 26f, 26f, borderPaint)

    val drawable = ContextCompat.getDrawable(context, resId)?.mutate()
    if (drawable != null) {
        drawable.setColorFilter(android.graphics.Color.parseColor("#E8FF70"), PorterDuff.Mode.SRC_IN)
        val pad = 32
        drawable.setBounds(pad, pad, size - pad, size - pad)
        drawable.draw(canvas)
    }
    return bmp.asImageBitmap()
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
