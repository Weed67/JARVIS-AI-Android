package com.jarvis.ai

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val GEMINI_MODEL = "gemini-flash-latest"

const val SYSTEM_PROMPT =
    "Ты J.A.R.V.I.S., ИИ-ассистент как у Тони Старка. " +
    "Отвечай по-русски, коротко (1-2 предложения), " +
    "вежливо и с лёгким сарказмом. К пользователю обращайся «сэр»."

fun askGemini(context: Context, prompt: String, onAnswer: (String) -> Unit) {
    val key = context.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
        .getString("key", "")?.trim().orEmpty()
    val main = Handler(Looper.getMainLooper())

    if (key.isEmpty()) {
        onAnswer("Сэр, вставьте ключ Gemini в поле на экране")
        return
    }

    Thread {
        val answer = try {
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"
            )
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("x-goog-api-key", key)
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true

            val body = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT))
                    )
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", prompt))
                            )
                    )
                )

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader().use { it.readText() }

            if (code in 200..299) {
                JSONObject(text)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts").getJSONObject(0)
                    .getString("text").trim()
            } else {
                "Ошибка Gemini $code: " + (try { JSONObject(text).getJSONObject("error").getString("message") } catch (e: Exception) { text.take(150) })
            }
        } catch (e: Exception) {
            "Нет связи с Gemini"
        }
        main.post { onAnswer(answer) }
    }.start()
}

@Composable
fun KeyField(context: Context) {
    val prefs = context.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    var key by remember { mutableStateOf(prefs.getString("key", "") ?: "") }

    OutlinedTextField(
        value = key,
        onValueChange = {
            key = it
            prefs.edit().putString("key", it.trim()).apply()
        },
        label = { Text("Gemini API key", color = Color(0xFF8CBFD0), fontSize = 10.sp) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
        modifier = Modifier.fillMaxWidth()
    )
}
