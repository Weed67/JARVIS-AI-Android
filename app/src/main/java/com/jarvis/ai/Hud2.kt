package com.jarvis.ai

import android.Manifest
import android.app.ActivityManager
import android.os.Environment
import android.os.StatFs
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val H2Bg = Color(0xFF01070C)
private val H2Bg2 = Color(0xFF04202B)
private val H2Cyan = Color(0xFF3FE0F5)
private val H2Blue = Color(0xFF1E90FF)
private val H2Dim = Color(0xFF7FB8C4)

private fun DrawScope.h2Rings(spin: Float, g: Float) {
    val c = center
    val r = size.minDimension / 2f
    val rad = (PI / 180.0).toFloat()
    rotate(spin, c) {
        for (i in 0 until 72) {
            val a = i * 5f * rad
            val long = i % 6 == 0
            val r1 = r * 0.98f
            val r2 = r * (if (long) 0.90f else 0.94f)
            drawLine(
                H2Cyan.copy(alpha = (if (long) 0.9f else 0.45f) * g),
                Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
                Offset(c.x + cos(a) * r2, c.y + sin(a) * r2),
                if (long) 3f else 1.5f
            )
        }
    }
    rotate(-spin * 1.5f, c) {
        for (i in 0 until 24) {
            val k = (i % 3) / 2f
            drawArc(
                H2Blue.copy(alpha = (0.3f + 0.5f * k) * g),
                i * 15f, 11f, false,
                Offset(c.x - r * 0.80f, c.y - r * 0.80f),
                Size(r * 1.6f, r * 1.6f),
                style = Stroke(r * 0.07f)
            )
        }
    }
    drawCircle(H2Cyan.copy(alpha = 0.55f * g), r * 0.70f, c, style = Stroke(2f))
    drawCircle(H2Cyan.copy(alpha = 0.25f * g), r * 0.86f, c, style = Stroke(1f))
    rotate(spin * 2f, c) {
        for (i in 0 until 4) {
            drawArc(
                H2Cyan.copy(alpha = 0.9f * g),
                i * 90f + 10f, 50f, false,
                Offset(c.x - r * 0.74f, c.y - r * 0.74f),
                Size(r * 1.48f, r * 1.48f),
                style = Stroke(4f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.h2Halo(wave: Float, amp: Float, beat: Float, talking: Boolean, g: Float) {
    val c = center
    val r = size.minDimension / 2f
    val full = (2.0 * PI).toFloat()
    for (layer in 0..1) {
        val ph = wave * (if (layer == 0) 1f else -1.3f)
        val p = Path()
        val steps = 140
        for (k in 0..steps) {
            val a = full * k / steps
            val bump = if (talking) 0.03f * beat else 0f
            val rr = r * (0.58f + 0.03f * layer + amp * sin(a * 7f + ph) + amp * 0.6f * sin(a * 3f - ph * 1.5f) + bump)
            val x = c.x + cos(a) * rr
            val y = c.y + sin(a) * rr
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, H2Cyan.copy(alpha = (if (layer == 0) 0.85f else 0.45f) * g), style = Stroke(2f))
    }
}

private fun DrawScope.h2Globe(spin: Float, beat: Float, talking: Boolean, g: Float) {
    val c = center
    val r = size.minDimension / 2f
    val sr = r * (0.40f + (if (talking) 0.03f * beat else 0f))
    val rad = (PI / 180.0).toFloat()
    drawCircle(
        Brush.radialGradient(listOf(H2Cyan.copy(alpha = 0.35f * g), H2Blue.copy(alpha = 0.10f), Color.Transparent), c, sr * 1.4f),
        sr * 1.4f, c
    )
    for (i in 0 until 4) {
        val w = max(abs(cos(spin * 4f * rad + i * 0.7854f)) * sr, 1f)
        drawOval(H2Cyan.copy(alpha = 0.5f * g), Offset(c.x - w, c.y - sr), Size(w * 2f, sr * 2f), style = Stroke(1.3f))
    }
    for (i in -3..3) {
        val dy = sr * i / 4f
        val hw = sqrt(sr * sr - dy * dy)
        drawLine(H2Cyan.copy(alpha = 0.4f * g), Offset(c.x - hw, c.y + dy), Offset(c.x + hw, c.y + dy), 1.2f)
    }
    drawCircle(H2Cyan.copy(alpha = 0.95f * g), sr, c, style = Stroke(3f))
}

@Composable
private fun H2Reactor(active: Boolean, speaking: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition()
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)))
    val wave by t.animateFloat(0f, 6.2831855f, infiniteRepeatable(tween(2600, easing = LinearEasing)))
    val beat by t.animateFloat(0f, 1f, infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    val talking = speaking && active
    val glow by animateFloatAsState(if (talking) 1f else if (active) 0.75f else 0.4f, tween(500))
    val amp by animateFloatAsState(if (talking) 0.07f else if (active) 0.025f else 0.012f, tween(400))
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        drawCircle(
            Brush.radialGradient(listOf(H2Cyan.copy(alpha = 0.20f * glow), Color.Transparent), c, r),
            r, c
        )
        h2Rings(spin, glow)
        h2Halo(wave, amp, beat, talking, glow)
        h2Globe(spin, beat, talking, glow)
    }
}

@Composable
private fun H2Background() {
    val t = rememberInfiniteTransition()
    val scan by t.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)))
    Canvas(Modifier.fillMaxSize()) {
        val step = 36.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(H2Cyan.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(H2Cyan.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
            y += step
        }
        val sy = size.height * scan
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, H2Cyan.copy(alpha = 0.12f), Color.Transparent), sy - 60f, sy + 60f),
            Offset(0f, sy - 60f),
            Size(size.width, 120f)
        )
    }
}


