package com.jarvis.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val Cyan = Color(0xFF42D9FF)
private val Deep = Color(0xFF020B18)

class MainActivity : ComponentActivity() {

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val main = Handler(Looper.getMainLooper())
    private var pendingSpeechDone: (() -> Unit)? = null
    private var silentCount = 0
    private var awaitingCommand = false

    private var active by mutableStateOf(false)
    private var status by mutableStateOf("СИСТЕМА ОЖИДАЕТ КОМАНДУ")
    private var heard by mutableStateOf("Команда отсутствует")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val contactsPerm = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }
        val need = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) contactsPerm.launch(need.toTypedArray())

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("ru", "RU")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        main.post { finishSpeech() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        main.post { finishSpeech() }
                    }
                })
            }
        }

        setContent {
            JarvisScreen(
                status = status,
                heard = heard,
                active = active,
                onStart = { startConversation() },
                onStop = { stopConversation("ПРОСЛУШИВАНИЕ ОСТАНОВЛЕНО") },
                onDenied = { status = "ДОСТУП К МИКРОФОНУ ЗАПРЕЩЁН" }
            )
        }
    }

    private fun finishSpeech() {
        val cb = pendingSpeechDone
        pendingSpeechDone = null
        cb?.invoke()
    }

    private fun speak(text: String, then: (() -> Unit)? = null) {
        pendingSpeechDone = then
        val r = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JARVIS")
        if (r != TextToSpeech.SUCCESS) finishSpeech()
    }

    private fun startConversation() {
        active = true
        silentCount = 0
        awaitingCommand = false
        listen()
    }

    private fun stopConversation(msg: String) {
        active = false
        pendingSpeechDone = null
        main.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        tts?.stop()
        status = msg
    }

    private fun listen() {
        if (!active) return
        status = "СЛУШАЮ ВАС..."
        startRecognition(
            onText = { handle(it) },
            onFail = { onRecognitionFail(it) }
        )
    }

    private fun handle(text: String) {
        if (!active) return
        silentCount = 0
        heard = text
        val t = text.lowercase().trim()

        if (!awaitingCommand) {
            if (t.contains("джарвис") || t.contains("jarvis")) {
                awaitingCommand = true
                status = "ЖДУ КОМАНДУ..."
                speak("Слушаю вас, сэр") {
                    if (active) listen()
                }
            } else {
                listen()
            }
            return
        }

        if (t.contains("хватит") || t.contains("стоп") || t.contains("отбой")) {
            stopConversation("РЕЖИМ ВЫКЛЮЧЕН")
            speak("До связи, сэр")
            return
        }

        if (t.contains("забудь")) {
            clearHistory()
            reply(text, "Память очищена, сэр")
            return
        }

        status = "ДУМАЮ..."
        runCommand(this, text) { answer -> reply(text, answer) }
    }

    private fun reply(question: String, answer: String) {
        if (!active) return
        heard = "$question → $answer"
        status = "ГОВОРЮ..."
        awaitingCommand = false
        speak(answer) { if (active) listen() }
    }

    private fun onRecognitionFail(code: Int) {
        if (!active) return
        if (code == SpeechRecognizer.ERROR_NO_MATCH ||
            code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
            code == 11
        ) {
            if (!awaitingCommand) {
                main.postDelayed({ listen() }, 700)
            } else {
                silentCount++
                if (silentCount >= 3) {
                    awaitingCommand = false
                    silentCount = 0
                    speak("Возвращаюсь к ожиданию") {
                        if (active) listen()
                    }
                } else {
                    main.postDelayed({ listen() }, 700)
                }
            }
        } else {
            stopConversation("ОШИБКА РАСПОЗНАВАНИЯ: $code")
        }
    }

    private fun startRecognition(onText: (String) -> Unit, onFail: (Int) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onFail(-1)
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    onFail(error)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (text.isNullOrBlank()) {
                        onFail(SpeechRecognizer.ERROR_NO_MATCH)
                    } else {
                        onText(text)
                    }
                }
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

    override fun onStop() {
        if (active) {
            active = false
            pendingSpeechDone = null
            main.removeCallbacksAndMessages(null)
            recognizer?.cancel()
            status = "ПАУЗА"
        }
        super.onStop()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun JarvisScreen(
    status: String,
    heard: String,
    active: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDenied: () -> Unit
) {
    val context = LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) onStart() else onDenied()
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
                    "PERSONAL AI SYSTEM • v0.3",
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
                    "ДИАЛОГ",
                    color = Color(0xFF8CBFD0),
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    heard,
                    color = Color.White,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(16.dp))

                KeyField(context)

                Spacer(Modifier.weight(1f))

                Button(
                    onClick = {
                        if (active) {
                            onStop()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                            if (granted) {
                                onStart()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0D3852)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(
                        if (active) "ОСТАНОВИТЬ" else "АКТИВИРОВАТЬ JARVIS",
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
