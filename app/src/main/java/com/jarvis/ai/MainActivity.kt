package com.jarvis.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Cyan = Color(0xFF42D9FF)
private val Deep = Color(0xFF020B18)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JarvisScreen() }
    }
}

@Composable
fun JarvisScreen() {
    var status by remember { mutableStateOf("СИСТЕМА ОЖИДАЕТ КОМАНДУ") }
    Surface(modifier = Modifier.fillMaxSize(), color = Deep) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF061B30), Deep)))
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("J.A.R.V.I.S.", color = Cyan, fontSize = 30.sp, fontWeight = FontWeight.Light)
                Text("PERSONAL AI SYSTEM  •  v0.1", color = Color(0xFF8CBFD0), fontSize = 10.sp)
                Spacer(Modifier.height(38.dp))
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .border(1.dp, Cyan.copy(alpha = .8f), CircleShape)
                        .padding(12.dp)
                        .border(1.dp, Cyan.copy(alpha = .45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(142.dp)
                            .background(Cyan.copy(alpha = .08f), CircleShape)
                            .border(2.dp, Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("J", color = Cyan, fontSize = 76.sp, fontWeight = FontWeight.ExtraLight)
                    }
                }
                Spacer(Modifier.height(34.dp))
                Text(status, color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.Button(
                    onClick = { status = "ГОЛОСОВОЙ МОДУЛЬ БУДЕТ ДОБАВЛЕН В СЛЕДУЮЩЕЙ ВЕРСИИ" },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0D3852)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("АКТИВИРОВАТЬ JARVIS", color = Color.White)
                }
                Spacer(Modifier.height(20.dp))
                Text("ONLINE INTERFACE  •  VOICE MODULE: NOT CONFIGURED", color = Color(0xFF59899D), fontSize = 9.sp)
            }
        }
    }
}