private data class H2SystemStats(
    val temperature: Float,
    val ramTotal: Long,
    val ramAvailable: Long,
    val storageTotal: Long,
    val storageFree: Long
)

private fun h2SystemStats(context: Context): H2SystemStats {
    val temperature = context.registerReceiver(
        null,
        android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
    )?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.div(10f) ?: 0f

    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(memory)

    val stat = StatFs(Environment.getDataDirectory().path)

    return H2SystemStats(
        temperature = temperature,
        ramTotal = memory.totalMem,
        ramAvailable = memory.availMem,
        storageTotal = stat.totalBytes,
        storageFree = stat.availableBytes
    )
}

private fun h2FormatBytes(bytes: Long): String {
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    return String.format(Locale.US, "%.1f GB", gb)
}

private fun h2Battery(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}

private fun Modifier.h2Brackets(color: Color): Modifier = this.drawBehind {
    val l = 18.dp.toPx()
    val w = 2.dp.toPx()
    val x2 = size.width
    val y2 = size.height
    drawLine(color, Offset(0f, 0f), Offset(l, 0f), w)
    drawLine(color, Offset(0f, 0f), Offset(0f, l), w)
    drawLine(color, Offset(x2, 0f), Offset(x2 - l, 0f), w)
    drawLine(color, Offset(x2, 0f), Offset(x2, l), w)
    drawLine(color, Offset(0f, y2), Offset(l, y2), w)
    drawLine(color, Offset(0f, y2), Offset(0f, y2 - l), w)
    drawLine(color, Offset(x2, y2), Offset(x2 - l, y2), w)
    drawLine(color, Offset(x2, y2), Offset(x2, y2 - l), w)
}


