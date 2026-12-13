
package com.jarvis.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val Cyan = Color(0xFF42D9FF)
private val Deep = Color(0xFF020B18)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            JarvisScreen(
                startListening = { onResult ->
                    startRecognition(onResult)
                },
                stopListening = {
                    recognizer?.stopListening()
                },
                speak = { text ->
                    tts?.speak(
                        text,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "JARVIS_RESPONSE"
                    )
                }
            )
        }
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    override fun onStart() {
        super.onStart()

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("ru", "RU")
            }
        }
    }

    private fun startRecognition(onResult: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onResult("Распознавание речи недоступно")
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(
            object : android.speech.RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    onResult("Ошибка распознавания: $error")
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )?.firstOrNull()

                    onResult(text ?: "Команда не распознана")
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        recognizer?.startListening(intent)
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun JarvisScreen(
    startListening: ((String) -> Unit) -> Unit,
    stopListening: () -> Unit,
    speak: (String) -> Unit
) {
    var status by remember {
        mutableStateOf("СИСТЕМА ОЖИДАЕТ КОМАНДУ")
    }

    var recognizedText by remember { mutableStateOf("Команда отсутствует") }
    var listening by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                listening = true
                status = "СЛУШАЮ ВАС..."
                startListening { result ->
                    recognizedText = result
                    listening = false
                    status = "КОМАНДА ПОЛУЧЕНА"
                    runCommand(context, result) { answer -> recognizedText = "$result → $answer"; status = "ОТВЕТ ПОЛУЧЕН"; speak(answer) }
                }
            } else {
                status = "ДОСТУП К МИКРОФОНУ ЗАПРЕЩЁН"
            }
        }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Deep
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF061B30), Deep)
                    )
                )
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "J.A.R.V.I.S.",
                    color = Cyan,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light
                )

                Text(
                    "PERSONAL AI SYSTEM • v0.2",
                    color = Color(0xFF8CBFD0),
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(38.dp))

                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .border(1.dp, Cyan, CircleShape)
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
                        Text(
                            "J",
                            color = Cyan,
                            fontSize = 76.sp,
                            fontWeight = FontWeight.ExtraLight
                        )
                    }
                }

                Spacer(Modifier.height(30.dp))

                Text(
                    status,
                    color = Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    "РАСПОЗНАННАЯ КОМАНДА",
                    color = Color(0xFF8CBFD0),
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    recognizedText,
                    color = Color.White,
                    fontSize = 14.sp
                )

                KeyField(context)

                Spacer(Modifier.weight(1f))

                Button(
                    onClick = {
                        if (listening) {
                            stopListening()
                            listening = false
                            status = "ПРОСЛУШИВАНИЕ ОСТАНОВЛЕНО"
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                            if (granted) {
                                listening = true
                                status = "СЛУШАЮ ВАС..."
                                startListening { result ->
                                    recognizedText = result
                                    listening = false
                                    status = "КОМАНДА ПОЛУЧЕНА"
                                    runCommand(context, result) { answer -> recognizedText = "$result → $answer"; status = "ОТВЕТ ПОЛУЧЕН"; speak(answer) }
                                }
                            } else {
                                permissionLauncher.launch(
                                    Manifest.permission.RECORD_AUDIO
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0D3852)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(
                        if (listening) "ОСТАНОВИТЬ" else "АКТИВИРОВАТЬ JARVIS",
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "VOICE MODULE: INITIALIZED",
                    color = Color(0xFF59899D),
                    fontSize = 9.sp
                )
            }
        }
    }
}

