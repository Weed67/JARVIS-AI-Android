package com.jarvis.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val HudBg = Color(0xFF020A12)
private val HudBg2 = Color(0xFF06223A)
private val HudCyan = Color(0xFF4FE3FF)
private val HudDim = Color(0xFF8CBFD0)

@Composable
private fun Reactor(active: Boolean, speaking: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition()
    val spin by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(14000, easing = LinearEasing))
    )
    val slow by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )
    val fast by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )
    val talking = speaking && active
    val glow by animateFloatAsState(
        if (talking) 1f else if (active) 0.65f else 0.3f,
        tween(500)
    )
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val g = glow
        val p = if (talking) fast else slow
        val amp = if (talking) 0.12f else if (active) 0.04f else 0.015f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(HudCyan.copy(alpha = 0.3f * g), Color.Transparent),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
        drawCircle(HudCyan.copy(alpha = 0.5f * g + 0.1f), radius = r * 0.96f, center = c, style = Stroke(2f))
        rotate(spin, c) {
            for (i in 0 until 12) {
                drawArc(
                    color = HudCyan.copy(alpha = 0.9f * g + 0.1f),
                    startAngle = i * 30f,
                    sweepAngle = 18f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 0.86f, c.y - r * 0.86f),
                    size = Size(r * 1.72f, r * 1.72f),
                    style = Stroke(6f, cap = StrokeCap.Round)
                )
            }
        }
        rotate(-spin * 1.6f, c) {
            for (i in 0 until 6) {
                drawArc(
                    color = HudCyan.copy(alpha = 0.7f * g + 0.1f),
                    startAngle = i * 60f,
                    sweepAngle = 40f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 0.7f, c.y - r * 0.7f),
                    size = Size(r * 1.4f, r * 1.4f),
                    style = Stroke(3f, cap = StrokeCap.Round)
                )
            }
        }
        drawCircle(HudCyan.copy(alpha = 0.8f * g + 0.1f), radius = r * 0.52f, center = c, style = Stroke(3f))
        val coreR = r * (0.34f + amp * p)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, HudCyan.copy(alpha = 0.9f * g + 0.1f), Color.Transparent),
                center = c,
                radius = coreR * 1.6f
            ),
            radius = coreR * 1.6f,
            center = c
        )
    }
}

@Composable
fun HudScreen(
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
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onStart() else onDenied() }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF07202F),
            title = { Text("НАСТРОЙКИ", color = HudCyan, fontSize = 16.sp) },
            text = { KeyField(context) },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("ГОТОВО", color = HudCyan)
                }
            }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(HudBg2, HudBg)))
            .systemBarsPadding()
            .padding(22.dp)
    ) {
        Text(
            "⚙",
            color = HudDim,
            fontSize = 28.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clickable { showSettings = true }
                .padding(8.dp)
        )
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("J.A.R.V.I.S.", color = HudCyan, fontSize = 28.sp, fontWeight = FontWeight.Light, letterSpacing = 4.sp)
            Text("PERSONAL AI SYSTEM • v0.4", color = HudDim, fontSize = 10.sp)
            Spacer(Modifier.height(30.dp))
            Box(contentAlignment = Alignment.Center) {
                Reactor(active, speaking, Modifier.size(260.dp))
                Text("J", color = HudBg, fontSize = 48.sp, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(26.dp))
            Text(status, color = HudCyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 170.dp)
                    .border(1.dp, HudCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .background(HudCyan.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(heard, color = Color.White, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    if (active) {
                        onStop()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStart()
                        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D3852)),
                border = BorderStroke(1.dp, HudCyan),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(if (active) "ОСТАНОВИТЬ" else "АКТИВИРОВАТЬ JARVIS", color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