private suspend fun h2FetchSmolenskTemperature(): Float? = withContext(Dispatchers.IO) {
    var connection: java.net.HttpURLConnection? = null
    try {
        connection = java.net.URL(
            "https://api.open-meteo.com/v1/forecast?latitude=54.7818&longitude=32.0401&current=temperature_2m&timezone=Europe%2FMoscow"
        ).openConnection() as java.net.HttpURLConnection

        connection.connectTimeout = 7000
        connection.readTimeout = 7000
        connection.requestMethod = "GET"

        val response = connection.inputStream.bufferedReader().use { it.readText() }
        org.json.JSONObject(response)
            .getJSONObject("current")
            .getDouble("temperature_2m")
            .toFloat()
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}

@Composable
private fun H2Gauge(value: Float, big: String, small: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 5f
            val d = size.minDimension - s * 2f
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val col = if (value < 0.2f) Color(0xFFFF4040) else H2Cyan
            drawArc(H2Cyan.copy(alpha = 0.18f), 0f, 360f, false, tl, Size(d, d), style = Stroke(s * 1.4f))
            drawArc(col, -90f, 360f * value.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(s * 1.4f, cap = StrokeCap.Round))
            drawCircle(H2Cyan.copy(alpha = 0.4f), size.minDimension / 2f, center, style = Stroke(1.2f))
            val gr = size.minDimension / 2f
            val gc = center
            drawCircle(
                Brush.radialGradient(listOf(H2Cyan.copy(alpha = 0.10f), Color.Transparent), gc, gr * 0.7f),
                gr * 0.7f, gc
            )
            val ticks = 60
            for (i in 0 until ticks) {
                val a = (PI * 2.0 * i / ticks - PI / 2.0).toFloat()
                val major = i % 5 == 0
                val r1 = gr * 0.84f
                val r2 = gr * (if (major) 0.70f else 0.76f)
                val lit = i.toFloat() / ticks < value.coerceIn(0f, 1f)
                drawLine(
                    (if (lit) col else H2Cyan).copy(alpha = if (lit) 0.95f else 0.22f),
                    Offset(gc.x + cos(a) * r1, gc.y + sin(a) * r1),
                    Offset(gc.x + cos(a) * r2, gc.y + sin(a) * r2),
                    if (major) 2.5f else 1.4f
                )
            }
            drawCircle(H2Cyan.copy(alpha = 0.15f), gr * 0.64f, gc, style = Stroke(1f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Light)
            Text(small, color = H2Dim, fontSize = 8.sp)
        }
    }
}

@Composable
private fun H2Header(onSettings: () -> Unit, onMonitor: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(64.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            drawLine(H2Cyan.copy(alpha = 0.8f), Offset(0f, 2f), Offset(size.width, 2f), 3f)
            drawLine(H2Cyan.copy(alpha = 0.5f), Offset(0f, size.height - 2f), Offset(size.width, size.height - 2f), 2f)
        }
        Text(
            "J.A.R.V.I.S.",
            color = H2Dim,
            fontSize = 26.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 6.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp)
        )
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(width = 48.dp, height = 40.dp)
                    .border(1.dp, H2Cyan, CircleShape)
                    .clickable { onMonitor() },
                contentAlignment = Alignment.Center
            ) {
                Text("SYS", color = H2Cyan, fontSize = 11.sp, letterSpacing = 1.sp)
            }
            Box(
                Modifier.size(46.dp)
                    .border(1.5.dp, H2Cyan, CircleShape)
                    .clickable { onSettings() },
                contentAlignment = Alignment.Center
            ) {
                Text("⚙", color = H2Cyan, fontSize = 22.sp)
            }
        }
    }
}

@Composable
private fun H2Gauges(
    active: Boolean,
    battery: Int,
    now: Date,
    smolenskTemperature: Float?
) {
    val sec = (now.time / 1000 % 60).toInt()
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val day = SimpleDateFormat("d MMM", Locale("ru")).format(now).uppercase()

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        H2Gauge(battery / 100f, "$battery%", "БАТАРЕЯ", Modifier.size(68.dp))
        H2Gauge(sec / 60f, time, day, Modifier.size(84.dp))
        H2Gauge(
            smolenskTemperature?.let { ((it + 30f) / 70f).coerceIn(0f, 1f) } ?: 0f,
            smolenskTemperature?.let {
                String.format(Locale.US, "%+.1f°", it)
            } ?: "--°",
            "СМОЛЕНСК",
            Modifier.size(68.dp)
        )
        H2Gauge(
            if (active) 1f else 0.15f,
            if (active) "ON" else "OFF",
            "СИСТЕМА",
            Modifier.size(68.dp)
        )
    }
}

