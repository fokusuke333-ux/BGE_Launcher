package com.example.bgelauncher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

class LauncherPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("bge_launcher_prefs", Context.MODE_PRIVATE)

    var fontScale: Float
        get() = prefs.getFloat("font_scale", 1.0f)
        set(value) = prefs.edit().putFloat("font_scale", value).apply()
}

@Composable
fun BgeSettingsDialog(
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF102225))
                .border(2.dp, Color(0xFF4CA8B0), RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Настройки S-A-C",
                fontFamily = BgeFontFamily,
                color = Color(0xFFE0F7FA),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val pct = (fontScale * 100).roundToInt()
                Text(
                    text = "Размер шрифта: $pct%",
                    color = Color(0xFF83AEB3),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "GOOGLE PLAY / Обновления",
                    fontFamily = BgeFontFamily,
                    color = Color(0xFFE8FF70),
                    fontSize = (14f * fontScale).sp,
                    fontWeight = FontWeight.Bold
                )

                Slider(
                    value = fontScale,
                    onValueChange = onFontScaleChange,
                    valueRange = 0.8f..1.6f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF9C88FF),
                        activeTrackColor = Color(0xFF9C88FF),
                        inactiveTrackColor = Color(0xFF28484E)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF2D6A73))
                    .clickable { onDismiss() }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Готово",
                    fontFamily = BgeFontFamily,
                    color = Color(0xFFE0F7FA),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
