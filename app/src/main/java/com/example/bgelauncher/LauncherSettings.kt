package com.example.bgelauncher

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

    var fontSizeSp: Int
        get() = prefs.getInt("font_size_sp", 14)
        set(value) = prefs.edit().putInt("font_size_sp", value).apply()

    var slotGapDp: Int
        get() = prefs.getInt("slot_gap_dp", 5)
        set(value) = prefs.edit().putInt("slot_gap_dp", value.coerceIn(0, 16)).apply()
   
    var iconSizeDp: Int
        get() = prefs.getInt("icon_size_dp", 32)
        set(value) = prefs.edit().putInt("icon_size_dp", value).apply()
        
    fun getSlotPackage(index: Int): String? {
        return if (prefs.contains("ring_slot_$index")) {
            prefs.getString("ring_slot_$index", "")
        } else {
            null
        }
    }

    fun setSlotPackage(index: Int, packageId: String) {
        prefs.edit().putString("ring_slot_$index", packageId).apply()
    }

    fun resetAllSlots() {
        val editor = prefs.edit()
        for (i in 0 until 13) {
            editor.remove("ring_slot_$i")
        }
        editor.apply()
    }
}

@Composable
fun BgeSettingsDialog(
    fontSizeSp: Int,
    onFontSizeChange: (Int) -> Unit,
    slotGapDp: Int,
    onSlotGapChange: (Int) -> Unit,
    iconSizeDp: Int,
    onIconSizeChange: (Int) -> Unit,
    onResetSlots: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Настройки S-A-C",
                fontFamily = BgeFontFamily,
                color = Color(0xFFE0F7FA),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Размер шрифта: $fontSizeSp",
                    color = Color(0xFF83AEB3),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Shauni / Обновления",
                    fontFamily = BgeFontFamily,
                    color = Color(0xFFE8FF70),
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = fontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.roundToInt()) },
                    valueRange = 10f..24f,
                    steps = 13,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF9C88FF),
                        activeTrackColor = Color(0xFF9C88FF),
                        inactiveTrackColor = Color(0xFF28484E)
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Расстояние между слотами: $slotGapDp",
                    color = Color(0xFF83AEB3),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = slotGapDp.toFloat(),
                    onValueChange = { onSlotGapChange(it.roundToInt()) },
                    valueRange = 0f..16f,
                    steps = 15,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF9C88FF),
                        activeTrackColor = Color(0xFF9C88FF),
                        inactiveTrackColor = Color(0xFF28484E)
                    )
                )
            }
            Text(
                text = "Размер иконок в кольце: $iconSizeDp dp",
                fontFamily = BgeFontFamily,
                color = Color(0xFF83AEB3),
                fontSize = 13.sp
            )
            Slider(
                value = iconSizeDp.toFloat(),
                onValueChange = { onIconSizeChange(it.roundToInt()) },
                valueRange = 26f..46f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFFD6C2FF),
                    activeTrackColor = Color(0xFF9C88FF)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF28484E))
                        .clickable { onResetSlots() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Сброс слотов",
                        color = Color(0xFF83AEB3),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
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
}

@Composable
fun SlotAppPickerDialog(
    slotIndex: Int,
    allItems: List<LauncherItem>,
    onSelectApp: (LauncherItem) -> Unit,
    onClearSlot: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    val filteredItems = remember(allItems, selectedTab) {
        if (selectedTab == 0) {
            allItems.filter { !it.id.startsWith("sys_") }
        } else {
            allItems.filter { it.id.startsWith("sys_") }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF102225))
                .border(2.dp, Color(0xFF9C88FF), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Ячейка #${slotIndex + 1}",
                fontFamily = BgeFontFamily,
                color = Color(0xFFE0F7FA),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF162E33))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Приложения", "Шторка / Модули").forEachIndexed { idx, title ->
                    val isSelected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF2D6A73) else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontFamily = BgeFontFamily,
                            color = if (isSelected) Color(0xFFE8FF70) else Color(0xFF83AEB3),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF3A2332))
                    .border(1.dp, Color(0xFF9C88FF), RoundedCornerShape(12.dp))
                    .clickable { onClearSlot() }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Очистить ячейку (удалить значок)",
                    color = Color(0xFFE0D8FF),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredItems) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1B363B))
                            .clickable { onSelectApp(item) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = item.icon,
                            contentDescription = item.label,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = item.label,
                            fontFamily = BgeFontFamily,
                            color = Color(0xFFE0F7FA),
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