@Composable
private fun H2Panel(heard: String) {
    var shown by remember { mutableStateOf(heard) }
    LaunchedEffect(heard) {
        var i = if (heard.startsWith(shown)) shown.length else 0
        val step = maxOf(1, heard.length / 120)
        while (i < heard.length) {
            i = minOf(i + step, heard.length)
            shown = heard.substring(0, i)
            delay(15)
        }
        shown = heard
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .heightIn(min = 56.dp, max = 120.dp)
            .h2Brackets(H2Cyan)
            .background(H2Cyan.copy(alpha = 0.05f))
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
        Text(shown, color = Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun H2Button(active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(84.dp)
            .border(2.dp, H2Cyan, CircleShape)
            .padding(6.dp)
            .border(1.dp, H2Cyan.copy(alpha = 0.5f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(34.dp)) {
            if (active) {
                drawRect(H2Cyan, Offset(size.width * 0.2f, size.height * 0.2f), Size(size.width * 0.6f, size.height * 0.6f), style = Stroke(3f))
            } else {
                val p = Path()
                p.moveTo(size.width / 2f, 0f)
                p.lineTo(size.width, size.height)
                p.lineTo(0f, size.height)
                p.close()
                drawPath(p, H2Cyan, style = Stroke(3f))
            }
        }
    }
}

@Composable
private fun H2Logo() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f
                val hex = Path()
                for (i in 0..5) {
                    val a = (PI / 3.0 * i - PI / 2.0).toFloat()
                    val x = c.x + cos(a) * r * 0.62f
                    val y = c.y + sin(a) * r * 0.62f
                    if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                }
                hex.close()
                drawPath(hex, H2Cyan, style = Stroke(2.5f))
                for (i in 0 until 6) {
                    drawArc(
                        H2Cyan.copy(alpha = 0.8f), i * 60f + 8f, 44f, false,
                        Offset(c.x - r * 0.95f, c.y - r * 0.95f),
                        Size(r * 1.9f, r * 1.9f),
                        style = Stroke(3f, cap = StrokeCap.Round)
                    )
                }
            }
            Text("M", color = H2Cyan, fontSize = 22.sp, fontWeight = FontWeight.Light)
        }
        Text("MASTER SYSTEMS", color = H2Dim, fontSize = 9.sp, letterSpacing = 3.sp)
    }
}


@Composable
private fun H2MonitorPanel(stats: H2SystemStats, onClose: () -> Unit) {
    val ramUsed = (stats.ramTotal - stats.ramAvailable).coerceAtLeast(0)
    val storageUsed = (stats.storageTotal - stats.storageFree).coerceAtLeast(0)

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .background(H2Bg2.copy(alpha = 0.98f))
            .border(1.dp, H2Cyan.copy(alpha = 0.65f))
            .h2Brackets(H2Cyan)
            .padding(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("SYSTEM MONITOR", color = H2Cyan, fontSize = 15.sp, letterSpacing = 3.sp)
                Text("DIAGNOSTICS / LIVE DATA", color = H2Dim, fontSize = 9.sp, letterSpacing = 1.5.sp)
            }
            Text(
                "CLOSE  ×",
                color = H2Cyan,
                fontSize = 11.sp,
                modifier = Modifier.clickable { onClose() }.padding(8.dp)
            )
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = H2Cyan.copy(alpha = 0.35f))

        Text("DEVICE TEMPERATURE", color = H2Dim, fontSize = 9.sp, letterSpacing = 2.sp)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("BATTERY SENSOR", color = H2Dim, fontSize = 11.sp)
            Text(
                if (stats.temperature > 0f) String.format(Locale.US, "%.1f °C", stats.temperature) else "-- °C",
                color = H2Cyan,
                fontSize = 23.sp,
                fontWeight = FontWeight.Light
            )
        }

        HorizontalDivider(color = H2Cyan.copy(alpha = 0.25f))
        Spacer(Modifier.height(12.dp))

        Text("RAM / MEMORY", color = H2Dim, fontSize = 10.sp, letterSpacing = 2.sp)
        H2ResourceLine("USED", h2FormatBytes(ramUsed))
        H2ResourceLine("FREE", h2FormatBytes(stats.ramAvailable))
        H2ResourceLine("TOTAL", h2FormatBytes(stats.ramTotal))
        LinearProgressIndicator(
            progress = { if (stats.ramTotal > 0) ramUsed.toFloat() / stats.ramTotal else 0f },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = H2Cyan,
            trackColor = H2Cyan.copy(alpha = 0.15f)
        )

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = H2Cyan.copy(alpha = 0.25f))
        Spacer(Modifier.height(12.dp))

        Text("INTERNAL STORAGE", color = H2Dim, fontSize = 10.sp, letterSpacing = 2.sp)
        H2ResourceLine("USED", h2FormatBytes(storageUsed))
        H2ResourceLine("FREE", h2FormatBytes(stats.storageFree))
        H2ResourceLine("TOTAL", h2FormatBytes(stats.storageTotal))
        LinearProgressIndicator(
            progress = { if (stats.storageTotal > 0) storageUsed.toFloat() / stats.storageTotal else 0f },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = H2Cyan,
            trackColor = H2Cyan.copy(alpha = 0.15f)
        )

        Spacer(Modifier.height(8.dp))
        Text("SYSTEM DATA • AUTO REFRESH", color = H2Dim, fontSize = 8.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun H2ResourceLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = H2Dim, fontSize = 10.sp, letterSpacing = 1.sp)
        Text(value, color = Color.White, fontSize = 11.sp)
    }
}

