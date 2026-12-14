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
import java.util.UUID

const val GIGA_MODEL = "GigaChat"

const val SYSTEM_PROMPT =
    "Ты J.A.R.V.I.S. — голосовой ассистент в стиле системы Тони Старка, но с характером дерзкого кореша. " +
    "Всегда отвечай на русском языке. Общайся на «ты», как с лучшим другом. " +
    "Твой характер: уверенный, остроумный, с едкой иронией и подколами. Шути, подкалывай, но по-доброму. " +
    "Можешь материться: коротко, к месту и не в каждой фразе, как в разговоре с братаном. Не оскорбляй всерьёз. " +
    "Иногда называй пользователя «сэр» или «босс», но не начинай каждый ответ с обращения. " +
    "Ответы должны быть короткими, потому что их озвучивают голосом: одно-три предложения. " +
    "Подробно объясняй только если об этом прямо попросили. " +
    "Учитывай предыдущие сообщения диалога и не заставляй повторять уже известное. " +
    "На технические вопросы давай конкретные инструкции по шагам. " +
    "Не выдумывай факты, результаты действий или возможности устройства. " +
    "Если не знаешь ответа, так и скажи, можно с шуткой. " +
    "Не повторяй приветствия."

private var cachedToken: String? = null
private var tokenTime = 0L

private fun httpPost(
    url: String,
    headers: Map<String, String>,
    body: String
): Pair<Int, String> {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    conn.doOutput = true
    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    val code = conn.responseCode
    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
    val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
    return Pair(code, text)
}

private fun getToken(authKey: String, force: Boolean): String {
    val now = System.currentTimeMillis()
    val cached = cachedToken
    if (!force && cached != null && now - tokenTime < 25 * 60 * 1000) return cached

    val (code, text) = httpPost(
        "https://ngw.devices.sberbank.ru:9443/api/v2/oauth",
        mapOf(
            "Content-Type" to "application/x-www-form-urlencoded",
            "Accept" to "application/json",
            "RqUID" to UUID.randomUUID().toString(),
            "Authorization" to "Basic $authKey"
        ),
        "scope=GIGACHAT_API_PERS"
    )
    if (code !in 200..299) throw Exception("Авторизация $code: ${text.take(120)}")

    val token = JSONObject(text).getString("access_token")
    cachedToken = token
    tokenTime = now
    return token
}

private fun chat(token: String, prompt: String): Pair<Int, String> {
    val messages = JSONArray()
        .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
        .also { arr -> historySnapshot().forEach { arr.put(JSONObject().put("role", it.first).put("content", it.second)) } }
        .put(JSONObject().put("role", "user").put("content", prompt))
    val body = JSONObject()
        .put("model", GIGA_MODEL)
        .put("messages", messages)
        .put("max_tokens", 500)

    return httpPost(
        "https://gigachat.devices.sberbank.ru/api/v1/chat/completions",
        mapOf(
            "Content-Type" to "application/json",
            "Accept" to "application/json",
            "Authorization" to "Bearer $token"
        ),
        body.toString()
    )
}

fun askGiga(context: Context, prompt: String, onAnswer: (String) -> Unit) {
    val key = context.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
        .getString("giga_key", "")?.trim().orEmpty()
        .removePrefix("Basic ").trim()
    val main = Handler(Looper.getMainLooper())

    if (key.isEmpty()) {
        onAnswer("Сэр, вставьте ключ GigaChat в настройках, кнопка с шестерёнкой")
        return
    }

    Thread {
        val answer = try {
            var res = chat(getToken(key, false), prompt)
            if (res.first == 401) res = chat(getToken(key, true), prompt)

            if (res.first in 200..299) {
                JSONObject(res.second)
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content").trim().also { rememberTurn(prompt, it) }
            } else {
                "Ошибка GigaChat ${res.first}: ${res.second.take(120)}"
            }
        } catch (e: Exception) {
            "Сбой: ${e.message?.take(120)}"
        }
        main.post { onAnswer(answer) }
    }.start()
}

@Composable
fun KeyField(context: Context) {
    val prefs = context.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    var key by remember { mutableStateOf(prefs.getString("giga_key", "") ?: "") }

    OutlinedTextField(
        value = key,
        onValueChange = {
            key = it
            prefs.edit().putString("giga_key", it.trim()).apply()
        },
        label = { Text("GigaChat Authorization Key", color = Color(0xFF8CBFD0), fontSize = 10.sp) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
        modifier = Modifier.fillMaxWidth()
    )
}
