package com.example.bgelauncher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.sin

@Composable
fun SecundoTerminalBar(
    items: List<LauncherItem>,
    onAppFound: (index: Int, item: LauncherItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentItems by rememberUpdatedState(items)
    var isListening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("SECUNDO // ГОЛОСОВОЙ ПОИСК") }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val appContext = context.applicationContext
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        } else null
    }

    
        val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, speechRecognizer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isListening) {
                speechRecognizer?.cancel()
                isListening = false
                rmsLevel = 0f
                statusText = "SECUNDO // ГОТОВ"
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            speechRecognizer?.destroy()
        }
    }


    fun startVoiceRecognition() {
        if (speechRecognizer == null) {
            statusText = "SECUNDO // МОДУЛЬ РЕЧИ НЕДОСТУПЕН"
            return
        }
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusText = "СЛУШАЮ КОМАНДУ..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
                rmsLevel = 0f
            }
            override fun onError(error: Int) {
                isListening = false
                rmsLevel = 0f
                statusText = "НЕ РАСПОЗНАНО // НАЖМИТЕ СНОВА"
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                rmsLevel = 0f
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()

                if (spoken.isBlank()) {
                    statusText = "SECUNDO // ПУСТОЙ ЗАПРОС"
                    return
                }

                val foundIndex = findBestLauncherItemIndex(spoken, currentItems)
                if (foundIndex != -1) {
                    val target = currentItems[foundIndex]
                    statusText = "ЗАПУСК: ${target.label.uppercase()}"
                    onAppFound(foundIndex, target)
                } else {
                    statusText = "НЕ НАЙДЕНО: «$spoken»"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    statusText = "«$partial...»"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            speechRecognizer.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            statusText = "ОШИБКА ЗАПУСКА МИКРОФОНА"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) startVoiceRecognition()
        else statusText = "НУЖЕН ДОСТУП К МИКРОФОНУ"
    }

        val wavePhase = if (isListening) {
        val infiniteTransition = rememberInfiniteTransition(label = "secundo_wave")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 6.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        phase
    } else 0f
    

    val borderColor = if (isListening) Color(0xFF9C88FF) else Color(0xFF4CA8B0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF122629).copy(alpha = 0.88f))
            .border(1.2.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable {
                if (isListening) {
                    speechRecognizer?.stopListening()
                    isListening = false
                } else if (hasAudioPermission) {
                    startVoiceRecognition()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Голограмма-эквалайзер Secundo
        Canvas(modifier = Modifier.size(32.dp)) {
            val r = size.minDimension / 2f
            drawCircle(
                color = if (isListening) Color(0xFF9C88FF).copy(alpha = 0.25f) else Color(0xFF2D6A73).copy(alpha = 0.4f),
                radius = r
            )
            drawCircle(
                color = borderColor,
                radius = r,
                style = Stroke(width = 1.8.dp.toPx())
            )

            // Волна голоса внутри сферы
            val wavePath = Path()
            val amp = if (isListening) (3.dp.toPx() + rmsLevel * 7.dp.toPx()) else 1.5.dp.toPx()
            val startX = size.width * 0.2f
            val endX = size.width * 0.8f
            val midY = size.height / 2f
            wavePath.moveTo(startX, midY)
            var x = startX
            while (x <= endX) {
                val norm = (x - startX) / (endX - startX)
                val y = midY + sin(norm * 6.28f + wavePhase) * amp
                wavePath.lineTo(x, y)
                x += 2f
            }
            drawPath(
                path = wavePath,
                color = if (isListening) Color(0xFFE8FF70) else Color(0xFF5CE1E6),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Text(
            text = statusText,
            fontFamily = BgeFontFamily,
            color = if (isListening) Color(0xFFE8FF70) else Color(0xFFE0F7FA),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun findBestLauncherItemIndex(spokenText: String, items: List<LauncherItem>): Int {
    val stopWords = listOf("открой", "запусти", "включи", "секундо", "пожалуйста", "приложение", "найди")
    var query = spokenText.lowercase().trim()
    for (word in stopWords) {
        query = query.replace(word, "").trim()
    }
    if (query.isEmpty()) return -1

    val aliases = mapOf(
        "телега" to "telegram",
        "телеграмм" to "telegram",
        "тг" to "telegram",
        "ватсап" to "whatsapp",
        "ютуб" to "youtube",
        "позвонить" to "контакты",
        "звонилка" to "телефон",
        "фотки" to "галерея",
        "музыка" to "музыка",
        "браузер" to "chrome"
    )
    val normalized = aliases[query] ?: query

    // 1. Точное вхождение
    val exact = items.indexOfFirst { it.label.lowercase().contains(normalized) }
    if (exact != -1) return exact

    // 2. Поиск с допуском опечатки (расстояние Левенштейна <= 2)
    var bestIdx = -1
    var bestDist = Int.MAX_VALUE
    items.forEachIndexed { index, item ->
        val label = item.label.lowercase()
        val dist = levenshteinDistance(normalized, label)
        if (dist < bestDist && dist <= 2) {
            bestDist = dist
            bestIdx = index
        }
    }
    return bestIdx
}

private fun levenshteinDistance(a: String, b: String): Int {
    val dp = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) dp[i][0] = i
    for (j in 0..b.length) dp[0][j] = j
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
        }
    }
    return dp[a.length][b.length]
}
