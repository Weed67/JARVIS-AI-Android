package com.jarvis.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.media.AudioRecord
import android.media.AudioFormat
import android.media.MediaRecorder
import org.vosk.Model
import org.vosk.Recognizer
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
import java.util.concurrent.Executors

private val Cyan = Color(0xFF42D9FF)
private val Deep = Color(0xFF020B18)

class MainActivity : ComponentActivity() {

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val modelExecutor = Executors.newSingleThreadExecutor()
    private var modelLoading = false
    private var voskModel: Model? = null
    private var voskRecognizer: Recognizer? = null
    private var audioRecord: AudioRecord? = null
    private var wakeThread: Thread? = null
    @Volatile private var wakeListening = false

    private val main = Handler(Looper.getMainLooper())
    private var pendingSpeechDone: (() -> Unit)? = null
    private var silentCount = 0
    private var awaitingCommand = false

    private var active by mutableStateOf(false)
    private var status by mutableStateOf("СИСТЕМА ОЖИДАЕТ КОМАНДУ")
    private var heard by mutableStateOf("Команда отсутствует")
private var helloPlayed = false
private var speaking by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initializeMemory(applicationContext)

        val contactsPerm = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }
        val need = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) contactsPerm.launch(need.toTypedArray())

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("ru", "RU")
                tts?.setSpeechRate(0.88f)
                tts?.setPitch(0.88f)
                status = "Голоса TTS: " + (tts?.voices?.filter { it.locale.language == "ru" }?.joinToString { it.name } ?: "русские голоса не найдены")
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

        if (!helloPlayed) {
            helloPlayed = true
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            Sfx.play(this, if (hour in 5..10) "hello_1" else "hello_2") {}
        }
        setContent {
            HudScreen2(
                status = status, speaking = speaking,
                heard = heard,
                active = active,
                onStart = { prepareModel() },
                onStop = { stopConversation("ПРОСЛУШИВАНИЕ ОСТАНОВЛЕНО") },
                onDenied = { status = "ДОСТУП К МИКРОФОНУ ЗАПРЕЩЁН" }
            )
        }
    }

    private fun finishSpeech() {
speaking = false
        val cb = pendingSpeechDone
        pendingSpeechDone = null
        cb?.invoke()
    }

    private fun speak(text: String, then: (() -> Unit)? = null) {
speaking = true
        pendingSpeechDone = then
        val r = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JARVIS")
        if (r != TextToSpeech.SUCCESS) finishSpeech()
    }

    private fun speakSfx(prefix: String, fallback: String, then: (() -> Unit)? = null) {
        speaking = true
        pendingSpeechDone = then
        val ok = Sfx.play(this, prefix) { main.post { finishSpeech() } }
        if (!ok) speak(fallback, then)
    }

    private fun prepareModel() {
        if (modelLoading) return
        modelLoading = true
        status = "ПОДГОТОВКА VOSK..."

        modelExecutor.execute {
            try {
                VoskModelManager.installModel(applicationContext)
                val model = Model(VoskModelManager.getModelDirectory(applicationContext).absolutePath)
                val recognizer = Recognizer(model, 16000.0f)

                main.post {
                    modelLoading = false
                    if (!isFinishing && !isDestroyed) {
                        voskModel = model
                        voskRecognizer = recognizer
                        status = "VOSK ГОТОВ. ОЖИДАЮ ДЖАРВИС"
                        active = true
                        awaitingCommand = false
                        startWakeListening()
                    } else {
                        recognizer.close()
                        model.close()
                    }
                }
            } catch (e: Exception) {
                main.post {
                    modelLoading = false
                    status = "ОШИБКА VOSK: ${e.message}"
                }
            }
        }
    }

    private fun startWakeListening() {
        if (!active || voskRecognizer == null) return

        val sampleRate = 16000
        val bufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (bufferSize <= 0) {
            status = "ОШИБКА АУДИОБУФЕРА"
            return
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            status = "ОШИБКА ЗАПУСКА МИКРОФОНА"
            return
        }

        audioRecord = recorder
        wakeListening = true
        recorder.startRecording()
        status = "ОЖИДАЮ КОМАНДУ ДЖАРВИС..."

        wakeThread = Thread {
            val buffer = ShortArray(bufferSize)
            var detected = false
            try {
                while (wakeListening && active) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        val bytes = ByteArray(count * 2)
                        for (i in 0 until count) {
                            val value = buffer[i].toInt()
                            bytes[i * 2] = value.toByte()
                            bytes[i * 2 + 1] = (value shr 8).toByte()
                        }
                        val accepted = voskRecognizer?.acceptWaveForm(bytes, bytes.size) ?: false
                        if (accepted) {
                            val result = voskRecognizer?.result ?: ""
                            if (result.contains("джарвис") || result.contains("jarvis")) {
                                wakeListening = false
                                detected = true
                                break
                            }
                        }
                    }
                }
            } finally {
                recorder.release()
                if (audioRecord === recorder) audioRecord = null
            }
            if (detected) main.post { onWakeWordDetected() }
        }.also { it.start() }
    }

    private fun onWakeWordDetected() {
        if (!active) return
        status = "КОМАНДА ПРОБУЖДЕНИЯ ОБНАРУЖЕНА"
        awaitingCommand = true
        speakSfx("wake", "Слушаю вас, сэр") {
            if (active) listen()
        }
    }

    private fun stopWakeListening() {
        wakeListening = false
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
    }

    private fun startConversation() {
        active = true
        silentCount = 0
        awaitingCommand = false
        startWakeListening()
    }

    private fun stopConversation(msg: String) {
        active = false
        stopWakeListening()
        pendingSpeechDone = null
        main.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        tts?.stop()
        Sfx.stop()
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
                speakSfx("wake", "Слушаю вас, сэр") {
                    if (active) listen()
                }
            } else {
                listen()
            }
            return
        }

        if (t.contains("хватит") || t.contains("стоп") || t.contains("отбой")) {
            stopConversation("РЕЖИМ ВЫКЛЮЧЕН")
            speakSfx("off", "До связи, сэр")
            return
        }

        if (t.contains("забудь")) {
            clearHistory()
            reply(text, "Память очищена, сэр")
            return
        }

        if (t.contains("диагностик") || t.contains("проверь систем") || t.contains("проверка систем")) {
            heard = diagText()
            status = "ГОВОРЮ..."
            awaitingCommand = false
            speakSfx("diag", "Начинаю диагностику системы") {
                speakSfx("ack_4", "Проверка завершена") { if (active) startWakeListening() }
            }
            return
        }

        if (t.contains("пошути") || t.contains("анекдот") || t.contains("шутк")) {
            heard = "$text → шутка"
            status = "ГОВОРЮ..."
            awaitingCommand = false
            speakSfx("fun", "Очень тонкое замечание, сэр") { if (active) startWakeListening() }
            return
        }

        if (t.contains("заряд") || t.contains("батаре")) {
            batteryReply(text)
            return
        }

        status = "ДУМАЮ..."
        runCommand(this, text) { answer -> reply(text, answer) }
    }

    private fun diagText(): String {
        val bm = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        val bat = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val ramFree = (mi.availMem * 100 / mi.totalMem).toInt()
        val st = android.os.StatFs(android.os.Environment.getDataDirectory().path)
        val gb = st.availableBytes / 1073741824L
        return "БАТАРЕЯ $bat% • ПАМЯТЬ СВОБОДНО $ramFree% • НАКОПИТЕЛЬ СВОБОДНО $gb ГБ"
    }

    private fun batteryReply(question: String) {
        val bm = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        val level = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val near = listOf(2, 7, 11, 13, 15, 19, 48).minByOrNull { Math.abs(it - level) }
        heard = "$question → заряд $level%"
        status = "ГОВОРЮ..."
        awaitingCommand = false
        val after: () -> Unit = { if (active) startWakeListening() }
        if (near != null && Math.abs(near - level) <= 1) {
            speakSfx("bat_$near.", "Заряд $level процентов, сэр", after)
        } else {
            speak("Заряд батареи $level процентов, сэр", after)
        }
    }

    private fun reply(question: String, answer: String) {
        if (!active) return
        heard = "$question → $answer"
        status = "ГОВОРЮ..."
        awaitingCommand = false
        val q = question.lowercase()
        val isCmd = listOf("фонар", "будильник", "таймер", "открой", "запусти", "позвони", "звони", "набери", "перезвони").any { q.contains(it) }
        val a = answer.lowercase()
        val failed = a.startsWith("не ") || a.contains("не удалось") || a.contains("не найд") || a.contains("не нашё") || a.contains("не нашел")
        if (isCmd && !failed && answer.length < 80) {
            speakSfx("ack", answer) { if (active) startWakeListening() }
        } else {
            speak(answer) { if (active) startWakeListening() }
        }
    }

    private fun onRecognitionFail(code: Int) {
        if (!active) return
        if (code == SpeechRecognizer.ERROR_NO_MATCH ||
            code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
            code == 11
        ) {
            if (!awaitingCommand) {
                main.postDelayed({ startWakeListening() }, 700)
            } else {
                silentCount++
                if (silentCount >= 3) {
                    awaitingCommand = false
                    silentCount = 0
                    speak("Возвращаюсь к ожиданию") {
                        if (active) startWakeListening()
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
            stopWakeListening()
            pendingSpeechDone = null
            speaking = false
            main.removeCallbacksAndMessages(null)
            recognizer?.cancel()
            tts?.stop()
            status = "ПАУЗА"
        }
        super.onStop()
    }

    override fun onDestroy() {
        active = false
        stopWakeListening()
        main.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        Sfx.stop()
        tts?.shutdown()
        tts = null
        modelExecutor.shutdownNow()

        val thread = wakeThread
        if (thread != null && thread !== Thread.currentThread()) {
            try {
                thread.join(1500)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        if (wakeThread?.isAlive != true) {
            wakeThread = null
            voskRecognizer?.close()
            voskRecognizer = null
            voskModel?.close()
            voskModel = null
        }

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