@Composable
fun HudScreen2(
    status: String,
    heard: String,
    active: Boolean,
    speaking: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDenied: () -> Unit
) {
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var booting by remember { mutableStateOf(true) }
    var showMonitor by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Date()) }
    var battery by remember { mutableStateOf(h2Battery(context)) }
    var systemStats by remember { mutableStateOf(h2SystemStats(context)) }
    var smolenskTemperature by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            battery = h2Battery(context)
            systemStats = h2SystemStats(context)
            delay(1000)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            smolenskTemperature = h2FetchSmolenskTemperature()
            delay(10 * 60 * 1000L)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onStart() else onDenied() }
    val toggle: () -> Unit = {
        if (active) {
            onStop()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) onStart() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF07202F),
            title = { Text("НАСТРОЙКИ", color = H2Cyan, fontSize = 16.sp) },
            text = { KeyField(context) },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) { Text("ГОТОВО", color = H2Cyan) }
            }
        )
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(H2Bg2, H2Bg)))) {
        H2Background()
        Column(
            Modifier.fillMaxSize().systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            H2Header(
                onSettings = { showSettings = true },
                onMonitor = { showMonitor = !showMonitor }
            )
            Text("PERSONAL AI SYSTEM • v0.4", color = H2Dim, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth(0.85f).widthIn(max = 300.dp).aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                H2Reactor(active, speaking, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(8.dp))
            H2Gauges(active, battery, now, smolenskTemperature)
            Spacer(Modifier.height(10.dp))
            Text(status, color = H2Cyan, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
            Spacer(Modifier.height(10.dp))
            H2Panel(heard)
            Spacer(Modifier.weight(1f))
            H2Logo()
            Spacer(Modifier.height(10.dp))
            H2Button(active, toggle)
            Spacer(Modifier.height(6.dp))
            Text(if (active) "ОСТАНОВИТЬ" else "АКТИВИРОВАТЬ", color = H2Dim, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
        }
        if (booting) H2Boot { booting = false }
        AnimatedVisibility(
            visible = showMonitor,
            modifier = Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .navigationBarsPadding(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            H2MonitorPanel(systemStats) { showMonitor = false }
        }
    }
}


@Composable
private fun H2Boot(onDone: () -> Unit) {
    val lines = listOf(
        "INITIALIZING CORE...",
        "LOADING VOICE MODULE...",
        "CONNECTING NEURAL LINK...",
        "ALL SYSTEMS ONLINE"
    )
    var shown by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        for (i in 1..lines.size) {
            delay(450)
            shown = i
        }
        delay(600)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(H2Bg), contentAlignment = Alignment.Center) {
        Column {
            for (i in 0 until shown) {
                Text(
                    "> " + lines[i],
                    color = if (i == lines.size - 1) H2Cyan else H2Dim,
                    fontSize = 13.sp,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
